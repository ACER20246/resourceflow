<script lang="ts" setup>
import type { UserNotificationItem } from '#/api';

import { h, ref } from 'vue';
import { useRouter } from 'vue-router';

import { Page } from '@vben/common-ui';

import {
  Badge,
  Button,
  Card,
  Descriptions,
  DescriptionsItem,
  Drawer,
  message,
  Popconfirm,
  Tag,
} from 'ant-design-vue';

import {
  getMyNotificationsApi,
  markAllNotificationsReadApi,
  markNotificationReadApi,
} from '#/api';
import { useVbenVxeGrid } from '#/adapter/vxe-table';

const router = useRouter();
const drawerVisible = ref(false);
const currentRecord = ref<null | UserNotificationItem>(null);
const markingAll = ref(false);

const typeMap: Record<string, { color: string; link?: string; text: string }> = {
  RESERVATION_EXPIRED: {
    color: 'error',
    link: '/reservation/list',
    text: '预约过期',
  },
  WAITLIST_PROMOTED: {
    color: 'success',
    link: '/reservation/waitlist',
    text: '候补递补',
  },
};

function formatDateTime(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 19) : '-';
}

const [Grid, gridApi] = useVbenVxeGrid<UserNotificationItem>({
  gridEvents: {
    cellClick: ({ row }: { row: UserNotificationItem }) => handleOpenDetail(row),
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
        component: 'Select',
        fieldName: 'unreadOnly',
        label: '阅读状态',
        formItemClass: 'w-[220px]',
        componentProps: {
          placeholder: '全部消息',
          allowClear: true,
          options: [
            { label: '仅看未读', value: true },
            { label: '全部消息', value: false },
          ],
        },
      },
    ],
  },
  gridOptions: {
    columns: [
      {
        field: 'isRead',
        title: '状态',
        width: 90,
        slots: {
          default: ({ row }: { row: UserNotificationItem }) => {
            return h(Badge, {
              status: row.isRead === 1 ? 'default' : 'processing',
              text: row.isRead === 1 ? '已读' : '未读',
            });
          },
        },
      },
      {
        field: 'type',
        title: '通知类型',
        width: 120,
        slots: {
          default: ({ row }: { row: UserNotificationItem }) => {
            const info = typeMap[row.type] || {
              color: 'blue',
              text: row.type || '系统通知',
            };
            return h(Tag, { color: info.color }, () => info.text);
          },
        },
      },
      { field: 'title', title: '标题', minWidth: 180 },
      {
        field: 'content',
        title: '内容',
        minWidth: 260,
        showOverflow: true,
      },
      {
        field: 'createdAt',
        title: '发送时间',
        width: 170,
        slots: {
          default: ({ row }: { row: UserNotificationItem }) =>
            formatDateTime(row.createdAt),
        },
      },
      {
        field: 'action',
        fixed: 'right',
        title: '操作',
        width: 150,
        slots: {
          default: ({ row }: { row: UserNotificationItem }) => {
            const buttons = [
              h(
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
              ),
            ];
            if (row.isRead !== 1) {
              buttons.push(
                h(
                  Button,
                  {
                    size: 'small',
                    type: 'link',
                    onClick: (e: MouseEvent) => {
                      e.stopPropagation();
                      handleMarkRead(row.notificationId);
                    },
                  },
                  () => '标为已读',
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
          return await getMyNotificationsApi({
            page: page.currentPage,
            pageSize: page.pageSize,
            unreadOnly: formValues.unreadOnly,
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

async function handleOpenDetail(row: UserNotificationItem) {
  currentRecord.value = row;
  drawerVisible.value = true;
  if (row.isRead !== 1) {
    await handleMarkRead(row.notificationId, true);
  }
}

async function handleMarkRead(notificationId: number, silent = false) {
  try {
    await markNotificationReadApi(notificationId);
    if (currentRecord.value?.notificationId === notificationId) {
      currentRecord.value.isRead = 1;
    }
    if (!silent) {
      message.success('已标记为已读');
    }
    gridApi.reload();
  } catch {
    // 错误提示由全局响应拦截器统一处理
  }
}

async function handleMarkAllRead() {
  markingAll.value = true;
  try {
    const count = await markAllNotificationsReadApi();
    message.success(count > 0 ? `已将 ${count} 条通知标记为已读` : '当前没有未读通知');
    if (currentRecord.value) {
      currentRecord.value.isRead = 1;
    }
    gridApi.reload();
  } catch {
    // 错误提示由全局响应拦截器统一处理
  } finally {
    markingAll.value = false;
  }
}

function handleGoRelated(row: UserNotificationItem) {
  const link = typeMap[row.type]?.link;
  if (link) {
    drawerVisible.value = false;
    router.push(link);
  }
}
</script>

<template>
  <Page
    title="消息通知中心"
    description="查看候补递补成功、预约过期等系统站内通知，支持按未读筛选与批量已读。"
  >
    <div class="rounded-xl border border-border bg-card p-4">
      <Grid>
        <template #toolbar-actions>
          <Popconfirm
            title="确认将全部未读通知标记为已读吗？"
            ok-text="确认"
            cancel-text="取消"
            @confirm="handleMarkAllRead"
          >
            <Button :loading="markingAll" type="primary">全部标记已读</Button>
          </Popconfirm>
        </template>
      </Grid>
    </div>

    <Drawer
      v-model:open="drawerVisible"
      title="通知详情"
      :width="520"
      :destroy-on-close="true"
    >
      <div v-if="currentRecord" class="space-y-4">
        <Card :bordered="false" class="rounded-xl border border-border bg-card shadow-none">
          <Descriptions :column="1" size="small" bordered>
            <DescriptionsItem label="通知编号">{{ currentRecord.notificationId }}</DescriptionsItem>
            <DescriptionsItem label="通知类型">
              <Tag :color="typeMap[currentRecord.type]?.color || 'blue'">
                {{ typeMap[currentRecord.type]?.text || currentRecord.type || '系统通知' }}
              </Tag>
            </DescriptionsItem>
            <DescriptionsItem label="阅读状态">
              <Badge
                :status="currentRecord.isRead === 1 ? 'default' : 'processing'"
                :text="currentRecord.isRead === 1 ? '已读' : '未读'"
              />
            </DescriptionsItem>
            <DescriptionsItem label="发送时间">
              {{ formatDateTime(currentRecord.createdAt) }}
            </DescriptionsItem>
            <DescriptionsItem label="通知标题">{{ currentRecord.title }}</DescriptionsItem>
            <DescriptionsItem label="通知内容">
              <div class="whitespace-pre-wrap leading-relaxed text-foreground">
                {{ currentRecord.content }}
              </div>
            </DescriptionsItem>
          </Descriptions>
        </Card>
      </div>

      <template #footer>
        <div class="flex justify-end gap-2">
          <Button
            v-if="currentRecord && typeMap[currentRecord.type]?.link"
            type="primary"
            @click="handleGoRelated(currentRecord)"
          >
            前往相关记录
          </Button>
          <Button @click="drawerVisible = false">关闭</Button>
        </div>
      </template>
    </Drawer>
  </Page>
</template>
