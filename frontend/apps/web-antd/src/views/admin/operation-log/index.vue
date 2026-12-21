<script lang="ts" setup>
import type { OperationLogItem } from '#/api';

import { h, ref } from 'vue';

import { Page } from '@vben/common-ui';

import {
  Button,
  Card,
  Descriptions,
  DescriptionsItem,
  Drawer,
  Tag,
} from 'ant-design-vue';

import { getAdminOperationLogsApi } from '#/api';
import { useVbenVxeGrid } from '#/adapter/vxe-table';

const drawerVisible = ref(false);
const currentRecord = ref<null | OperationLogItem>(null);

const moduleOptions = [
  { label: '用户 (USER)', value: 'USER' },
  { label: '分类 (CATEGORY)', value: 'CATEGORY' },
  { label: '研修室 (RESOURCE)', value: 'RESOURCE' },
  { label: '时段 (RESOURCE_SLOT)', value: 'RESOURCE_SLOT' },
  { label: '预约 (RESERVATION)', value: 'RESERVATION' },
  { label: '候补 (WAITLIST)', value: 'WAITLIST' },
];

function formatDateTime(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 19) : '-';
}

function formatDetailJson(value?: null | string) {
  if (!value) return '-';
  try {
    return JSON.stringify(JSON.parse(value), null, 2);
  } catch {
    return value;
  }
}

const [Grid] = useVbenVxeGrid<OperationLogItem>({
  gridEvents: {
    cellClick: ({ row }: { row: OperationLogItem }) => handleOpenDetail(row),
  },
  formOptions: {
    layout: 'inline',
    showCollapseButton: false,
    actionPosition: 'right',
    actionWrapperClass: 'self-center pb-0 shrink-0',
    wrapperClass: 'flex flex-wrap items-center gap-3 w-full',
    commonConfig: {
      componentProps: {
        class: 'w-full',
      },
    },
    schema: [
      {
        component: 'Select',
        fieldName: 'module',
        label: '业务模块',
        formItemClass: 'min-w-[180px] flex-1',
        componentProps: {
          placeholder: '全部模块',
          allowClear: true,
          options: moduleOptions,
        },
      },
      {
        component: 'Input',
        fieldName: 'action',
        label: '操作类型',
        formItemClass: 'min-w-[150px] flex-1',
        componentProps: {
          placeholder: '如 CREATE / CANCEL',
          allowClear: true,
        },
      },
      {
        component: 'Select',
        fieldName: 'result',
        label: '结果',
        formItemClass: 'min-w-[130px] flex-1',
        componentProps: {
          placeholder: '全部结果',
          allowClear: true,
          options: [
            { label: '成功', value: 'SUCCESS' },
            { label: '失败', value: 'FAILURE' },
          ],
        },
      },
      {
        component: 'Input',
        fieldName: 'traceId',
        label: 'TraceId',
        formItemClass: 'min-w-[180px] flex-1',
        componentProps: {
          placeholder: '精确匹配链路 ID',
          allowClear: true,
        },
      },
      {
        component: 'RangePicker',
        fieldName: 'dateRange',
        label: '操作日期',
        formItemClass: 'min-w-[220px] flex-1',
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
      { field: 'logId', title: '日志ID', width: 90 },
      {
        field: 'operatorUsername',
        title: '操作人',
        width: 120,
        slots: {
          default: ({ row }: { row: OperationLogItem }) =>
            row.operatorUsername || (row.operatorUserId ? `用户#${row.operatorUserId}` : '系统任务'),
        },
      },
      {
        field: 'module',
        title: '业务模块',
        width: 140,
        slots: {
          default: ({ row }: { row: OperationLogItem }) =>
            h(Tag, { color: 'blue' }, () => row.module),
        },
      },
      { field: 'action', title: '操作类型', width: 140 },
      {
        field: 'target',
        title: '操作对象',
        minWidth: 150,
        slots: {
          default: ({ row }: { row: OperationLogItem }) => {
            if (!row.targetType && !row.targetId) return '-';
            return `${row.targetType || '-'}${row.targetId ? ` #${row.targetId}` : ''}`;
          },
        },
      },
      {
        field: 'result',
        title: '结果',
        width: 90,
        slots: {
          default: ({ row }: { row: OperationLogItem }) => {
            const isSuccess = row.result === 'SUCCESS';
            return h(
              Tag,
              { color: isSuccess ? 'success' : 'error' },
              () => (isSuccess ? '成功' : '失败'),
            );
          },
        },
      },
      {
        field: 'traceId',
        title: 'TraceId',
        minWidth: 160,
        showOverflow: true,
      },
      {
        field: 'createdAt',
        title: '操作时间',
        width: 170,
        slots: {
          default: ({ row }: { row: OperationLogItem }) =>
            formatDateTime(row.createdAt),
        },
      },
      {
        field: 'actionCol',
        fixed: 'right',
        title: '操作',
        width: 80,
        slots: {
          default: ({ row }: { row: OperationLogItem }) => {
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
          return await getAdminOperationLogsApi({
            action: formValues.action || undefined,
            endDate: dateRange?.[1],
            module: formValues.module || undefined,
            page: page.currentPage,
            pageSize: page.pageSize,
            result: formValues.result || undefined,
            startDate: dateRange?.[0],
            traceId: formValues.traceId || undefined,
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

function handleOpenDetail(row: OperationLogItem) {
  currentRecord.value = row;
  drawerVisible.value = true;
}
</script>

<template>
  <Page
    title="操作审计日志"
    description="检索平台关键业务操作审计记录，支持按模块、操作类型、结果、链路 TraceId 及日期范围追踪排查。"
  >
    <div class="rounded-xl border border-border bg-card p-4">
      <Grid />
    </div>

    <Drawer
      v-model:open="drawerVisible"
      title="审计日志详情"
      :width="620"
      :destroy-on-close="true"
    >
      <div v-if="currentRecord" class="space-y-4">
        <Card :bordered="false" class="rounded-xl border border-border bg-card shadow-none">
          <Descriptions :column="1" size="small" bordered>
            <DescriptionsItem label="日志编号">{{ currentRecord.logId }}</DescriptionsItem>
            <DescriptionsItem label="操作人">
              {{
                currentRecord.operatorUsername ||
                  (currentRecord.operatorUserId ? `用户#${currentRecord.operatorUserId}` : '系统任务')
              }}
            </DescriptionsItem>
            <DescriptionsItem label="业务模块">
              <Tag color="blue">{{ currentRecord.module }}</Tag>
            </DescriptionsItem>
            <DescriptionsItem label="操作类型">{{ currentRecord.action }}</DescriptionsItem>
            <DescriptionsItem label="操作对象">
              {{ currentRecord.targetType || '-' }}{{ currentRecord.targetId ? ` #${currentRecord.targetId}` : '' }}
            </DescriptionsItem>
            <DescriptionsItem label="执行结果">
              <Tag :color="currentRecord.result === 'SUCCESS' ? 'success' : 'error'">
                {{ currentRecord.result === 'SUCCESS' ? '成功' : '失败' }}
              </Tag>
            </DescriptionsItem>
            <DescriptionsItem label="请求 ID (requestId)">
              <span class="font-mono text-xs">{{ currentRecord.requestId || '-' }}</span>
            </DescriptionsItem>
            <DescriptionsItem label="链路追踪 (traceId)">
              <span class="font-mono text-xs">{{ currentRecord.traceId || '-' }}</span>
            </DescriptionsItem>
            <DescriptionsItem label="客户端 IP">
              <span class="font-mono text-xs">{{ currentRecord.ipAddress || '-' }}</span>
            </DescriptionsItem>
            <DescriptionsItem label="User-Agent">
              <span class="break-all text-xs text-muted-foreground">{{ currentRecord.userAgent || '-' }}</span>
            </DescriptionsItem>
            <DescriptionsItem label="操作时间">
              {{ formatDateTime(currentRecord.createdAt) }}
            </DescriptionsItem>
            <DescriptionsItem label="操作详情 JSON">
              <pre
                class="max-h-[280px] overflow-auto rounded-md bg-muted/40 p-2 font-mono text-xs text-foreground"
              >{{ formatDetailJson(currentRecord.detailJson) }}</pre>
            </DescriptionsItem>
          </Descriptions>
        </Card>
      </div>

      <template #footer>
        <div class="flex justify-end">
          <Button @click="drawerVisible = false">关闭</Button>
        </div>
      </template>
    </Drawer>
  </Page>
</template>
