<script lang="ts" setup>
import type { ResourceSlot, RoomItem, StatusEnum } from '#/api';

import { h, onMounted, ref } from 'vue';

import { Page, useVbenModal } from '@vben/common-ui';

import { Button, message, Popconfirm, Space, Tag } from 'ant-design-vue';

import { getRoomsApi, getSlotsPageApi, updateSlotStatusApi } from '#/api';
import { useVbenVxeGrid } from '#/adapter/vxe-table';

import SlotGenerateModal from './modules/slot-generate-modal.vue';
import SlotModal from './modules/slot-modal.vue';

const rooms = ref<RoomItem[]>([]);
const roomNameMap = ref<Record<number, string>>({});

const [SlotModalComponent, slotModalApi] = useVbenModal({
  connectedComponent: SlotModal,
});

const [SlotGenerateModalComponent, slotGenerateModalApi] = useVbenModal({
  connectedComponent: SlotGenerateModal,
});

const slotStatusMap: Record<string, { color: string; text: string }> = {
  AVAILABLE: { color: 'success', text: '空闲可约' },
  DISABLED: { color: 'default', text: '已停用' },
  EXPIRED: { color: 'error', text: '已过期' },
  FULL: { color: 'warning', text: '已约满' },
};

const [Grid, gridApi] = useVbenVxeGrid<ResourceSlot>({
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
        component: 'Select',
        fieldName: 'resourceId',
        label: '研修室',
        formItemClass: 'flex-1 min-w-[200px]',
        componentProps: {
          placeholder: '全部研修室',
          allowClear: true,
          showSearch: true,
          optionFilterProp: 'label',
          options: [],
        },
      },
      {
        component: 'DatePicker',
        fieldName: 'slotDate',
        label: '日期',
        formItemClass: 'flex-1 min-w-[160px]',
        componentProps: {
          placeholder: '选择日期',
          allowClear: true,
          format: 'YYYY-MM-DD',
          valueFormat: 'YYYY-MM-DD',
        },
      },
      {
        component: 'Select',
        fieldName: 'status',
        label: '时段状态',
        formItemClass: 'flex-1 min-w-[150px]',
        componentProps: {
          placeholder: '全部状态',
          allowClear: true,
          options: [
            { label: '空闲可约', value: 'AVAILABLE' },
            { label: '已约满', value: 'FULL' },
            { label: '已停用', value: 'DISABLED' },
            { label: '已过期', value: 'EXPIRED' },
          ],
        },
      },
    ],
  },
  gridOptions: {
    columns: [
      { field: 'slotId', title: '时段ID', width: 90 },
      {
        field: 'resourceId',
        title: '研修室',
        minWidth: 180,
        slots: {
          default: ({ row }: { row: ResourceSlot }) =>
            roomNameMap.value[row.resourceId] || `研修室#${row.resourceId}`,
        },
      },
      { field: 'slotDate', title: '日期', width: 120 },
      {
        field: 'timeRange',
        title: '时间段',
        width: 140,
        slots: {
          default: ({ row }: { row: ResourceSlot }) =>
            `${row.startTime.slice(0, 5)} - ${row.endTime.slice(0, 5)}`,
        },
      },
      {
        field: 'occupancy',
        title: '占用 / 容量',
        width: 110,
        slots: {
          default: ({ row }: { row: ResourceSlot }) =>
            `${row.reservedCount} / ${row.bookingCapacity}`,
        },
      },
      {
        field: 'status',
        title: '状态',
        width: 110,
        slots: {
          default: ({ row }: { row: ResourceSlot }) => {
            const info = slotStatusMap[row.status] || {
              color: 'default',
              text: row.status,
            };
            return h(Tag, { color: info.color }, () => info.text);
          },
        },
      },
      {
        field: 'action',
        fixed: 'right',
        title: '操作',
        width: 110,
        slots: {
          default: ({ row }: { row: ResourceSlot }) => {
            if (row.status === 'EXPIRED') {
              return h('span', { class: 'text-xs text-muted-foreground' }, '已过期');
            }
            const isDisabled = row.status === 'DISABLED';
            const targetStatus: StatusEnum = isDisabled ? 'ENABLED' : 'DISABLED';
            const actionText = isDisabled ? '启用' : '停用';

            return h(
              Popconfirm,
              {
                okText: '确认',
                cancelText: '取消',
                title: `确认${actionText}该时段吗？`,
                onConfirm: () => handleToggleStatus(row.slotId, targetStatus),
              },
              {
                default: () =>
                  h(
                    Button,
                    {
                      danger: !isDisabled,
                      size: 'small',
                      type: 'link',
                    },
                    () => actionText,
                  ),
              },
            );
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
          return await getSlotsPageApi({
            page: page.currentPage,
            pageSize: page.pageSize,
            resourceId: formValues.resourceId,
            slotDate: formValues.slotDate,
            status: formValues.status,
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

async function loadRoomOptions() {
  try {
    const res = await getRoomsApi({ page: 1, pageSize: 100 });
    const list = res.records || [];
    rooms.value = list;
    const map: Record<number, string> = {};
    for (const room of list) {
      map[room.resourceId] = room.name;
    }
    roomNameMap.value = map;
    gridApi.formApi.updateSchema([
      {
        componentProps: {
          options: list.map((r) => ({
            label: `${r.name}（${r.location}）`,
            value: r.resourceId,
          })),
        },
        fieldName: 'resourceId',
      },
    ]);
  } catch {
    // 忽略字典加载失败
  }
}

function handleAddSlot() {
  slotModalApi.setData({ rooms: rooms.value });
  slotModalApi.open();
}

function handleBatchGenerate() {
  slotGenerateModalApi.open();
}

async function handleToggleStatus(slotId: number, status: StatusEnum) {
  try {
    await updateSlotStatusApi(slotId, status);
    message.success(status === 'ENABLED' ? '时段已启用' : '时段已停用');
    gridApi.reload();
  } catch {
    // 错误提示由全局响应拦截器统一处理
  }
}

onMounted(() => {
  loadRoomOptions();
});
</script>

<template>
  <Page
    title="时段管理"
    description="管理各研修室的可预约时间段，支持按状态筛选、启停用控制、新增单个时段及按模板批量生成时段。"
  >
    <div class="rounded-xl border border-border bg-card p-4">
      <Grid>
        <template #toolbar-actions>
          <Space>
            <Button type="primary" @click="handleAddSlot">新增时段</Button>
            <Button @click="handleBatchGenerate">批量生成时段</Button>
          </Space>
        </template>
      </Grid>
    </div>

    <SlotModalComponent @success="gridApi.reload()" />
    <SlotGenerateModalComponent @success="gridApi.reload()" />
  </Page>
</template>
