<script lang="ts" setup>
import type { CategoryItem, CategoryPayload } from '#/api';

import { ref } from 'vue';

import { useVbenModal } from '@vben/common-ui';

import { message } from 'ant-design-vue';

import { createCategoryApi, updateCategoryApi } from '#/api';
import { useVbenForm } from '#/adapter/form';

const emit = defineEmits<{
  (e: 'success'): void;
}>();

const isUpdate = ref(false);
const editId = ref<null | number>(null);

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
        maxlength: 50,
        placeholder: '如：小型讨论室',
      },
      fieldName: 'name',
      label: '分类名称',
      rules: 'required',
    },
    {
      component: 'Textarea',
      componentProps: {
        maxlength: 200,
        placeholder: '描述该分类的适用场景及容量规格',
        rows: 3,
        showCount: true,
      },
      fieldName: 'description',
      label: '分类说明',
    },
  ],
  showDefaultActions: false,
});

const [Modal, modalApi] = useVbenModal({
  class: 'w-[500px]',
  onConfirm: async () => {
    const { valid } = await formApi.validate();
    if (!valid) return;

    const values = await formApi.getValues<CategoryPayload>();
    modalApi.setState({ confirmLoading: true });

    try {
      if (isUpdate.value && editId.value) {
        await updateCategoryApi(editId.value, values);
        message.success('分类信息修改成功');
      } else {
        await createCategoryApi({ ...values, status: 'ENABLED' });
        message.success('新增分类成功');
      }
      modalApi.close();
      emit('success');
    } catch (error: unknown) {
      message.error((error as Error)?.message || '保存失败');
    } finally {
      modalApi.setState({ confirmLoading: false });
    }
  },
  onOpenChange: async (isOpen) => {
    if (isOpen) {
      const data = modalApi.getData() as CategoryItem | null;
      if (data && data.categoryId) {
        isUpdate.value = true;
        editId.value = data.categoryId;
        modalApi.setState({ title: '编辑分类' });
        await formApi.setValues({
          description: data.description,
          name: data.name,
        });
      } else {
        isUpdate.value = false;
        editId.value = null;
        modalApi.setState({ title: '新增分类' });
        await formApi.resetForm();
      }
    }
  },
  title: '分类配置',
});
</script>

<template>
  <Modal>
    <div class="py-2">
      <Form />
    </div>
  </Modal>
</template>
