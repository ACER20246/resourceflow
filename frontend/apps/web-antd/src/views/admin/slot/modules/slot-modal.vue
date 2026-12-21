<script lang="ts" setup>
import type { RoomItem } from '#/api';

import { ref } from 'vue';

import { useVbenModal } from '@vben/common-ui';

import { message } from 'ant-design-vue';

import { createResourceSlotApi, getRoomsApi } from '#/api';
import { useVbenForm } from '#/adapter/form';

const emit = defineEmits<{
  (e: 'success'): void;
}>();

const roomOptions = ref<{ label: string; value: number }[]>([]);

const [Form, formApi] = useVbenForm({
  commonConfig: {
    componentProps: {
      class: 'w-full',
    },
  },
  layout: 'vertical',
  schema: [
    {
      component: 'Select',
      componentProps: {
        options: [],
        placeholder: '请选择研修室',
        showSearch: true,
        optionFilterProp: 'label',
      },
      fieldName: 'resourceId',
      label: '研修室',
      rules: 'selectRequired',
    },
    {
      component: 'DatePicker',
      componentProps: {
        format: 'YYYY-MM-DD',
        placeholder: '请选择日期',
        valueFormat: 'YYYY-MM-DD',
      },
      fieldName: 'slotDate',
      label: '时段日期',
      rules: 'required',
    },
    {
      component: 'TimePicker',
      componentProps: {
        format: 'HH:mm:ss',
        placeholder: '请选择开始时间',
        valueFormat: 'HH:mm:ss',
      },
      fieldName: 'startTime',
      label: '开始时间',
      rules: 'required',
    },
    {
      component: 'TimePicker',
      componentProps: {
        format: 'HH:mm:ss',
        placeholder: '请选择结束时间',
        valueFormat: 'HH:mm:ss',
      },
      fieldName: 'endTime',
      label: '结束时间',
      rules: 'required',
    },
  ],
  showDefaultActions: false,
});

async function ensureRooms(initialRooms?: RoomItem[]) {
  let list = initialRooms;
  if (!list || list.length === 0) {
    const res = await getRoomsApi({ page: 1, pageSize: 100 });
    list = res.records || [];
  }
  roomOptions.value = list.map((r) => ({
    label: `${r.name}（${r.location}）`,
    value: r.resourceId,
  }));
  formApi.updateSchema([
    {
      componentProps: { options: roomOptions.value },
      fieldName: 'resourceId',
    },
  ]);
}

const [Modal, modalApi] = useVbenModal({
  class: 'w-[500px]',
  onConfirm: async () => {
    const { valid } = await formApi.validate();
    if (!valid) return;

    const values = await formApi.getValues<{
      endTime: string;
      resourceId: number;
      slotDate: string;
      startTime: string;
    }>();

    if (values.endTime <= values.startTime) {
      message.warning('结束时间必须晚于开始时间');
      return;
    }

    modalApi.setState({ confirmLoading: true });
    try {
      await createResourceSlotApi(values.resourceId, {
        bookingCapacity: 1,
        endTime: values.endTime,
        slotDate: values.slotDate,
        startTime: values.startTime,
      });
      message.success('新增时段成功');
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
      const data = modalApi.getData() as { rooms?: RoomItem[] } | undefined;
      await formApi.resetForm();
      await ensureRooms(data?.rooms);
    }
  },
  title: '新增单个时段',
});
</script>

<template>
  <Modal>
    <div class="py-2">
      <Form />
    </div>
  </Modal>
</template>
