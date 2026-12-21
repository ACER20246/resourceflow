<script lang="ts" setup>
import type { RoomItem, RoomPayload } from '#/api';

import { ref } from 'vue';

import { useVbenModal } from '@vben/common-ui';

import { message } from 'ant-design-vue';

import { createRoomApi, getCategoriesApi, updateRoomApi } from '#/api';
import { useVbenForm, z } from '#/adapter/form';

const emit = defineEmits<{
  (e: 'success'): void;
}>();

const isUpdate = ref(false);
const editId = ref<number | null>(null);

const [Form, formApi] = useVbenForm({
  commonConfig: {
    componentProps: {
      class: 'w-full',
    },
  },
  layout: 'vertical',
  schema: [
    {
      component: 'Input',
      componentProps: {
        maxlength: 16,
        placeholder: '如：A101 启思研讨室',
      },
      fieldName: 'name',
      label: '研修室名称',
      rules: z
        .string()
        .trim()
        .min(1, { message: '请输入研修室名称' })
        .max(16, { message: '资源名称长度不能超过 16 个字符' }),
    },
    {
      component: 'Select',
      componentProps: {
        options: [],
        placeholder: '请选择空间所属分类',
      },
      fieldName: 'categoryId',
      label: '空间分类',
      rules: 'selectRequired',
    },
    {
      component: 'Input',
      componentProps: {
        maxlength: 64,
        placeholder: '如：图书馆 1 楼东区 A101',
      },
      fieldName: 'location',
      label: '物理位置',
      rules: z
        .string()
        .trim()
        .min(1, { message: '请输入物理位置' })
        .max(64, { message: '资源位置长度不能超过 64 个字符' }),
    },
    {
      component: 'InputNumber',
      componentProps: {
        max: 100,
        min: 1,
        placeholder: '可容纳人数',
      },
      fieldName: 'capacity',
      label: '容纳人数 (人)',
      rules: 'required',
    },
    {
      component: 'Textarea',
      componentProps: {
        maxlength: 100,
        placeholder: '介绍房间硬件配置，如无尘黑板、会议投屏等',
        rows: 3,
        showCount: true,
      },
      fieldName: 'description',
      label: '设施配置描述',
      rules: z
        .string()
        .max(100, { message: '资源说明长度不能超过 100 个字符' })
        .optional()
        .or(z.literal('')),
    },
  ],
  showDefaultActions: false,
});

async function loadCategoryOptions() {
  try {
    const list = await getCategoriesApi();
    const options = list.map((c) => ({
      label: c.name,
      value: c.categoryId,
    }));
    formApi.updateSchema([
      {
        componentProps: { options },
        fieldName: 'categoryId',
      },
    ]);
  } catch (error) {
    console.error('加载分类字典失败', error);
  }
}

const [Modal, modalApi] = useVbenModal({
  class: 'w-[580px]',
  onConfirm: async () => {
    const { valid } = await formApi.validate();
    if (!valid) return;

    const values = await formApi.getValues<RoomPayload>();
    modalApi.setState({ confirmLoading: true });

    try {
      if (isUpdate.value && editId.value) {
        await updateRoomApi(editId.value, values);
        message.success('研修室信息修改成功');
      } else {
        await createRoomApi(values);
        message.success('新增研修室成功');
      }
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
      await loadCategoryOptions();
      const data = modalApi.getData() as RoomItem | undefined;
      if (data && data.resourceId) {
        isUpdate.value = true;
        editId.value = data.resourceId;
        modalApi.setState({ title: '编辑研修室信息' });
        await formApi.setValues({
          capacity: data.capacity,
          categoryId: data.categoryId,
          description: data.description,
          location: data.location,
          name: data.name,
        });
      } else {
        isUpdate.value = false;
        editId.value = null;
        modalApi.setState({ title: '新增研修室' });
        await formApi.resetForm();
      }
    }
  },
  title: '研修室配置',
});
</script>

<template>
  <Modal>
    <div class="py-2">
      <!-- 基础表单（研修室名称、分类、位置等） -->
      <Form />
    </div>
  </Modal>
</template>
