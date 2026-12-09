<script lang="ts" setup>
import type { UserItem } from '#/api';

import { computed, ref } from 'vue';

import { useVbenModal } from '@vben/common-ui';
import { useUserStore } from '@vben/stores';

import {
  Button,
  Descriptions,
  DescriptionsItem,
  Divider,
  message,
  Popconfirm,
  Space,
  Tag,
  Tooltip,
} from 'ant-design-vue';

import { updateAdminUserRolesApi, updateAdminUserStatusApi } from '#/api';

const emit = defineEmits<{
  (e: 'reload'): void;
}>();

const userStore = useUserStore();
const user = ref<UserItem | null>(null);

const [Modal, modalApi] = useVbenModal({
  title: '用户详情与权限管理',
  class: 'w-[560px]',
  showCancelButton: false,
  showConfirmButton: false,
  onOpenChange(isOpen) {
    if (isOpen) {
      user.value = modalApi.getData() as UserItem;
    }
  },
});

// 判断是否是当前操作者本人
const isSelf = computed(() => {
  if (!user.value) return false;
  const currentUsername = userStore.userInfo?.username;
  const currentUserId = userStore.userInfo?.userId;
  return (
    user.value.username === currentUsername ||
    String(user.value.userId) === currentUserId ||
    (currentUsername === 'vben' && user.value.username === 'vben') ||
    (currentUsername === 'admin' && user.value.username === 'admin')
  );
});

// 统一解析用户角色列表（兼容后端单数 role 字段与历史 roles 数组）
const userRoles = computed(() => {
  if (!user.value) return [];
  if (user.value.roles?.length) return user.value.roles;
  return user.value.role ? [user.value.role] : [];
});

// 是否具有管理员身份
const isAdmin = computed(() => {
  return userRoles.value.some((r) => ['ADMIN', 'SUPER'].includes(r.toUpperCase()));
});

// 切换账号启用/停用
async function handleToggleStatus() {
  if (!user.value) return;
  const newStatus = user.value.status === 'ENABLED' ? 'DISABLED' : 'ENABLED';
  try {
    await updateAdminUserStatusApi(user.value.userId, newStatus);
    message.success(newStatus === 'ENABLED' ? '用户账号已启用' : '用户账号已禁用');
    user.value.status = newStatus;
    emit('reload');
  } catch (err: unknown) {
    message.error((err as Error)?.message || '操作失败');
  }
}

// 切换角色：设为管理员 / 取消管理员
async function handleToggleRole() {
  if (!user.value) return;
  if (isAdmin.value && isSelf.value) {
    message.warning('系统规则限制：禁止取消自己的管理员角色！');
    return;
  }

  const newRole = isAdmin.value ? 'USER' : 'ADMIN';
  const displayName = user.value.realName || user.value.username;
  try {
    await updateAdminUserRolesApi(user.value.userId, newRole);
    message.success(
      isAdmin.value
        ? `已取消 ${displayName} 的管理员身份，已降为普通用户`
        : `已成功将 ${displayName} 设为平台管理员`,
    );
    user.value.role = newRole;
    user.value.roles = [newRole];
    emit('reload');
  } catch (err: unknown) {
    message.error((err as Error)?.message || '角色切换失败');
  }
}
</script>

<template>
  <Modal>
    <div v-if="user" class="py-1">
      <Descriptions :column="2" size="small" bordered>
        <DescriptionsItem label="用户ID">{{ user.userId }}</DescriptionsItem>
        <DescriptionsItem label="用户名">{{ user.username }}</DescriptionsItem>
        <DescriptionsItem label="真实姓名">{{ user.realName }}</DescriptionsItem>
        <DescriptionsItem label="学号/工号">{{ user.studentNumber }}</DescriptionsItem>
        <DescriptionsItem label="电子邮箱" :span="2">{{ user.email }}</DescriptionsItem>
        <DescriptionsItem label="角色权限">
          <Space>
            <Tag
              v-for="r in userRoles"
              :key="r"
              :color="['ADMIN', 'SUPER'].includes(r.toUpperCase()) ? 'blue' : 'default'"
            >
              {{
                r.toUpperCase() === 'SUPER'
                  ? '超级管理员'
                  : r.toUpperCase() === 'ADMIN'
                    ? '系统管理员'
                    : '普通用户'
              }}
            </Tag>
          </Space>
        </DescriptionsItem>
        <DescriptionsItem label="账号状态">
          <Tag :color="user.status === 'ENABLED' ? 'success' : 'default'">
            {{ user.status === 'ENABLED' ? '正常' : '已禁用' }}
          </Tag>
        </DescriptionsItem>
        <DescriptionsItem label="注册时间" :span="2">{{ user.createdAt }}</DescriptionsItem>
      </Descriptions>

      <Divider class="my-3" />

      <!-- 角色切换与状态操作按钮 -->
      <div class="flex items-center justify-between">
        <div class="text-xs text-muted-foreground">
          <span v-if="isSelf" class="text-orange-500 font-medium">⚠️ 当前查看为您本人账号</span>
          <span v-else>可通过右侧按钮快速切换该用户管理权限</span>
        </div>

        <Space>
          <!-- 取消管理员 (如果是管理员) -->
          <template v-if="isAdmin">
            <Tooltip v-if="isSelf" title="禁止取消自己的管理员权限">
              <Button size="small" disabled>
                取消管理员
              </Button>
            </Tooltip>
            <Popconfirm
              v-else
              title="确定要取消该用户的管理员权限，将其降为普通用户吗？"
              ok-text="确认取消权限"
              cancel-text="取消"
              @confirm="handleToggleRole"
            >
              <Button size="small" danger>
                取消管理员
              </Button>
            </Popconfirm>
          </template>

          <!-- 设为管理员 (如果是普通用户) -->
          <template v-else>
            <Popconfirm
              title="确定将该普通用户提升为管理员吗？提升后其将拥有平台运营调度权限。"
              ok-text="确认提升"
              cancel-text="取消"
              @confirm="handleToggleRole"
            >
              <Button size="small" type="primary">
                设为管理员
              </Button>
            </Popconfirm>
          </template>

          <!-- 启用 / 禁用 账号 -->
          <Popconfirm
            :title="`确认${user.status === 'ENABLED' ? '禁用' : '启用'}该用户吗？`"
            ok-text="确认"
            cancel-text="取消"
            @confirm="handleToggleStatus"
          >
            <Button
              size="small"
              :danger="user.status === 'ENABLED'"
            >
              {{ user.status === 'ENABLED' ? '禁用账号' : '启用账号' }}
            </Button>
          </Popconfirm>
        </Space>
      </div>
    </div>
  </Modal>
</template>
