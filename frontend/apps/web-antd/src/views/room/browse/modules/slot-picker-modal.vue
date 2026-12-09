<script lang="ts" setup>
import type { ResourceSlot, RoomItem } from '#/api';

import { computed, ref } from 'vue';

import { useVbenModal } from '@vben/common-ui';

import {
  Badge,
  Button,
  Col,
  DatePicker,
  Empty,
  Input,
  message,
  Row,
  Space,
  Spin,
  Tag,
} from 'ant-design-vue';
import dayjs from 'dayjs';

import {
  createReservationApi,
  createWaitlistApi,
  getRoomSlotsApi,
} from '#/api';

const emit = defineEmits<{
  (e: 'success'): void;
}>();

export interface SlotModalData {
  room: RoomItem;
}

const currentRoom = ref<RoomItem | null>(null);
const selectedDate = ref(dayjs().format('YYYY-MM-DD'));
const loading = ref(false);
const submitting = ref(false);
const slots = ref<ResourceSlot[]>([]);
const selectedSlotId = ref<number | null>(null);
const remark = ref('');
// 同一次提交意图固定使用一个幂等号；网络超时后手动重试也不能生成新号。
const pendingRequestId = ref('');

const selectedSlot = computed(() =>
  slots.value.find((s) => s.slotId === selectedSlotId.value),
);

async function loadSlots() {
  if (!currentRoom.value) return;
  loading.value = true;
  selectedSlotId.value = null;
  pendingRequestId.value = '';
  try {
    const res = await getRoomSlotsApi(
      currentRoom.value.resourceId,
      selectedDate.value,
    );
    slots.value = res.slots || [];
  } catch (error) {
    message.error('加载时间段失败');
  } finally {
    loading.value = false;
  }
}

function handleDateChange(_: any, dateString: string | string[]) {
  if (typeof dateString === 'string' && dateString) {
    selectedDate.value = dateString;
    loadSlots();
  }
}

function selectSlot(slot: ResourceSlot) {
  if (slot.status === 'EXPIRED' || slot.status === 'DISABLED') {
    return;
  }
  if (selectedSlotId.value !== slot.slotId) {
    pendingRequestId.value = '';
  }
  selectedSlotId.value = slot.slotId;
}

const [Modal, modalApi] = useVbenModal({
  title: '预约研修室 / 选择时段',
  class: 'w-[680px]',
  showCancelButton: false,
  showConfirmButton: false,
  onOpenChange(isOpen) {
    if (isOpen) {
      const data = modalApi.getData() as SlotModalData | undefined;
      if (data?.room) {
        currentRoom.value = data.room;
        selectedDate.value = dayjs().format('YYYY-MM-DD');
        remark.value = '';
        selectedSlotId.value = null;
        loadSlots();
      }
    }
  },
});

async function handleSubmitBooking() {
  if (!currentRoom.value || !selectedSlotId.value) {
    message.warning('请选择需要预约的时间段');
    return;
  }

  const slot = selectedSlot.value;
  if (!slot) return;

  submitting.value = true;
  if (!pendingRequestId.value) {
    pendingRequestId.value = `req-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
  }
  const requestId = pendingRequestId.value;

  try {
    if (slot.status === 'AVAILABLE') {
      // 正常提交预约
      await createReservationApi({
        requestId,
        resourceId: currentRoom.value.resourceId,
        slotId: slot.slotId,
        remark: remark.value.trim() || undefined,
      });

      message.success('预约成功！请在开始前准时到场签到。');
      modalApi.close();
      emit('success');
    } else if (slot.status === 'FULL') {
      // 加入候补
      const res = await createWaitlistApi({
        requestId,
        slotId: slot.slotId,
      });
      message.success(`已成功加入候补队列，当前排在第 ${res.queueNo} 位！`);
      modalApi.close();
      emit('success');
    }
  } catch (err: any) {
    message.error(err?.message || '操作失败，请稍后重试');
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <Modal>
    <div v-if="currentRoom" class="space-y-4 py-1">
      <!-- 房间基本信息卡片 -->
      <div class="rounded-lg border border-border bg-card p-3">
        <div class="flex items-center justify-between">
          <div class="text-base font-semibold text-foreground">
            {{ currentRoom.name }}
          </div>
          <Tag color="blue">{{ currentRoom.categoryName || '研讨室' }}</Tag>
        </div>
        <div class="mt-2 text-xs text-muted-foreground">
          <span>位置：{{ currentRoom.location }}</span>
          <span class="mx-2">|</span>
          <span>容纳：{{ currentRoom.capacity }} 人</span>
        </div>
      </div>

      <!-- 日期选择与说明 -->
      <div class="flex items-center justify-between">
        <Space align="center">
          <span class="text-sm font-medium text-foreground">选择预约日期：</span>
          <DatePicker
            :value="dayjs(selectedDate)"
            :allow-clear="false"
            format="YYYY-MM-DD"
            @change="handleDateChange"
          />
        </Space>
        <Space size="middle" class="text-xs text-muted-foreground">
          <Badge status="success" text="可预约" />
          <Badge status="warning" text="已满(可候补)" />
          <Badge status="default" text="不可约" />
        </Space>
      </div>

      <!-- 时间段栅格展示 -->
      <Spin :spinning="loading">
        <div v-if="slots.length > 0" class="mt-2">
          <Row :gutter="[12, 12]">
            <Col v-for="item in slots" :key="item.slotId" :span="12">
              <div
                class="relative cursor-pointer rounded-lg border p-3 transition-all"
                :class="[
                  selectedSlotId === item.slotId
                    ? 'border-primary bg-primary/10 ring-2 ring-primary/20'
                    : 'border-border hover:border-primary/50 bg-card',
                  item.status === 'EXPIRED' || item.status === 'DISABLED'
                    ? 'cursor-not-allowed opacity-50 bg-muted/20'
                    : '',
                ]"
                @click="selectSlot(item)"
              >
                <div class="flex items-center justify-between">
                  <span class="font-mono text-sm font-medium text-foreground">
                    {{ item.startTime.slice(0, 5) }} - {{ item.endTime.slice(0, 5) }}
                  </span>
                  <Tag
                    :color="
                      item.status === 'AVAILABLE'
                        ? 'success'
                        : item.status === 'FULL'
                          ? 'warning'
                          : 'default'
                    "
                  >
                    {{
                      item.status === 'AVAILABLE'
                        ? '空闲'
                        : item.status === 'FULL'
                          ? '已约满'
                          : '不可约'
                    }}
                  </Tag>
                </div>
                <div class="mt-1 text-xs text-muted-foreground">
                  <span v-if="item.status === 'AVAILABLE'">名额：1 组 / 可直接预约</span>
                  <span v-else-if="item.status === 'FULL'">已有活跃预约，可加入候补</span>
                  <span v-else>时段已结束或已停用</span>
                </div>
              </div>
            </Col>
          </Row>
        </div>
        <Empty v-else description="暂无可预约时段" class="my-6" />
      </Spin>

      <!-- 预约备注 -->
      <div v-if="selectedSlotId" class="mt-3">
        <div class="mb-1 text-xs font-medium text-foreground">
          {{ selectedSlot?.status === 'AVAILABLE' ? '预约说明/研讨主题（选填）：' : '候补备注（选填）：' }}
        </div>
        <Input.TextArea
          v-model:value="remark"
          :rows="2"
          placeholder="如：数字图像处理期末小组研讨"
          :maxlength="100"
          show-count
        />
      </div>

      <!-- 底部提交操作区 -->
      <div class="mt-4 flex items-center justify-end border-t border-border pt-3">
        <Space>
          <Button
            type="primary"
            :danger="selectedSlot?.status === 'FULL'"
            :loading="submitting"
            :disabled="!selectedSlotId"
            @click="handleSubmitBooking"
          >
            {{
              !selectedSlotId
                ? '请选择时段'
                : selectedSlot?.status === 'AVAILABLE'
                  ? '确认提交预约'
                  : '加入候补队列'
            }}
          </Button>
        </Space>
      </div>
    </div>
  </Modal>
</template>
