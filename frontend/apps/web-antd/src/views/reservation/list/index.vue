<script lang="ts" setup>
import type { ReservationItem } from '#/api';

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
  Tooltip,
} from 'ant-design-vue';

import {
  cancelReservationApi,
  checkInReservationApi,
  completeReservationApi,
  getMyReservationsApi,
} from '#/api';
import { useVbenVxeGrid } from '#/adapter/vxe-table';

const drawerVisible = ref(false);
const currentRecord = ref<null | ReservationItem>(null);

const statusMap: Record<string, { color: string; text: string }> = {
  CANCELLED: { color: 'default', text: '已取消' },
  COMPLETED: { color: 'success', text: '已完成' },
  CONFIRMED: { color: 'processing', text: '已预约' },
  EXPIRED: { color: 'error', text: '已失效' },
};

const [Grid, gridApi] = useVbenVxeGrid<ReservationItem>({
  gridEvents: {
    cellClick: ({ row }: { row: ReservationItem }) => handleOpenDetail(row),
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
        label: '预约日期',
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
        label: '预约状态',
        formItemClass: 'flex-1 min-w-[150px]',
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
    ],
  },
  gridOptions: {
    columns: [
      { field: 'reservationId', title: '预约ID', width: 90 },
      { field: 'resourceName', title: '研修室名称', minWidth: 160 },
      { field: 'slotDate', title: '预约日期', width: 120 },
      {
        field: 'timeRange',
        title: '时段',
        width: 140,
        slots: {
          default: ({ row }: { row: ReservationItem }) =>
            `${row.startTime.slice(0, 5)} - ${row.endTime.slice(0, 5)}`,
        },
      },
      {
        field: 'status',
        title: '预约状态',
        width: 120,
        slots: {
          default: ({ row }: { row: ReservationItem }) => {
            const item = statusMap[row.status] || { color: 'default', text: row.status };
            return h(Tag, { color: item.color }, () => item.text);
          },
        },
      },
      { field: 'createdAt', title: '提交时间', width: 160 },
      {
        field: 'action',
        fixed: 'right',
        title: '详情',
        width: 90,
        slots: {
          default: ({ row }: { row: ReservationItem }) => {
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
          return await getMyReservationsApi({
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

function handleOpenDetail(row: ReservationItem) {
  currentRecord.value = row;
  drawerVisible.value = true;
}

async function handleCheckIn(reservationId: number) {
  try {
    await checkInReservationApi(reservationId);
    message.success('签到打卡成功！');
    if (currentRecord.value) {
      currentRecord.value.checkedInAt = new Date().toISOString();
      currentRecord.value.canCheckIn = false;
    }
    gridApi.reload();
  } catch {
    // 错误提示由全局响应拦截器统一处理
  }
}

async function handleComplete(reservationId: number) {
  try {
    await completeReservationApi(reservationId);
    message.success('预约已标记为完成');
    drawerVisible.value = false;
    gridApi.reload();
  } catch {
    // 错误提示由全局响应拦截器统一处理
  }
}

async function handleCancel(reservationId: number) {
  try {
    await cancelReservationApi(reservationId);
    message.success('预约已取消');
    drawerVisible.value = false;
    gridApi.reload();
  } catch {
    // 错误提示由全局响应拦截器统一处理
  }
}
</script>

<template>
  <Page
    title="我的预约记录"
    description="查看您的所有预约记录，点击记录行或操作列「详情」可在右侧抽屉中查看详情、签到或取消预约。"
  >
    <div class="rounded-xl border border-border bg-card p-4">
      <Grid />
    </div>

    <!-- 详情抽屉 (Drawer + Card) -->
    <Drawer
      v-model:open="drawerVisible"
      title="预约记录详情"
      :width="540"
      :destroy-on-close="true"
    >
      <div v-if="currentRecord" class="space-y-4">
        <Card :bordered="false" class="rounded-xl border border-border bg-card shadow-none">
          <Descriptions :column="1" size="small" bordered>
            <DescriptionsItem label="预约编号">{{ currentRecord.reservationId }}</DescriptionsItem>
            <DescriptionsItem label="借用研修室">{{ currentRecord.resourceName }}</DescriptionsItem>
            <DescriptionsItem label="预约日期">{{ currentRecord.slotDate }}</DescriptionsItem>
            <DescriptionsItem label="预约时段">
              {{ currentRecord.startTime.slice(0, 5) }} - {{ currentRecord.endTime.slice(0, 5) }}
            </DescriptionsItem>
            <DescriptionsItem label="预约状态">
              <Tag :color="statusMap[currentRecord.status]?.color || 'default'">
                {{ statusMap[currentRecord.status]?.text || currentRecord.status }}
              </Tag>
            </DescriptionsItem>
            <DescriptionsItem label="签到核销">
              <span v-if="currentRecord.checkedInAt" class="text-green-600 font-medium">
                已签到 ({{ currentRecord.checkedInAt.slice(11, 16) }})
              </span>
              <span v-else-if="currentRecord.status === 'CONFIRMED'" class="text-orange-500 font-medium">
                未签到
              </span>
              <span v-else class="text-muted-foreground">-</span>
            </DescriptionsItem>
            <DescriptionsItem
              v-if="currentRecord.status === 'CONFIRMED' && !currentRecord.checkedInAt && currentRecord.checkinDeadline"
              label="签到截止"
            >
              <span class="font-mono text-foreground">
                {{ currentRecord.checkinDeadline.replace('T', ' ').slice(0, 16) }}
              </span>
            </DescriptionsItem>
            <DescriptionsItem label="申请时间">{{ currentRecord.createdAt }}</DescriptionsItem>
            <DescriptionsItem label="研讨说明">{{ currentRecord.remark || '无' }}</DescriptionsItem>
          </Descriptions>
        </Card>
      </div>

      <template #footer>
        <div v-if="currentRecord && currentRecord.status === 'CONFIRMED'" class="flex justify-end gap-2">
          <Tooltip
            v-if="!currentRecord.checkedInAt"
            :title="
              currentRecord.canCheckIn
                ? ''
                : currentRecord.checkinDeadline
                  ? `仅可在签到时间窗内打卡（截止：${currentRecord.checkinDeadline.replace('T', ' ').slice(0, 16)}）`
                  : '当前不在可签到时间范围内'
            "
          >
            <span class="inline-block">
              <Button
                type="primary"
                :disabled="!currentRecord.canCheckIn"
                @click="handleCheckIn(currentRecord.reservationId)"
              >
                现场签到打卡
              </Button>
            </span>
          </Tooltip>
          <Popconfirm
            v-if="currentRecord.checkedInAt"
            title="确认提前结束并完成本次预约吗？完成后名额不再回补。"
            ok-text="确认完成"
            cancel-text="取消"
            @confirm="handleComplete(currentRecord.reservationId)"
          >
            <Button type="primary">完成预约</Button>
          </Popconfirm>
          <Popconfirm
            title="确认取消该预约吗？取消后时段名额将自动顺延给候补队列。"
            ok-text="确认取消"
            cancel-text="点错了"
            @confirm="handleCancel(currentRecord.reservationId)"
          >
            <Button danger>取消预约</Button>
          </Popconfirm>
        </div>
        <div v-else class="flex justify-end">
          <Button @click="drawerVisible = false">关闭</Button>
        </div>
      </template>
    </Drawer>
  </Page>
</template>
