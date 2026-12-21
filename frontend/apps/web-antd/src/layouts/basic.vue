<script lang="ts" setup>
import type { NotificationItem } from '@vben/layouts';

import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { useRouter } from 'vue-router';

import { AuthenticationLoginExpiredModal } from '@vben/common-ui';
import { useWatermark } from '@vben/hooks';
import {
  BasicLayout,
  LockScreen,
  Notification,
  UserDropdown,
} from '@vben/layouts';
import { preferences, usePreferences } from '@vben/preferences';
import { useAccessStore, useUserStore } from '@vben/stores';

import {
  getMyNotificationsApi,
  getUnreadNotificationCountApi,
  markAllNotificationsReadApi,
  markNotificationReadApi,
} from '#/api';
import { useAuthStore } from '#/store';
import LoginForm from '#/views/_core/authentication/login.vue';

const notifications = ref<NotificationItem[]>([]);
const unreadCount = ref(0);
let notificationTimer: ReturnType<typeof setInterval> | null = null;

function resolveNotificationLink(type?: string) {
  if (type === 'WAITLIST_PROMOTED') return '/reservation/waitlist';
  if (type === 'RESERVATION_EXPIRED') return '/reservation/list';
  return '/notifications/index';
}

function formatNotificationTime(value?: string) {
  if (!value) return '';
  return value.replace('T', ' ').slice(0, 16);
}

async function loadNotifications() {
  if (!accessStore.accessToken) return;
  try {
    const [pageRes, count] = await Promise.all([
      getMyNotificationsApi({ page: 1, pageSize: 10 }),
      getUnreadNotificationCountApi(),
    ]);
    unreadCount.value = count ?? 0;
    notifications.value = (pageRes.records || []).map((item) => ({
      id: item.notificationId,
      avatar: preferences.app.defaultAvatar,
      date: formatNotificationTime(item.createdAt),
      isRead: item.isRead === 1,
      link: resolveNotificationLink(item.type),
      message: item.content,
      title: item.title,
    }));
  } catch {
    // 静默忽略轮询失败，避免打断用户操作
  }
}

const router = useRouter();
const userStore = useUserStore();
const authStore = useAuthStore();
const accessStore = useAccessStore();
const { destroyWatermark, updateWatermark } = useWatermark();
const { isDark } = usePreferences();
const showDot = computed(
  () => unreadCount.value > 0 || notifications.value.some((item) => !item.isRead),
);

const menus = computed(() => [
  {
    handler: () => {
      router.push('/profile');
    },
    icon: 'lucide:user',
    text: '个人中心',
  },
]);

const avatar = computed(() => {
  return userStore.userInfo?.avatar ?? preferences.app.defaultAvatar;
});

const isAdmin = computed(() => {
  const role = (userStore.userInfo as { role?: string } | null)?.role;
  const roles = [
    ...(userStore.userRoles || []),
    ...(userStore.userInfo?.roles || []),
    ...(role ? [role] : []),
  ];
  return roles.some((r) => ['ADMIN', 'SUPER'].includes(String(r).toUpperCase()));
});

const userDescription = computed(() => {
  const email = (userStore.userInfo as { email?: null | string } | null)?.email;
  return email || userStore.userInfo?.username || '校园认证用户';
});

async function handleLogout() {
  await authStore.logout(false);
}

async function handleNoticeClear() {
  try {
    await markAllNotificationsReadApi();
    unreadCount.value = 0;
    await loadNotifications();
  } catch {
    // 全局拦截器处理错误提示
  }
}

async function markRead(id: number | string) {
  const numericId = Number(id);
  const item = notifications.value.find((item) => item.id === id);
  if (!item || item.isRead || Number.isNaN(numericId)) return;
  try {
    await markNotificationReadApi(numericId);
    item.isRead = true;
    unreadCount.value = Math.max(0, unreadCount.value - 1);
  } catch {
    // 全局拦截器处理错误提示
  }
}

async function remove(id: number | string) {
  await markRead(id);
  notifications.value = notifications.value.filter((item) => item.id !== id);
}

async function handleMakeAll() {
  try {
    await markAllNotificationsReadApi();
    notifications.value.forEach((item) => (item.isRead = true));
    unreadCount.value = 0;
  } catch {
    // 全局拦截器处理错误提示
  }
}

const viewAll = () => {
  router.push('/notifications/index');
};

const handleClick = async (item: NotificationItem) => {
  if (item.id && !item.isRead) {
    await markRead(item.id);
  }
  // 如果通知项有链接，点击时跳转
  if (item.link) {
    navigateTo(item.link, item.query, item.state);
  }
};

onMounted(() => {
  loadNotifications();
  notificationTimer = setInterval(() => {
    loadNotifications();
  }, 30_000);
});

onBeforeUnmount(() => {
  if (notificationTimer) {
    clearInterval(notificationTimer);
    notificationTimer = null;
  }
});

function navigateTo(
  link: string,
  query?: Record<string, any>,
  state?: Record<string, any>,
) {
  if (link.startsWith('http://') || link.startsWith('https://')) {
    // 外部链接，在新标签页打开
    window.open(link, '_blank');
  } else {
    // 内部路由链接，支持 query 参数和 state
    router.push({
      path: link,
      query: query || {},
      state,
    });
  }
}

watch(
  () => ({
    enable: preferences.app.watermark,
    content: preferences.app.watermarkContent,
    isDark: isDark.value,
  }),
  async ({ enable, content, isDark: isDarkValue }) => {
    if (enable) {
      const watermarkColor = isDarkValue
        ? 'rgba(255, 255, 255, 0.12)'
        : 'rgba(0, 0, 0, 0.12)';

      await updateWatermark({
        advancedStyle: {
          colorStops: [
            {
              color: watermarkColor,
              offset: 0,
            },
            {
              color: watermarkColor,
              offset: 1,
            },
          ],
          type: 'linear',
        },
        content:
          content ||
          `${userStore.userInfo?.username} - ${userStore.userInfo?.realName}`,
      });
    } else {
      destroyWatermark();
    }
  },
  {
    immediate: true,
  },
);
</script>

<template>
  <BasicLayout
    :avatar
    :text="userStore.userInfo?.realName"
    @clear-preferences-and-logout="handleLogout"
    @logout="handleLogout"
  >
    <template #user-dropdown>
      <UserDropdown
        :avatar
        :menus
        :text="userStore.userInfo?.realName || userStore.userInfo?.username"
        :description="userDescription"
        :tag-text="isAdmin ? '管理员' : '普通用户'"
        @clear-preferences-and-logout="handleLogout"
        @logout="handleLogout"
      />
    </template>
    <template #notification>
      <Notification
        :dot="showDot"
        :notifications="notifications"
        @clear="handleNoticeClear"
        @read="(item) => item.id && markRead(item.id)"
        @remove="(item) => item.id && remove(item.id)"
        @make-all="handleMakeAll"
        @on-click="handleClick"
        @view-all="viewAll"
      />
    </template>
    <template #extra>
      <AuthenticationLoginExpiredModal
        v-model:open="accessStore.loginExpired"
        :avatar
      >
        <LoginForm />
      </AuthenticationLoginExpiredModal>
    </template>
    <template #lock-screen>
      <LockScreen :avatar @to-login="handleLogout" />
    </template>
  </BasicLayout>
</template>
