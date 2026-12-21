<script lang="ts" setup>
import type { ReservationItem } from '#/api';

import { ref } from 'vue';

import { useVbenModal } from '@vben/common-ui';

import { Descriptions, DescriptionsItem, Divider, message, Popconfirm, Space, Tag, Button } from 'ant-design-vue';

import {
  adminCancelReservationApi,
  adminCheckInApi,
  adminUpdateReservationStatusApi,
} from '#/api';

const emit = defineEmits<{
  (e: 'reload'): void;
}>();

const record = ref<ReservationItem | null>(null);

const statusMap: Record<string, { color: string; text: string }> = {
  CANCELLED: { color: 'default', text: '已取消' },
  COMPLETED: { color: 'success', text: '已完成' },
  CONFIRMED: { color: 'processing', text: '已预约' },
  EXPIRED: { color: 'error', text: '已失效' },
};

const [Modal, modalApi] = useVbenModal({
  title: '预约详情',
  class: 'w-[560px]',
  showCancelButton: false,
  showConfirmButton: false,
  onOpenChange(isOpen) {
    if (isOpen) {
      record.value = modalApi.getData() as ReservationItem;
    }
  },
});

async function handleCheckIn() {
  if (!record.value) return;
  try {
    await adminCheckInApi(record.value.reservationId);
    message.success('已完成人工代签到');
    modalApi.close();
    emit('reload');
  } catch {
    // 错误提示由全局响应拦截器统一处理
  }
}

async function handleComplete() {
  if (!record.value) return;
  try {
    await adminUpdateReservationStatusApi(record.value.reservationId, 'COMPLETED');
    message.success('已将该预约标记为已完成');
    modalApi.close();
    emit('reload');
  } catch {
    // 错误提示由全局响应拦截器统一处理
  }
}

async function handleCancel() {
  if (!record.value) return;
  try {
    await adminCancelReservationApi(record.value.reservationId);
    message.success('已强制取消该笔预约');
    modalApi.close();
    emit('reload');
  } catch {
    // 错误提示由全局响应拦截器统一处理
  }
}
</script>

<template>
  <Modal>
    <div v-if="record" class="py-1">
      <Descriptions :column="2" size="small" bordered>
        <DescriptionsItem label="预约ID">{{ record.reservationId }}</DescriptionsItem>
        <DescriptionsItem label="申请人">{{ record.username || '-' }}</DescriptionsItem>
        <DescriptionsItem label="学号/工号">{{ record.studentNumber || '-' }}</DescriptionsItem>
        <DescriptionsItem label="借用研修室">{{ record.resourceName }}</DescriptionsItem>
        <DescriptionsItem label="预约日期">{{ record.slotDate }}</DescriptionsItem>
        <DescriptionsItem label="预约时段">
          {{ record.startTime.slice(0, 5) }} - {{ record.endTime.slice(0, 5) }}
        </DescriptionsItem>
        <DescriptionsItem label="预约状态">
          <Tag :color="statusMap[record.status]?.color || 'default'">
            {{ statusMap[record.status]?.text || record.status }}
          </Tag>
        </DescriptionsItem>
        <DescriptionsItem label="申请时间">{{ record.createdAt }}</DescriptionsItem>
        <DescriptionsItem label="备注说明" :span="2">{{ record.remark || '-' }}</DescriptionsItem>
      </Descriptions>

      <Divider v-if="record.status === 'CONFIRMED'" class="my-3" />

      <div v-if="record.status === 'CONFIRMED'" class="flex justify-end">
        <Space>
          <Popconfirm
            title="确认为该同学办理现场人工代签到吗？"
            ok-text="确认签到"
            cancel-text="取消"
            @confirm="handleCheckIn"
          >
            <Button size="small" type="primary">代签到</Button>
          </Popconfirm>
          <Popconfirm
            title="确定将该预约状态流转为已完成吗？完成后名额不再回补。"
            ok-text="标记完成"
            cancel-text="取消"
            @confirm="handleComplete"
          >
            <Button size="small">标记完成</Button>
          </Popconfirm>
          <Popconfirm
            title="确定强制取消该预约并立即释放名额给候补队列吗？"
            ok-text="强制释放"
            cancel-text="点错了"
            @confirm="handleCancel"
          >
            <Button size="small" danger>强制释放</Button>
          </Popconfirm>
        </Space>
      </div>
    </div>
  </Modal>
</template>
