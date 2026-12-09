<script lang="ts" setup>
import type { CategoryItem, StatusEnum } from '#/api';

import { h } from 'vue';

import { Page, useVbenModal } from '@vben/common-ui';

import { Button, message, Popconfirm, Tag } from 'ant-design-vue';

import {
  deleteCategoryApi,
  getCategoriesApi,
  updateCategoryStatusApi,
} from '#/api';
import { useVbenVxeGrid } from '#/adapter/vxe-table';

import CategoryModal from './modules/category-modal.vue';

const [CategoryModalComponent, categoryModalApi] = useVbenModal({
  connectedComponent: CategoryModal,
});

const [Grid, gridApi] = useVbenVxeGrid<CategoryItem>({
  formOptions: {
    layout: 'inline',
    showCollapseButton: false,
    actionPosition: 'right',
    actionWrapperClass: 'self-center pb-0 shrink-0',
    wrapperClass: 'flex items-center gap-4 w-full',
    commonConfig: {
      componentProps: {
        class: 'w-full',
      },
    },
    schema: [
      {
        component: 'Input',
        fieldName: 'name',
        label: '分类名称',
        formItemClass: 'flex-1 min-w-[200px]',
        componentProps: {
          placeholder: '请输入分类名称',
          allowClear: true,
        },
      },
      {
        component: 'Select',
        fieldName: 'status',
        label: '分类状态',
        formItemClass: 'flex-1 min-w-[150px]',
        componentProps: {
          placeholder: '全部状态',
          allowClear: true,
          options: [
            { label: '正常启用', value: 'ENABLED' },
            { label: '已停用', value: 'DISABLED' },
          ],
        },
      },
    ],
  },
  gridOptions: {
    columns: [
      { type: 'seq', title: '编号', width: 70 },
      { field: 'name', title: '分类名称', width: 180 },
      { field: 'description', title: '分类说明', minWidth: 240 },
      {
        field: 'status',
        title: '状态',
        width: 100,
        slots: {
          default: ({ row }: { row: CategoryItem }) => {
            const isEnabled = row.status === 'ENABLED';
            return h(
              Tag,
              { color: isEnabled ? 'success' : 'default' },
              () => (isEnabled ? '正常启用' : '已停用'),
            );
          },
        },
      },
      {
        field: 'createdAt',
        title: '创建时间',
        width: 180,
        slots: {
          default: ({ row }: { row: CategoryItem }) => {
            return row.createdAt ? row.createdAt.replace('T', ' ') : '-';
          },
        },
      },
      {
        field: 'action',
        fixed: 'right',
        title: '操作',
        width: 180,
        slots: {
          default: ({ row }: { row: CategoryItem }) => {
            const isEnabled = row.status === 'ENABLED';
            const toggleText = isEnabled ? '禁用' : '启用';
            const toggleStatus: StatusEnum = isEnabled ? 'DISABLED' : 'ENABLED';

            return h('div', { class: 'flex items-center space-x-1' }, [
              h(
                Button,
                {
                  size: 'small',
                  type: 'link',
                  onClick: () => handleEdit(row),
                },
                () => '编辑',
              ),
              h(
                Popconfirm,
                {
                  okText: '确认',
                  cancelText: '取消',
                  title: `确认${toggleText}该分类吗？`,
                  onConfirm: () => handleToggleStatus(row.categoryId, toggleStatus),
                },
                {
                  default: () =>
                    h(
                      Button,
                      {
                        danger: isEnabled,
                        size: 'small',
                        type: 'link',
                      },
                      () => toggleText,
                    ),
                },
              ),
              h(
                Popconfirm,
                {
                  okText: '确认删除',
                  cancelText: '取消',
                  title: '确定要删除该分类吗？请先确认无研修室关联此分类。',
                  onConfirm: () => handleDelete(row.categoryId),
                },
                {
                  default: () =>
                    h(
                      Button,
                      { danger: true, size: 'small', type: 'link' },
                      () => '删除',
                    ),
                },
              ),
            ]);
          },
        },
      },
    ],
    pagerConfig: {
      enabled: true,
      pageSize: 10,
    },
    proxyConfig: {
      ajax: {
        query: async (
          { page }: { page: { currentPage: number; pageSize: number } },
          formValues: Record<string, any>,
        ) => {
          const list = await getCategoriesApi();
          let filtered = list;
          if (formValues.name) {
            filtered = filtered.filter((c) =>
              c.name.includes(formValues.name),
            );
          }
          if (formValues.status) {
            filtered = filtered.filter((c) => c.status === formValues.status);
          }
          const start = (page.currentPage - 1) * page.pageSize;
          const slice = filtered.slice(start, start + page.pageSize);
          return {
            items: slice,
            records: slice,
            total: filtered.length,
            page: page.currentPage,
            pageSize: page.pageSize,
          };
        },
      },
      autoLoad: true,
    },
    round: true,
    size: 'small',
    toolbarConfig: {
      custom: true,
      refresh: true,
      zoom: true,
    },
  },
});

function handleAdd() {
  categoryModalApi.setData(null);
  categoryModalApi.open();
}

function handleEdit(row: CategoryItem) {
  categoryModalApi.setData(row);
  categoryModalApi.open();
}

async function handleToggleStatus(categoryId: number, status: StatusEnum) {
  try {
    await updateCategoryStatusApi(categoryId, status);
    message.success(status === 'ENABLED' ? '分类已启用' : '分类已禁用');
    gridApi.reload();
  } catch (err: unknown) {
    message.error((err as Error)?.message || '操作失败');
  }
}

async function handleDelete(categoryId: number) {
  try {
    await deleteCategoryApi(categoryId);
    message.success('分类已删除');
    gridApi.reload();
  } catch (err: unknown) {
    message.error((err as Error)?.message || '删除失败');
  }
}
</script>

<template>
  <Page
    title="研修室分类管理"
    description="维护研修室的空间分类体系，新增、编辑或停用研修室分类标签。"
  >
    <div class="rounded-xl border border-border bg-card p-4">
      <Grid>
        <template #toolbar-actions>
          <Button type="primary" @click="handleAdd">新增分类</Button>
        </template>
      </Grid>
    </div>

    <!-- 新增/编辑弹窗 -->
    <CategoryModalComponent @success="gridApi.reload()" />
  </Page>
</template>
