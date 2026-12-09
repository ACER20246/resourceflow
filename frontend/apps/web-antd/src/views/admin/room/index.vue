<script lang="ts" setup>
import type { CategoryItem, RoomItem, StatusEnum } from '#/api';

import { h, onMounted, ref } from 'vue';

import { Page, useVbenModal } from '@vben/common-ui';

import { Button, message, Popconfirm, Tag } from 'ant-design-vue';

import {
  deleteRoomApi,
  getCategoriesApi,
  getRoomsApi,
  updateRoomStatusApi,
} from '#/api';
import { useVbenVxeGrid } from '#/adapter/vxe-table';

import RoomDetailModal from './modules/room-detail-modal.vue';
import RoomModal from './modules/room-modal.vue';

const categories = ref<CategoryItem[]>([]);

const [RoomModalComponent, roomModalApi] = useVbenModal({
  connectedComponent: RoomModal,
});

const [RoomDetailModalComponent, roomDetailModalApi] = useVbenModal({
  connectedComponent: RoomDetailModal,
});

const [Grid, gridApi] = useVbenVxeGrid<RoomItem>({
  gridEvents: {
    cellClick: ({ row }: { row: RoomItem }) => handleRowClick(row),
  },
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
        label: '空间名称',
        formItemClass: 'flex-1 min-w-[180px]',
        componentProps: {
          placeholder: '输入名称 / 位置',
          allowClear: true,
        },
      },
      {
        component: 'Select',
        fieldName: 'categoryId',
        label: '空间分类',
        formItemClass: 'flex-1 min-w-[160px]',
        componentProps: {
          placeholder: '全部空间分类',
          allowClear: true,
          options: [],
        },
      },
      {
        component: 'Select',
        fieldName: 'status',
        label: '借用状态',
        formItemClass: 'flex-1 min-w-[140px]',
        componentProps: {
          placeholder: '全部状态',
          allowClear: true,
          options: [
            { label: '正常启用', value: 'ENABLED' },
            { label: '维护停用', value: 'DISABLED' },
          ],
        },
      },
    ],
  },
  gridOptions: {
    columns: [
      { field: 'resourceId', title: '编号', width: 70 },
      { field: 'name', title: '研修室名称', minWidth: 160 },
      { field: 'categoryName', title: '空间分类', width: 130 },
      { field: 'location', title: '物理位置', minWidth: 180 },
      {
        field: 'status',
        title: '借用状态',
        width: 110,
        slots: {
          default: ({ row }: { row: RoomItem }) => {
            const isEnabled = row.status === 'ENABLED';
            return h(
              Tag,
              { color: isEnabled ? 'success' : 'default' },
              () => (isEnabled ? '正常启用' : '维护停用'),
            );
          },
        },
      },
      {
        field: 'action',
        fixed: 'right',
        title: '操作',
        width: 180,
        slots: {
          default: ({ row }: { row: RoomItem }) => {
            const isEnabled = row.status === 'ENABLED';
            const toggleText = isEnabled ? '停用' : '启用';
            const toggleStatus: StatusEnum = isEnabled ? 'DISABLED' : 'ENABLED';

            return h('div', { class: 'flex items-center space-x-1' }, [
              h(
                Button,
                {
                  size: 'small',
                  type: 'link',
                  onClick: (e: MouseEvent) => {
                    e.stopPropagation();
                    handleEdit(row);
                  },
                },
                () => '编辑',
              ),
              h(
                Popconfirm,
                {
                  okText: '确认',
                  cancelText: '取消',
                  title: `确认${toggleText}该研修室吗？`,
                  onConfirm: () =>
                    handleToggleStatus(row.resourceId, toggleStatus),
                },
                {
                  default: () =>
                    h(
                      Button,
                      {
                        danger: isEnabled,
                        size: 'small',
                        type: 'link',
                        onClick: (e: MouseEvent) => e.stopPropagation(),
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
                  title: '确定要删除此研修室吗？此操作不可逆。',
                  onConfirm: () => handleDelete(row.resourceId),
                },
                {
                  default: () =>
                    h(
                      Button,
                      {
                        danger: true,
                        size: 'small',
                        type: 'link',
                        onClick: (e: MouseEvent) => e.stopPropagation(),
                      },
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
          return await getRoomsApi({
            name: formValues.name,
            categoryId: formValues.categoryId,
            status: formValues.status,
            page: page.currentPage,
            pageSize: page.pageSize,
          });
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

async function loadCategoryOptions() {
  try {
    const list = await getCategoriesApi();
    categories.value = list;
    const options = list.map((c) => ({
      label: c.name,
      value: c.categoryId,
    }));
    gridApi.formApi.updateSchema([
      {
        componentProps: { options },
        fieldName: 'categoryId',
      },
    ]);
  } catch (error) {
    console.error('加载分类字典失败', error);
  }
}

function handleRowClick(row: RoomItem) {
  roomDetailModalApi.setData(row);
  roomDetailModalApi.open();
}

function handleAdd() {
  roomModalApi.setData(null);
  roomModalApi.open();
}

function handleEdit(row: RoomItem) {
  roomModalApi.setData(row);
  roomModalApi.open();
}

async function handleToggleStatus(resourceId: number, status: StatusEnum) {
  try {
    await updateRoomStatusApi(resourceId, status);
    message.success(status === 'ENABLED' ? '研修室已启用' : '研修室已停用');
    gridApi.reload();
  } catch (err: unknown) {
    message.error((err as Error)?.message || '操作失败');
  }
}

async function handleDelete(resourceId: number) {
  try {
    await deleteRoomApi(resourceId);
    message.success('研修室已删除');
    gridApi.reload();
  } catch (err: unknown) {
    message.error((err as Error)?.message || '删除失败');
  }
}

onMounted(() => {
  loadCategoryOptions();
});
</script>

<template>
  <Page
    title="研修室空间管理"
    description="维护全校研讨空间信息，包括新增研修室、配置设备描述、调整可借用状态及空间分类。"
  >
    <div class="rounded-xl border border-border bg-card p-4">
      <Grid>
        <template #toolbar-actions>
          <Button type="primary" @click="handleAdd">新增研修室</Button>
        </template>
      </Grid>
    </div>

    <!-- 详情与快捷操作弹窗 -->
    <RoomDetailModalComponent
      @edit="handleEdit"
      @reload="gridApi.reload()"
    />

    <!-- 新增/编辑表单弹窗 -->
    <RoomModalComponent @success="gridApi.reload()" />
  </Page>
</template>
