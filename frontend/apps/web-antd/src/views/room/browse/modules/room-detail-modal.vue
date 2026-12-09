<script lang="ts" setup>
import type { RoomItem } from '#/api';

import { ref } from 'vue';

import { useVbenModal } from '@vben/common-ui';

import { Badge, Button, Descriptions, DescriptionsItem, Divider, Tag } from 'ant-design-vue';

const emit = defineEmits<{
  (e: 'book', room: RoomItem): void;
}>();

const room = ref<RoomItem | null>(null);

const [Modal, modalApi] = useVbenModal({
  title: '研修室详情',
  class: 'w-[600px]',
  showCancelButton: false,
  showConfirmButton: false,
  onOpenChange(isOpen) {
    if (isOpen) {
      room.value = modalApi.getData() as RoomItem;
    }
  },
});

function handleBook() {
  if (!room.value) return;
  emit('book', room.value);
  modalApi.close();
}
</script>

<template>
  <Modal>
    <div v-if="room" class="space-y-4 py-1">
      <!-- 状态与分类 -->
      <div class="flex items-center justify-between">
        <span class="text-lg font-semibold text-foreground">{{ room.name }}</span>
        <div class="flex items-center gap-2">
          <Tag color="blue">{{ room.categoryName || '研讨室' }}</Tag>
          <Badge
            :status="room.status === 'ENABLED' ? 'success' : 'default'"
            :text="room.status === 'ENABLED' ? '可借用' : '维护中'"
          />
        </div>
      </div>

      <!-- 基本信息 -->
      <Descriptions :column="2" size="small" bordered>
        <DescriptionsItem label="物理位置" :span="2">{{ room.location }}</DescriptionsItem>
        <DescriptionsItem label="容纳人数">{{ room.capacity }} 人</DescriptionsItem>
        <DescriptionsItem label="空间分类">{{ room.categoryName || '-' }}</DescriptionsItem>
        <DescriptionsItem label="借用状态">
          <Badge
            :status="room.status === 'ENABLED' ? 'success' : 'default'"
            :text="room.status === 'ENABLED' ? '正常开放' : '维护停用'"
          />
        </DescriptionsItem>
      </Descriptions>

      <!-- 设施描述 -->
      <div v-if="room.description" class="rounded-lg border border-border bg-muted/30 p-3">
        <div class="mb-1 text-xs font-medium text-foreground">设施配置</div>
        <div class="text-sm text-muted-foreground">{{ room.description }}</div>
      </div>

      <Divider class="my-2" />

      <!-- 操作按钮 -->
      <div class="flex justify-end">
        <Button
          type="primary"
          :disabled="room.status !== 'ENABLED'"
          @click="handleBook"
        >
          {{ room.status === 'ENABLED' ? '立即预约' : '暂停借用' }}
        </Button>
      </div>
    </div>
  </Modal>
</template>
