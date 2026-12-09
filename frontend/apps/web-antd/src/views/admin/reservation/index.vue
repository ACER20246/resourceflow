<script lang="ts" setup>
import type { ReservationItem } from '#/api';

import { h } from 'vue';

import { Page, useVbenModal } from '@vben/common-ui';

import { Button, message, Popconfirm, Tag } from 'ant-design-vue';

import {
  adminCancelReservationApi,
  adminCheckInApi,
  getAdminReservationsApi,
} from '#/api';
import { useVbenVxeGrid } from '#/adapter/vxe-table';

import ReservationDetailModal from './modules/reservation-detail-modal.vue';

const [DetailModalComponent, detailModalApi] = useVbenModal({
  connectedComponent: ReservationDetailModal,
});

const [Grid, gridApi] = useVbenVxeGrid<ReservationItem>({
  gridEvents: {
    cellClick: ({ row }: { row: ReservationItem }) => handleRowClick(row),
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
          placeholder: '输入空间名称',
          allowClear: true,
        },
      },
      {
        component: 'Input',
        fieldName: 'studentNumber',
        label: '学号/工号',
        formItemClass: 'flex-1 min-w-[150px]',
        componentProps: {
          placeholder: '输入预约人学号',
          allowClear: true,
        },
      },
      {
        component: 'Select',
        fieldName: 'status',
        label: '预约状态',
        formItemClass: 'flex-1 min-w-[140px]',
        componentProps: {
          placeholder: '全部状态',
          allowClear: true,
          options: [
            { label: '已预约 (待使用)', value: 'CONFIRMED' },
            { label: '已完成', value: 'COMPLETED' },
            { label: '已取消', value: 'CANCELLED' },
            { label: '已失效', value: 'EXPIRED' },
          ],
        },
      },
      {
        component: 'RangePicker',
        fieldName: 'dateRange',
        label: '预约日期',
        formItemClass: 'flex-1 min-w-[210px]',
        componentProps: {
          placeholder: ['开始日期', '结束日期'],
          allowClear: true,
          format: 'YYYY-MM-DD',
          valueFormat: 'YYYY-MM-DD',
        },
      },
    ],
  },
  gridOptions: {
    columns: [
      { field: 'reservationId', title: '预约ID', width: 90 },
      { field: 'userName', title: '申请人', width: 100 },
      { field: 'studentNumber', title: '学号/工号', width: 130 },
      { field: 'resourceName', title: '借用研修室', minWidth: 160 },
      { field: 'slotDate', title: '日期', width: 120 },
      {
        field: 'timeRange',
        title: '预约时段',
        width: 140,
        slots: {
          default: ({ row }: { row: ReservationItem }) => {
            return `${row.startTime.slice(0, 5)} - ${row.endTime.slice(0, 5)}`;
          },
        },
      },
      {
        field: 'status',
        title: '状态',
        width: 110,
        slots: {
          default: ({ row }: { row: ReservationItem }) => {
            const map: Record<string, { color: string; text: string }> = {
              CANCELLED: { color: 'default', text: '已取消' },
              COMPLETED: { color: 'success', text: '已完成' },
              CONFIRMED: { color: 'processing', text: '已预约' },
              EXPIRED: { color: 'error', text: '已失效' },
            };
            const item = map[row.status] || { color: 'default', text: row.status };
            return h(Tag, { color: item.color }, () => item.text);
          },
        },
      },
      { field: 'createdAt', title: '申请时间', width: 160 },
      {
        field: 'action',
        fixed: 'right',
        title: '调度操作',
        width: 160,
        slots: {
          default: ({ row }: { row: ReservationItem }) => {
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

            if (row.status === 'CONFIRMED') {
              // 管理员强制取消/释放
              buttons.push(
                h(
                  Popconfirm,
                  {
                    okText: '强制释放',
                    cancelText: '点错了',
                    title: '确定强制取消该预约并立即释放名额给候补队列吗？',
                    onConfirm: () => handleAdminCancel(row.reservationId),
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
                        () => '强制释放',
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
          return await getAdminReservationsApi({
            page: page.currentPage,
            pageSize: page.pageSize,
            resourceName: formValues.resourceName,
            status: formValues.status,
            studentNumber: formValues.studentNumber,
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

function handleRowClick(row: ReservationItem) {
  detailModalApi.setData(row);
  detailModalApi.open();
}

async function handleAdminCheckIn(reservationId: number) {
  try {
    await adminCheckInApi(reservationId);
    message.success('已完成人工代签到');
    gridApi.reload();
  } catch (err: unknown) {
    message.error((err as Error)?.message || '代签到操作失败');
  }
}

async function handleAdminCancel(reservationId: number) {
  try {
    await adminCancelReservationApi(reservationId);
    message.success('已强制取消该笔预约并回补时段名额');
    gridApi.reload();
  } catch (err: unknown) {
    message.error((err as Error)?.message || '取消操作失败');
  }
}
</script>

<template>
  <Page
    title="预约管理与台账"
    description="管理员综合监控全校研修室预约现状，处理突发时段冲突、人工代签到与名额强制释放。"
  >
    <div class="rounded-xl border border-border bg-card p-4">
      <Grid />
    </div>

    <!-- 详情弹窗 -->
    <DetailModalComponent @check-in="handleAdminCheckIn" @cancel="handleAdminCancel" @reload="gridApi.reload()" />
  </Page>
</template>
