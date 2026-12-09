<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';

import {
  Button,
  Card,
  Divider,
  message,
  Radio,
  RadioGroup,
  Select,
  Space,
  Switch,
  TabPane,
  Tabs,
} from 'ant-design-vue';

const activeTab = ref('notification');
const saving = ref(false);

const SETTINGS_STORAGE_KEY = 'STUDY_ROOM_SYSTEM_SETTINGS';

const defaultSettings = {
  // 通知设置
  notifyEmailBookingSuccess: true,
  notifySmsCheckinReminder: true,
  notifyWaitlistPromoted: true,
  notifyRoomMaintenance: true,
  notifyMissedCheckinWarning: true,

  // 预约偏好
  defaultBookingDuration: '1.5',
  preferredCapacity: 'small',
  autoWaitlistWhenFull: true,
  autoEquipmentProjection: true,
  addToCalendar: false,

  // 界面设置
  defaultPageSize: '10',
  compactTable: true,
  roomViewMode: 'grid',
  sidebarCollapsed: false,
};

const settings = reactive({ ...defaultSettings });

function loadSettings() {
  try {
    const raw = localStorage.getItem(SETTINGS_STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      Object.assign(settings, parsed);
    }
  } catch (error) {
    console.error('加载系统设置失败', error);
  }
}

function handleSave() {
  saving.value = true;
  try {
    localStorage.setItem(SETTINGS_STORAGE_KEY, JSON.stringify(settings));
    setTimeout(() => {
      saving.value = false;
      message.success('系统设置已成功保存并持久化生效！');
    }, 300);
  } catch (err: unknown) {
    saving.value = false;
    message.error((err as Error)?.message || '保存设置失败');
  }
}

function handleResetDefaults() {
  Object.assign(settings, defaultSettings);
  localStorage.setItem(SETTINGS_STORAGE_KEY, JSON.stringify(settings));
  message.info('已恢复为平台默认配置');
}

onMounted(() => {
  loadSettings();
});
</script>

<template>
  <Page
    title="设置"
    description="配置您的研修室预约平台使用偏好，包括消息通知渠道、常用预约参数及界面显示模式。"
  >
    <Card :bordered="false" class="rounded-xl border border-border bg-card">
      <Tabs v-model:activeKey="activeTab">
        <!-- 1. 通知设置 -->
        <TabPane key="notification" tab="通知提醒设置">
          <div class="w-full divide-y divide-border rounded-lg border border-border">
            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">预约结果邮件通知</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  当您的研修室预约成功或取消时，系统将发送电子确认单至您的校园邮箱。
                </div>
              </div>
              <Switch v-model:checked="settings.notifyEmailBookingSuccess" class="shrink-0" />
            </div>

            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">时段开始前 15 分钟签到提醒</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  在借用开始前通过短信推送签到提醒，避免超时未打卡导致名额自动释放。
                </div>
              </div>
              <Switch v-model:checked="settings.notifySmsCheckinReminder" class="shrink-0" />
            </div>

            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">候补顺位递补提醒</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  当您候补的时段原预约人取消时，系统按顺位自动递补成功后立即推送通知。
                </div>
              </div>
              <Switch v-model:checked="settings.notifyWaitlistPromoted" class="shrink-0" />
            </div>

            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">研修室临时停用与维护公告</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  当您已预约的空间因设备检修或全校活动临时停用时，及时接收调配建议。
                </div>
              </div>
              <Switch v-model:checked="settings.notifyRoomMaintenance" class="shrink-0" />
            </div>

            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">超时违约预警</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  预约生效后未到场打卡产生爽约记录前 5 分钟发出紧急预警。
                </div>
              </div>
              <Switch v-model:checked="settings.notifyMissedCheckinWarning" class="shrink-0" />
            </div>
          </div>
        </TabPane>

        <!-- 2. 预约偏好设置 -->
        <TabPane key="preference" tab="预约偏好设置">
          <div class="w-full divide-y divide-border rounded-lg border border-border">
            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">常用默认预约时长</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  发起新预约时默认选中的单次借用时长规格。
                </div>
              </div>
              <Select
                v-model:value="settings.defaultBookingDuration"
                class="w-[240px] shrink-0"
                :options="[
                  { label: '标准研讨 (1.5 小时)', value: '1.5' },
                  { label: '中型交流 (2.0 小时)', value: '2' },
                  { label: '深度答辩/沙龙 (3.0 小时)', value: '3' },
                ]"
              />
            </div>

            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">常用研讨空间规模</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  快速推荐与您团队人数最匹配的研修室类型。
                </div>
              </div>
              <Select
                v-model:value="settings.preferredCapacity"
                class="w-[240px] shrink-0"
                :options="[
                  { label: '小型讨论间 (1 - 6人)', value: 'small' },
                  { label: '中型会议厅 (7 - 12人)', value: 'medium' },
                  { label: '大型学术厅 (13人以上)', value: 'large' },
                ]"
              />
            </div>

            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">满额时默认直接进入候补队列</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  选择已满时段时无需二次确认，直接按系统顺位排队。
                </div>
              </div>
              <Switch v-model:checked="settings.autoWaitlistWhenFull" class="shrink-0" />
            </div>

            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">默认勾选投屏与白板设备</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  创建预约时自动将高清无线投屏和磁吸白板作为标配需求登记。
                </div>
              </div>
              <Switch v-model:checked="settings.autoEquipmentProjection" class="shrink-0" />
            </div>

            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">预约成功后自动生成日历事件 (.ics)</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  方便一键导入 Apple 日历、Google Calendar 或 Outlook。
                </div>
              </div>
              <Switch v-model:checked="settings.addToCalendar" class="shrink-0" />
            </div>
          </div>
        </TabPane>

        <!-- 3. 界面外观设置 -->
        <TabPane key="ui" tab="界面设置">
          <div class="w-full divide-y divide-border rounded-lg border border-border">
            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">数据列表每页默认条数</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  控制预约记录、候补队列等数据表格的默认分页大小。
                </div>
              </div>
              <Select
                v-model:value="settings.defaultPageSize"
                class="w-[200px] shrink-0"
                :options="[
                  { label: '每页 8 条', value: '8' },
                  { label: '每页 10 条 (推荐)', value: '10' },
                  { label: '每页 20 条', value: '20' },
                  { label: '每页 50 条', value: '50' },
                ]"
              />
            </div>

            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">研修空间大厅默认视图</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  进入研修室预约大厅时默认展示的布局方式。
                </div>
              </div>
              <RadioGroup v-model:value="settings.roomViewMode" class="shrink-0">
                <Radio value="grid">卡片网格视图</Radio>
                <Radio value="table">紧凑表格视图</Radio>
              </RadioGroup>
            </div>

            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">开启紧凑表格模式</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  缩小表格单元格上下内边距，提升单屏信息展示密度。
                </div>
              </div>
              <Switch v-model:checked="settings.compactTable" class="shrink-0" />
            </div>

            <div class="flex items-center justify-between gap-6 px-5 py-4">
              <div class="min-w-0 flex-1">
                <div class="text-sm font-medium text-foreground">默认折叠侧边栏导航</div>
                <div class="mt-1 text-xs text-muted-foreground">
                  进入系统时默认将侧边栏收起为紧凑图标导航栏。
                </div>
              </div>
              <Switch v-model:checked="settings.sidebarCollapsed" class="shrink-0" />
            </div>
          </div>
        </TabPane>
      </Tabs>

      <Divider class="my-3" />

      <!-- 底部保存操作 -->
      <div class="flex items-center justify-between pt-2">
        <Button @click="handleResetDefaults">恢复默认设置</Button>
        <Space>
          <Button type="primary" :loading="saving" @click="handleSave">
            保存全部设置
          </Button>
        </Space>
      </div>
    </Card>
  </Page>
</template>
