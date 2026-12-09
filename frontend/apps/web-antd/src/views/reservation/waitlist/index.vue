<script lang="ts" setup>
import type { WaitlistItem } from '#/api';

import { h, ref } from 'vue';

import { Page } from '@vben/common-ui';

import {
  Button,
  Card,
  Descriptions,
  DescriptionsItem,
  Drawer,
  message,
  Popconfirm,
  Tag,
} from 'ant-design-vue';

import { cancelWaitlistApi, getMyWaitlistsApi } from '#/api';
import { useVbenVxeGrid } from '#/adapter/vxe-table';

const drawerVisible = ref(false);
const currentRecord = ref<WaitlistItem | null>(null);

const waitStatusMap: Record<string, { color: string; text: string }> = {
  CANCELLED: { color: 'default', text: '已取消' },
  EXPIRED: { color: 'error', text: '已失效' },
  PROMOTED: { color: 'success', text: '已递补' },
  WAITING: { color: 'processing', text: '候补中' },
};

const [Grid, gridApi] = useVbenVxeGrid<WaitlistItem>({
  gridEvents: {
    cellClick: ({ row }: { row: WaitlistItem }) => handleOpenDetail(row),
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
        fieldName: 'resourceName',
        label: '研修室',
        formItemClass: 'flex-1 min-w-[160px]',
        componentProps: {
          placeholder: '输入空间名称',
          allowClear: true,
        },
      },
      {
        component: 'RangePicker',
        fieldName: 'dateRange',
        label: '候补日期',
        formItemClass: 'flex-1 min-w-[220px]',
        componentProps: {
          placeholder: ['开始日期', '结束日期'],
          allowClear: true,
          format: 'YYYY-MM-DD',
          valueFormat: 'YYYY-MM-DD',
        },
      },
      {
        component: 'Select',
        fieldName: 'status',
        label: '候补状态',
        formItemClass: 'flex-1 min-w-[150px]',
        componentProps: {
          placeholder: '全部状态',
          allowClear: true,
          options: [
            { label: '候补中', value: 'WAITING' },
            { label: '已递补', value: 'PROMOTED' },
            { label: '已取消', value: 'CANCELLED' },
            { label: '已失效', value: 'EXPIRED' },
          ],
        },
      },
    ],
  },
  gridOptions: {
    columns: [
      { field: 'waitlistId', title: '候补编号', width: 100 },
      { field: 'resourceName', title: '研修室', minWidth: 160 },
      { field: 'slotDate', title: '日期', width: 120 },
      {
        field: 'timeRange',
        title: '时段',
        width: 140,
        slots: {
          default: ({ row }: { row: WaitlistItem }) =>
            `${(row.startTime || '').slice(0, 5)} - ${(row.endTime || '').slice(0, 5)}`,
        },
      },
      { field: 'queueNo', title: '候补顺位', width: 100 },
      {
        field: 'status',
        title: '状态',
        width: 110,
        slots: {
          default: ({ row }: { row: WaitlistItem }) => {
            const item = waitStatusMap[row.status] || { color: 'default', text: row.status };
            return h(Tag, { color: item.color }, () => item.text);
          },
        },
      },
      {
        field: 'action',
        fixed: 'right',
        title: '详情',
        width: 90,
        slots: {
          default: ({ row }: { row: WaitlistItem }) => {
            return h(
              Button,
              {
                size: 'small',
                type: 'link',
                onClick: (e: MouseEvent) => {
                  e.stopPropagation();
                  handleOpenDetail(row);
                },
              },
              () => '详情',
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
          const dateRange = formValues.dateRange as string[] | undefined;
          return await getMyWaitlistsApi({
            page: page.currentPage,
            pageSize: page.pageSize,
            status: formValues.status,
            resourceName: formValues.resourceName,
            startDate: dateRange?.[0],
            endDate: dateRange?.[1],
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

function handleOpenDetail(row: WaitlistItem) {
  currentRecord.value = row;
  drawerVisible.value = true;
}

async function handleCancel(waitlistId: number) {
  try {
    await cancelWaitlistApi(waitlistId);
    message.success('已取消候补排队');
    drawerVisible.value = false;
    gridApi.reload();
  } catch (err: unknown) {
    message.error((err as Error)?.message || '取消候补失败');
  }
}
</script>

<template>
  <Page
    title="我的候补队列"
    description="当心仪时段已满时，可加入候补排队。点击记录行或「详情」可在右侧抽屉中查看详细排队状态或退出候补。"
  >
    <div class="rounded-xl border border-border bg-card p-4">
      <Grid />
    </div>

    <!-- 详情抽屉 (Drawer + Card) -->
    <Drawer
      v-model:open="drawerVisible"
      title="候补排队详情"
      :width="520"
      :destroy-on-close="true"
    >
      <div v-if="currentRecord" class="space-y-4">
        <Card :bordered="false" class="rounded-xl border border-border bg-card shadow-none">
          <Descriptions :column="1" size="small" bordered>
            <DescriptionsItem label="候补编号">{{ currentRecord.waitlistId }}</DescriptionsItem>
            <DescriptionsItem label="借用研修室">{{ currentRecord.resourceName }}</DescriptionsItem>
            <DescriptionsItem label="候补日期">{{ currentRecord.slotDate }}</DescriptionsItem>
            <DescriptionsItem label="预约时段">
              {{ (currentRecord.startTime || '').slice(0, 5) }} -
              {{ (currentRecord.endTime || '').slice(0, 5) }}
            </DescriptionsItem>
            <DescriptionsItem label="当前顺位">
              <span class="text-base font-semibold text-primary">
                第 {{ currentRecord.queueNo }} 位
              </span>
            </DescriptionsItem>
            <DescriptionsItem label="候补状态">
              <Tag :color="waitStatusMap[currentRecord.status]?.color || 'default'">
                {{ waitStatusMap[currentRecord.status]?.text || currentRecord.status }}
              </Tag>
            </DescriptionsItem>
            <DescriptionsItem label="加入时间">{{ currentRecord.createdAt }}</DescriptionsItem>
          </Descriptions>
        </Card>
      </div>

      <template #footer>
        <div v-if="currentRecord && currentRecord.status === 'WAITING'" class="flex justify-end">
          <Popconfirm
            title="确认退出该候补排队吗？退出后顺位不会保留。"
            ok-text="确认退出"
            cancel-text="点错了"
            @confirm="handleCancel(currentRecord.waitlistId)"
          >
            <Button danger>取消候补</Button>
          </Popconfirm>
        </div>
        <div v-else class="flex justify-end">
          <Button @click="drawerVisible = false">关闭</Button>
        </div>
      </template>
    </Drawer>
  </Page>
</template>
