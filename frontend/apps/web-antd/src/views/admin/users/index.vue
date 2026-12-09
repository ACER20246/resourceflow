<script lang="ts" setup>
import type { UserItem } from '#/api';

import { h } from 'vue';

import { Page, useVbenModal } from '@vben/common-ui';

import { Button, message, Popconfirm, Tag } from 'ant-design-vue';

import { getAdminUsersApi, updateAdminUserStatusApi } from '#/api';
import { useVbenVxeGrid } from '#/adapter/vxe-table';

import UserDetailModal from './modules/user-detail-modal.vue';

const [UserDetailModalComponent, userDetailModalApi] = useVbenModal({
  connectedComponent: UserDetailModal,
});

const [Grid, gridApi] = useVbenVxeGrid<UserItem>({
  gridEvents: {
    cellClick: ({ row }: { row: UserItem }) => handleViewDetail(row),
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
        fieldName: 'realName',
        label: '姓名',
        formItemClass: 'flex-1 min-w-[160px]',
        componentProps: {
          placeholder: '输入真实姓名',
          allowClear: true,
        },
      },
      {
        component: 'Input',
        fieldName: 'studentNumber',
        label: '学号/工号',
        formItemClass: 'flex-1 min-w-[160px]',
        componentProps: {
          placeholder: '输入学号或工号',
          allowClear: true,
        },
      },
      {
        component: 'Select',
        fieldName: 'status',
        label: '账号状态',
        formItemClass: 'flex-1 min-w-[140px]',
        componentProps: {
          placeholder: '全部状态',
          allowClear: true,
          options: [
            { label: '正常', value: 'ENABLED' },
            { label: '已禁用', value: 'DISABLED' },
          ],
        },
      },
    ],
  },
  gridOptions: {
    columns: [
      { field: 'userId', title: '用户ID', width: 80 },
      { field: 'username', title: '用户名', width: 120 },
      { field: 'studentNumber', title: '学号/工号', width: 140 },
      { field: 'email', title: '邮箱', minWidth: 180 },
      {
        field: 'role',
        title: '角色',
        width: 140,
        slots: {
          default: ({ row }: { row: UserItem }) => {
            const roleList = row.roles?.length
              ? row.roles
              : row.role
                ? [row.role]
                : [];
            return roleList.map((r: string) => {
              const upper = r.toUpperCase();
              return h(
                Tag,
                {
                  key: r,
                  color: upper === 'ADMIN' || upper === 'SUPER' ? 'blue' : 'default',
                },
                () => (upper === 'SUPER' ? '超级管理员' : upper === 'ADMIN' ? '管理员' : '普通用户'),
              );
            });
          },
        },
      },
      {
        field: 'status',
        title: '账号状态',
        width: 110,
        slots: {
          default: ({ row }: { row: UserItem }) => {
            const isEnabled = row.status === 'ENABLED';
            return h(
              Tag,
              { color: isEnabled ? 'success' : 'default' },
              () => (isEnabled ? '正常' : '已禁用'),
            );
          },
        },
      },
      { field: 'createdAt', title: '注册时间', width: 160 },
      {
        field: 'action',
        fixed: 'right',
        title: '操作',
        width: 150,
        slots: {
          default: ({ row }: { row: UserItem }) => {
            const toggleText = row.status === 'ENABLED' ? '禁用' : '启用';
            const toggleStatus = row.status === 'ENABLED' ? 'DISABLED' : 'ENABLED';
            return h('div', { class: 'flex items-center space-x-1' }, [
              h(
                Button,
                {
                  size: 'small',
                  type: 'link',
                  onClick: (e: MouseEvent) => {
                    e.stopPropagation();
                    handleViewDetail(row);
                  },
                },
                () => '详情 / 权限',
              ),
              h(
                Popconfirm,
                {
                  okText: '确认',
                  cancelText: '取消',
                  title: `确认${toggleText}该用户账号吗？`,
                  onConfirm: () => handleToggleStatus(row.userId, toggleStatus),
                },
                {
                  default: () =>
                    h(
                      Button,
                      {
                        danger: row.status === 'ENABLED',
                        size: 'small',
                        type: 'link',
                        onClick: (e: MouseEvent) => e.stopPropagation(),
                      },
                      () => toggleText,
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
          return await getAdminUsersApi({
            page: page.currentPage,
            pageSize: page.pageSize,
            username: formValues.realName,
            studentNumber: formValues.studentNumber,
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

function handleViewDetail(row: UserItem) {
  userDetailModalApi.setData(row);
  userDetailModalApi.open();
}

async function handleToggleStatus(userId: number, status: 'ENABLED' | 'DISABLED') {
  try {
    await updateAdminUserStatusApi(userId, status);
    message.success(status === 'ENABLED' ? '用户已启用' : '用户已禁用');
    gridApi.reload();
  } catch (err: unknown) {
    message.error((err as Error)?.message || '操作失败');
  }
}
</script>

<template>
  <Page
    title="用户管理"
    description="管理平台注册用户，查看个人详情、切换管理员角色权限、启用或禁用账号访问。"
  >
    <div class="rounded-xl border border-border bg-card p-4">
      <Grid />
    </div>

    <!-- 用户详情与权限切换弹窗 -->
    <UserDetailModalComponent @reload="gridApi.reload()" />
  </Page>
</template>
