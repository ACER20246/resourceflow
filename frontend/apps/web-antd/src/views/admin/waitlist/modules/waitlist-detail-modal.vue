<script lang="ts" setup>
import type { WaitlistItem } from '#/api';

import { ref } from 'vue';

import { useVbenModal } from '@vben/common-ui';

import {
  Button,
  Descriptions,
  DescriptionsItem,
  Divider,
  message,
  Popconfirm,
  Tag,
} from 'ant-design-vue';

import { adminCancelWaitlistApi } from '#/api';

const emit = defineEmits<{
  (e: 'reload'): void;
}>();

const record = ref<WaitlistItem | null>(null);

const waitStatusMap: Record<string, { color: string; text: string }> = {
  CANCELLED: { color: 'default', text: '已取消' },
  EXPIRED: { color: 'error', text: '已失效' },
  PROMOTED: { color: 'success', text: '已递补' },
  WAITING: { color: 'processing', text: '候补中' },
};

const [Modal, modalApi] = useVbenModal({
  title: '候补详情与操作',
  class: 'w-[520px]',
  showCancelButton: false,
  showConfirmButton: false,
  onOpenChange(isOpen) {
    if (isOpen) {
      record.value = modalApi.getData() as WaitlistItem;
    }
  },
});

async function handleCancel() {
  if (!record.value) return;
  try {
    await adminCancelWaitlistApi(record.value.waitlistId);
    message.success('候补记录已取消');
    modalApi.close();
    emit('reload');
  } catch (err: unknown) {
    message.error((err as Error)?.message || '取消失败');
  }
}
</script>

<template>
  <Modal>
    <div v-if="record" class="py-1">
      <Descriptions :column="2" size="small" bordered>
        <DescriptionsItem label="候补编号">{{ record.waitlistId }}</DescriptionsItem>
        <DescriptionsItem label="研修室">{{ record.resourceName }}</DescriptionsItem>
        <DescriptionsItem label="候补日期">{{ record.slotDate }}</DescriptionsItem>
        <DescriptionsItem label="时段">
          {{ (record.startTime || '').slice(0, 5) }} - {{ (record.endTime || '').slice(0, 5) }}
        </DescriptionsItem>
        <DescriptionsItem label="当前顺位">第 {{ record.queueNo }} 位</DescriptionsItem>
        <DescriptionsItem label="候补状态">
          <Tag :color="waitStatusMap[record.status]?.color || 'default'">
            {{ waitStatusMap[record.status]?.text || record.status }}
          </Tag>
        </DescriptionsItem>
        <DescriptionsItem label="加入时间" :span="2">{{ record.createdAt }}</DescriptionsItem>
      </Descriptions>

      <Divider v-if="record.status === 'WAITING'" class="my-3" />

      <div v-if="record.status === 'WAITING'" class="flex justify-end">
        <Popconfirm
          title="确认强制取消该候补排队吗？"
          ok-text="确认取消"
          cancel-text="点错了"
          @confirm="handleCancel"
        >
          <Button size="small" danger>取消此候补</Button>
        </Popconfirm>
      </div>
    </div>
  </Modal>
</template>
