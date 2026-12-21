<script lang="ts" setup>
import type { ReservationItem, RoomItem } from '#/api';
import type { WorkbenchProjectItem, WorkbenchQuickNavItem } from '@vben/common-ui';

import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';

import { WorkbenchProject, WorkbenchQuickNav } from '@vben/common-ui';
import { preferences } from '@vben/preferences';
import { useUserStore } from '@vben/stores';
import { openWindow } from '@vben/utils';

import {
  Button,
  Card,
  Descriptions,
  DescriptionsItem,
  Drawer,
  Empty,
  message,
  Popconfirm,
  Space,
  Spin,
  Tag,
  Tooltip,
} from 'ant-design-vue';

import {
  cancelReservationApi,
  checkInReservationApi,
  completeReservationApi,
  getMyReservationsApi,
  getRoomsApi,
} from '#/api';

const userStore = useUserStore();
const router = useRouter();

const loading = ref(false);
const upcomingReservation = ref<ReservationItem | null>(null);
const detailDrawerVisible = ref(false);
const currentDetail = ref<ReservationItem | null>(null);

const statusMap: Record<string, { color: string; text: string }> = {
  CANCELLED: { color: 'default', text: '已取消' },
  COMPLETED: { color: 'success', text: '已完成' },
  CONFIRMED: { color: 'processing', text: '已预约' },
  EXPIRED: { color: 'error', text: '已失效' },
};

async function loadUpcomingReservation() {
  loading.value = true;
  try {
    const res = await getMyReservationsApi({ page: 1, pageSize: 10 });
    const records = res.records || [];
    // 找出已预约状态中最近的一条
    const activeList = records
      .filter((r) => r.status === 'CONFIRMED')
      .sort((a, b) => {
        const timeA = new Date(`${a.slotDate}T${a.startTime}`).getTime();
        const timeB = new Date(`${b.slotDate}T${b.startTime}`).getTime();
        return timeA - timeB;
      });
    upcomingReservation.value = activeList[0] || null;
  } catch (error) {
    console.error('加载临近预约失败', error);
  } finally {
    loading.value = false;
  }
}

async function handleCheckIn(reservationId: number) {
  try {
    await checkInReservationApi(reservationId);
    message.success('签到打卡成功！欢迎使用研修室。');
    loadUpcomingReservation();
    if (currentDetail.value && currentDetail.value.reservationId === reservationId) {
      currentDetail.value.checkedInAt = new Date().toISOString();
      currentDetail.value.canCheckIn = false;
    }
    if (upcomingReservation.value && upcomingReservation.value.reservationId === reservationId) {
      upcomingReservation.value.checkedInAt = new Date().toISOString();
      upcomingReservation.value.canCheckIn = false;
    }
  } catch {
    // 错误提示由全局响应拦截器统一处理
  }
}

async function handleComplete(reservationId: number) {
  try {
    await completeReservationApi(reservationId);
    message.success('预约已标记为完成');
    detailDrawerVisible.value = false;
    loadUpcomingReservation();
  } catch {
    // 错误提示由全局响应拦截器统一处理
  }
}

async function handleCancel(reservationId: number) {
  try {
    await cancelReservationApi(reservationId);
    message.success('预约已取消');
    detailDrawerVisible.value = false;
    loadUpcomingReservation();
  } catch {
    // 错误提示由全局响应拦截器统一处理
  }
}

function handleOpenDetail(item: ReservationItem) {
  currentDetail.value = item;
  detailDrawerVisible.value = true;
}

const roomCardColors = ['#006be6', '#3fb27f', '#e18525', '#bf0c2c', '#722ed1', '#faad14'];
const roomCardIcons = [
  'lucide:door-open',
  'lucide:laptop-minimal',
  'lucide:presentation',
  'lucide:users-round',
  'lucide:graduation-cap',
  'lucide:headphones',
];

// 热门开放研修室
const projectItems = ref<WorkbenchProjectItem[]>([]);

async function loadHotRooms() {
  try {
    const res = await getRoomsApi({ page: 1, pageSize: 6 });
    const records = res.records || [];
    projectItems.value = records.map((room: RoomItem, index: number) => ({
      color: roomCardColors[index % roomCardColors.length]!,
      content: `${room.location}，容纳 ${room.capacity} 人。${room.description || '标准研讨室配置。'}`,
      date: room.status === 'ENABLED' ? '今日可约' : '维护中',
      group: room.categoryName || '研讨室',
      icon: roomCardIcons[index % roomCardIcons.length]!,
      title: room.name,
      url: '/room/browse',
    }));
  } catch (error) {
    console.error('加载热门研修室失败', error);
  }
}

const isAdmin = computed(() => {
  const role = (userStore.userInfo as { role?: string } | null)?.role;
  const roles = [
    ...(userStore.userRoles || []),
    ...(userStore.userInfo?.roles || []),
    ...(role ? [role] : []),
  ];
  return roles.some((r) => ['ADMIN', 'SUPER'].includes(String(r).toUpperCase()));
});

// 快捷功能导航（管理入口仅对管理员展示）
const quickNavItems = computed<WorkbenchQuickNavItem[]>(() => {
  const items: WorkbenchQuickNavItem[] = [
    {
      color: '#006be6',
      icon: 'lucide:door-open',
      title: '研修空间',
      url: '/room/browse',
    },
    {
      color: '#3fb27f',
      icon: 'lucide:calendar-clock',
      title: '候补预约记录',
      url: '/reservation/list',
    },
    {
      color: '#e18525',
      icon: 'lucide:list-ordered',
      title: '候补队列',
      url: '/reservation/waitlist',
    },
    {
      color: '#722ed1',
      icon: 'lucide:bell',
      title: '消息通知',
      url: '/notifications/index',
    },
    {
      color: '#13c2c2',
      icon: 'lucide:user',
      title: '个人中心',
      url: '/profile',
    },
  ];
  if (isAdmin.value) {
    items.splice(
      3,
      0,
      {
        color: '#13c2c2',
        icon: 'lucide:clipboard-check',
        title: '预约管理',
        url: '/admin/reservation',
      },
      {
        color: '#faad14',
        icon: 'lucide:building-2',
        title: '研修室管理',
        url: '/admin/room',
      },
    );
  }
  return items;
});

function navTo(nav: { url?: string; title: string }) {
  if (!nav.url) return;
  if (nav.url.startsWith('http')) {
    openWindow(nav.url);
    return;
  }
  if (nav.url.startsWith('/')) {
    router.push(nav.url).catch((error) => {
      console.error('Navigation failed:', error);
    });
  }
}

onMounted(() => {
  loadUpcomingReservation();
  loadHotRooms();
});
</script>

<template>
  <div class="p-5">
    <!-- 顶部欢迎信息 -->
    <div class="mb-6 flex items-center space-x-4 rounded-xl border border-border bg-card p-5 shadow-sm">
      <img
        :src="userStore.userInfo?.avatar || preferences.app.defaultAvatar"
        alt="avatar"
        class="size-14 rounded-full object-cover"
      />
      <div>
        <div class="text-lg font-semibold text-foreground">
          早安，{{ userStore.userInfo?.realName || '同学' }}！欢迎使用研修室预约平台。
        </div>
        <div class="mt-1 text-sm text-muted-foreground">
          今日全校研修室正常开放，请提前 15 分钟到场完成扫码或人工签到。
        </div>
      </div>
    </div>

    <!-- 当前 / 临近预约卡片 -->
    <Card
      :bordered="false"
      class="mb-7 rounded-xl border border-border bg-card shadow-sm"
      title="当前 / 临近预约"
    >
      <template #extra>
        <Button type="link" size="small" @click="router.push('/reservation/list')">
          查看全部预约 >
        </Button>
      </template>

      <Spin :spinning="loading">
        <div
          v-if="upcomingReservation"
          class="flex flex-col gap-4 py-1 md:flex-row md:items-center md:justify-between"
        >
          <div class="flex items-start gap-4">
            <div
              class="flex size-12 shrink-0 items-center justify-center rounded-xl bg-primary/10 text-primary"
            >
              <span class="text-xl font-bold">研</span>
            </div>
            <div>
              <div class="flex items-center gap-2">
                <span class="text-base font-semibold text-foreground">
                  {{ upcomingReservation.resourceName }}
                </span>
                <Tag :color="statusMap[upcomingReservation.status]?.color || 'default'">
                  {{ statusMap[upcomingReservation.status]?.text || upcomingReservation.status }}
                </Tag>
                <Tag v-if="upcomingReservation.checkedInAt" color="green">已现场签到</Tag>
                <Tag v-else color="orange">待签到</Tag>
              </div>
              <div class="mt-1.5 flex flex-wrap items-center gap-x-5 gap-y-1 text-xs text-muted-foreground">
                <span>预约日期：{{ upcomingReservation.slotDate }}</span>
                <span>
                  时段：{{ upcomingReservation.startTime.slice(0, 5) }} -
                  {{ upcomingReservation.endTime.slice(0, 5) }}
                </span>
                <span v-if="upcomingReservation.remark">
                  研讨说明：{{ upcomingReservation.remark }}
                </span>
              </div>
            </div>
          </div>

          <Space class="shrink-0">
            <Tooltip
              v-if="!upcomingReservation.checkedInAt"
              :title="
                upcomingReservation.canCheckIn
                  ? ''
                  : upcomingReservation.checkinDeadline
                    ? `仅可在签到时间窗内打卡（截止：${upcomingReservation.checkinDeadline.replace('T', ' ').slice(0, 16)}）`
                    : '当前不在可签到时间范围内'
              "
            >
              <span class="inline-block">
                <Button
                  type="primary"
                  :disabled="!upcomingReservation.canCheckIn"
                  @click="handleCheckIn(upcomingReservation.reservationId)"
                >
                  现场签到打卡
                </Button>
              </span>
            </Tooltip>
            <Button @click="handleOpenDetail(upcomingReservation)">
              查看详情
            </Button>
          </Space>
        </div>

        <Empty
          v-else
          description="暂无进行中或临近的预约，随时可前往预约心仪研修室。"
          class="py-4"
        >
          <Button type="primary" @click="router.push('/room/browse')">
            立即预约研修室
          </Button>
        </Empty>
      </Spin>
    </Card>

    <!-- 快捷导航 + 热门研修室 两栏布局（与上方当前预约卡片保持充足距离，同时两栏底部水平对齐） -->
    <div class="mt-4 flex flex-col gap-6 lg:flex-row items-stretch">
      <!-- 左：热门研修室 -->
      <div class="w-full lg:w-3/5 flex flex-col">
        <WorkbenchProject
          :items="projectItems"
          title="热门研修室空间"
          class="h-full flex flex-1 flex-col"
          @click="navTo"
        />
      </div>

      <!-- 右：快捷业务导航 -->
      <div class="w-full lg:w-2/5 flex flex-col">
        <WorkbenchQuickNav
          :items="quickNavItems"
          title="快捷业务导航"
          class="h-full flex flex-1 flex-col"
          @click="navTo"
        />
      </div>
    </div>

    <!-- 详情抽屉 (Drawer + Card) -->
    <Drawer
      v-model:open="detailDrawerVisible"
      title="预约详情信息"
      :width="540"
      :destroy-on-close="true"
    >
      <div v-if="currentDetail" class="space-y-4">
        <Card :bordered="false" class="rounded-xl border border-border bg-card shadow-none">
          <Descriptions :column="1" size="small" bordered>
            <DescriptionsItem label="预约编号">{{ currentDetail.reservationId }}</DescriptionsItem>
            <DescriptionsItem label="借用研修室">{{ currentDetail.resourceName }}</DescriptionsItem>
            <DescriptionsItem label="预约日期">{{ currentDetail.slotDate }}</DescriptionsItem>
            <DescriptionsItem label="预约时段">
              {{ currentDetail.startTime.slice(0, 5) }} - {{ currentDetail.endTime.slice(0, 5) }}
            </DescriptionsItem>
            <DescriptionsItem label="当前状态">
              <Tag :color="statusMap[currentDetail.status]?.color || 'default'">
                {{ statusMap[currentDetail.status]?.text || currentDetail.status }}
              </Tag>
            </DescriptionsItem>
            <DescriptionsItem label="签到情况">
              <span v-if="currentDetail.checkedInAt" class="text-green-600 font-medium">
                已于 {{ currentDetail.checkedInAt.slice(11, 16) }} 签到
              </span>
              <span v-else-if="currentDetail.status === 'CONFIRMED'" class="text-orange-500 font-medium">
                尚未签到（请于时段开始前 15 分钟到场）
              </span>
              <span v-else class="text-muted-foreground">-</span>
            </DescriptionsItem>
            <DescriptionsItem
              v-if="currentDetail.status === 'CONFIRMED' && !currentDetail.checkedInAt && currentDetail.checkinDeadline"
              label="签到截止"
            >
              <span class="font-mono text-foreground">
                {{ currentDetail.checkinDeadline.replace('T', ' ').slice(0, 16) }}
              </span>
            </DescriptionsItem>
            <DescriptionsItem label="申请时间">{{ currentDetail.createdAt }}</DescriptionsItem>
            <DescriptionsItem label="研讨用途说明">{{ currentDetail.remark || '无' }}</DescriptionsItem>
          </Descriptions>
        </Card>
      </div>

      <template #footer>
        <div v-if="currentDetail && currentDetail.status === 'CONFIRMED'" class="flex justify-end gap-2">
          <Tooltip
            v-if="!currentDetail.checkedInAt"
            :title="
              currentDetail.canCheckIn
                ? ''
                : currentDetail.checkinDeadline
                  ? `仅可在签到时间窗内打卡（截止：${currentDetail.checkinDeadline.replace('T', ' ').slice(0, 16)}）`
                  : '当前不在可签到时间范围内'
            "
          >
            <span class="inline-block">
              <Button
                type="primary"
                :disabled="!currentDetail.canCheckIn"
                @click="handleCheckIn(currentDetail.reservationId)"
              >
                签到打卡
              </Button>
            </span>
          </Tooltip>
          <Popconfirm
            v-if="currentDetail.checkedInAt"
            title="确认提前结束并完成本次预约吗？完成后名额不再回补。"
            ok-text="确认完成"
            cancel-text="取消"
            @confirm="handleComplete(currentDetail.reservationId)"
          >
            <Button type="primary">完成预约</Button>
          </Popconfirm>
          <Popconfirm
            title="确认取消该预约吗？取消后时段名额将自动顺延给候补队列。"
            ok-text="确认取消"
            cancel-text="点错了"
            @confirm="handleCancel(currentDetail.reservationId)"
          >
            <Button danger>取消预约</Button>
          </Popconfirm>
        </div>
        <div v-else class="flex justify-end">
          <Button @click="detailDrawerVisible = false">关闭</Button>
        </div>
      </template>
    </Drawer>
  </div>
</template>
