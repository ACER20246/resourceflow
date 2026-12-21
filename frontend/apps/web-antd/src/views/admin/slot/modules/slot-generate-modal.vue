<script lang="ts" setup>
import { useVbenModal } from '@vben/common-ui';

import { message } from 'ant-design-vue';

import { generateSlotsApi } from '#/api';
import { useVbenForm } from '#/adapter/form';

const emit = defineEmits<{
  (e: 'success'): void;
}>();

const [Form, formApi] = useVbenForm({
  commonConfig: {
    componentProps: {
      class: 'w-full',
    },
  },
  layout: 'vertical',
  schema: [
    {
      component: 'RangePicker',
      componentProps: {
        allowClear: true,
        format: 'YYYY-MM-DD',
        placeholder: ['开始日期（可选）', '结束日期（可选）'],
        valueFormat: 'YYYY-MM-DD',
      },
      fieldName: 'dateRange',
      help: '留空时按后端默认未来窗口，为所有已启用研修室幂等补齐缺失时段。',
      label: '生成日期范围',
    },
  ],
  showDefaultActions: false,
});

const [Modal, modalApi] = useVbenModal({
  class: 'w-[500px]',
  onConfirm: async () => {
    const values = await formApi.getValues<{ dateRange?: string[] }>();
    const startDate = values.dateRange?.[0];
    const endDate = values.dateRange?.[1];

    modalApi.setState({ confirmLoading: true });
    try {
      const count = await generateSlotsApi({
        ...(startDate ? { startDate } : {}),
        ...(endDate ? { endDate } : {}),
      });
      message.success(
        count > 0 ? `已成功新增 ${count} 个时段` : '所选窗口时段已全部存在，无新增记录',
      );
      modalApi.close();
      emit('success');
    } catch {
      // 错误提示由全局响应拦截器统一处理
    } finally {
      modalApi.setState({ confirmLoading: false });
    }
  },
  onOpenChange: async (isOpen) => {
    if (isOpen) {
      await formApi.resetForm();
    }
  },
  title: '批量生成时段',
});
</script>

<template>
  <Modal>
    <div class="py-2">
      <Form />
    </div>
  </Modal>
</template>
