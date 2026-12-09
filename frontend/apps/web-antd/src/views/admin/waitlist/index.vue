<script lang="ts" setup>
import type { WaitlistItem } from '#/api';

import { h } from 'vue';

import { Page, useVbenModal } from '@vben/common-ui';

import { Button, message, Popconfirm, Tag } from 'ant-design-vue';

import { adminCancelWaitlistApi, getAdminWaitlistsApi } from '#/api';
import { useVbenVxeGrid } from '#/adapter/vxe-table';

import WaitlistDetailModal from './modules/waitlist-detail-modal.vue';

const [DetailModalComponent, detailModalApi] = useVbenModal({
  connectedComponent: WaitlistDetailModal,
});

const waitStatusMap: Record<string, { color: string; text: string }> = {
  CANCELLED: { color: 'default', text: '已取消' },
  EXPIRED: { color: 'error', text: '已失效' },
  PROMOTED: { color: 'success', text: '已递补' },
  WAITING: { color: 'processing', text: '候补中' },
};

const [Grid, gridApi] = useVbenVxeGrid<WaitlistItem>({
  gridEvents: {
    cellClick: ({ row }: { row: WaitlistItem }) => handleRowClick(row),
  },
  formOptions: {
    layout: 'inline',
    showCollapseButton: false,
    actionPosition: 'right',
    actionWrapperClass: 'self-center pb-0 shrink-0',
    wrapperClass: 'flex items-center gap-3 w-full',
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
        formItemClass: 'flex-1 min-w-[150px]',
        componentProps: {
          placeholder: '输入研修室名称',
          allowClear: true,
        },
      },
      {
        component: 'Input',
        fieldName: 'studentNumber',
        label: '学号/工号',
        formItemClass: 'flex-1 min-w-[150px]',
        componentProps: {
          placeholder: '输入候补人学号',
          allowClear: true,
        },
      },
      {
        component: 'Select',
        fieldName: 'status',
        label: '候补状态',
        formItemClass: 'flex-1 min-w-[130px]',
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
      {
        component: 'RangePicker',
        fieldName: 'dateRange',
        label: '日期范围',
        formItemClass: 'flex-1 min-w-[210px]',
        componentProps: {
          placeholder: ['开始日期', '结束日期'],
          allowClear: true,
          format: 'YYYY-MM-DD',
          valueFormat: 'YYYY-MM-DD',
          class: 'w-full',
        },
      },
    ],
  },
  gridOptions: {
    columns: [
      { field: 'waitlistId', title: '候补编号', width: 100 },
      {
        field: 'userName',
        title: '申请人',
        width: 110,
        slots: {
          default: ({ row }: { row: WaitlistItem }) =>
            row.userName || row.username || (row.userId ? `用户#${row.userId}` : '-'),
        },
      },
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
      { field: 'queueNo', title: '顺位', width: 80 },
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
      { field: 'createdAt', title: '加入时间', width: 160 },
      {
        field: 'action',
        fixed: 'right',
        title: '操作',
        width: 140,
        slots: {
          default: ({ row }: { row: WaitlistItem }) => {
            const buttons = [
              h(
                Button,
                {
                  size: 'small',
                  type: 'link',
                  onClick: (e: MouseEvent) => {
                    e.stopPropagation();
                    handleRowClick(row);
                  },
                },
                () => '详情',
              ),
            ];

            if (row.status === 'WAITING') {
              buttons.push(
                h(
                  Popconfirm,
                  {
                    okText: '确认取消',
                    cancelText: '点错了',
                    title: '确认取消该候补记录吗？',
                    onConfirm: () => handleCancel(row.waitlistId),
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
                        () => '取消候补',
                      ),
                  },
                ),
              );
            }

            return h('div', { class: 'flex items-center space-x-1' }, buttons);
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
          return await getAdminWaitlistsApi({
            page: page.currentPage,
            pageSize: page.pageSize,
            resourceName: formValues.resourceName,
            studentNumber: formValues.studentNumber,
            status: formValues.status,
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

function handleRowClick(row: WaitlistItem) {
  detailModalApi.setData(row);
  detailModalApi.open();
}

async function handleCancel(waitlistId: number) {
  try {
    await adminCancelWaitlistApi(waitlistId);
    message.success('候补记录已取消');
    gridApi.reload();
  } catch (err: unknown) {
    message.error((err as Error)?.message || '取消失败');
  }
}
</script>

<template>
  <Page
    title="候补队列管理"
    description="查看并管理全校所有研修室的候补队列记录，支持手动取消候补。"
  >
    <div class="rounded-xl border border-border bg-card p-4">
      <Grid />
    </div>

    <!-- 候补详情操作弹窗 -->
    <DetailModalComponent @reload="gridApi.reload()" />
  </Page>
</template>
