<script lang="ts" setup>
import type { RoomItem } from '#/api';

import { ref } from 'vue';

import { useVbenModal } from '@vben/common-ui';

import {
  Badge,
  Button,
  Descriptions,
  DescriptionsItem,
  Divider,
  message,
  Popconfirm,
  Space,
  Tag,
} from 'ant-design-vue';

import { deleteRoomApi, updateRoomStatusApi } from '#/api';

const emit = defineEmits<{
  (e: 'edit', room: RoomItem): void;
  (e: 'reload'): void;
}>();

const room = ref<RoomItem | null>(null);

const [Modal, modalApi] = useVbenModal({
  title: '研修室详情与操作',
  class: 'w-[600px]',
  showCancelButton: false,
  showConfirmButton: false,
  onOpenChange(isOpen) {
    if (isOpen) {
      room.value = modalApi.getData() as RoomItem;
    }
  },
});

function handleEdit() {
  if (!room.value) return;
  const current = room.value;
  modalApi.close();
  emit('edit', current);
}

async function handleToggleStatus() {
  if (!room.value) return;
  const newStatus = room.value.status === 'ENABLED' ? 'DISABLED' : 'ENABLED';
  try {
    await updateRoomStatusApi(room.value.resourceId, newStatus);
    message.success(newStatus === 'ENABLED' ? '已启用该研修室' : '已停用该研修室');
    room.value.status = newStatus;
    emit('reload');
  } catch (err: unknown) {
    message.error((err as Error)?.message || '操作失败');
  }
}

async function handleDelete() {
  if (!room.value) return;
  try {
    await deleteRoomApi(room.value.resourceId);
    message.success('研修室已删除');
    modalApi.close();
    emit('reload');
  } catch (err: unknown) {
    message.error((err as Error)?.message || '删除失败');
  }
}
</script>

<template>
  <Modal>
    <div v-if="room" class="py-1">
      <Descriptions :column="2" size="small" bordered>
        <DescriptionsItem label="研修室编号">{{ room.resourceId }}</DescriptionsItem>
        <DescriptionsItem label="空间名称">{{ room.name }}</DescriptionsItem>
        <DescriptionsItem label="空间分类">
          <Tag color="blue">{{ room.categoryName || '研讨室' }}</Tag>
        </DescriptionsItem>
        <DescriptionsItem label="容纳人数">{{ room.capacity }} 人</DescriptionsItem>
        <DescriptionsItem label="物理位置" :span="2">{{ room.location }}</DescriptionsItem>
        <DescriptionsItem label="借用状态">
          <Badge
            :status="room.status === 'ENABLED' ? 'success' : 'default'"
            :text="room.status === 'ENABLED' ? '正常启用' : '维护停用'"
          />
        </DescriptionsItem>
        <DescriptionsItem label="更新时间">{{ room.updatedAt || '-' }}</DescriptionsItem>
        <DescriptionsItem label="设施配置描述" :span="2">
          {{ room.description || '暂无详细描述' }}
        </DescriptionsItem>
      </Descriptions>

      <Divider class="my-3" />

      <div class="flex justify-end">
        <Space>
          <Button size="small" type="primary" @click="handleEdit">
            编辑空间
          </Button>
          <Button
            size="small"
            :danger="room.status === 'ENABLED'"
            @click="handleToggleStatus"
          >
            {{ room.status === 'ENABLED' ? '停用空间' : '启用空间' }}
          </Button>
          <Popconfirm
            title="确定要删除此研修室吗？此操作不可逆。"
            ok-text="确认删除"
            cancel-text="取消"
            @confirm="handleDelete"
          >
            <Button size="small" danger type="dashed">
              删除空间
            </Button>
          </Popconfirm>
        </Space>
      </div>
    </div>
  </Modal>
</template>
