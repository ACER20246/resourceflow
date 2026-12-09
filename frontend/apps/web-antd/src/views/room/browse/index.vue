<script lang="ts" setup>
import type { CategoryItem, RoomItem, StatusEnum } from '#/api';

import { onMounted, reactive, ref } from 'vue';

import { Page, useVbenModal } from '@vben/common-ui';

import {
  Badge,
  Button,
  Card,
  Col,
  Empty,
  Input,
  Pagination,
  Row,
  Select,
  Space,
  Spin,
  Tag,
} from 'ant-design-vue';

import { getCategoriesApi, getRoomsApi } from '#/api';

import RoomDetailModal from './modules/room-detail-modal.vue';
import SlotPickerModal from './modules/slot-picker-modal.vue';

const loading = ref(false);
const categories = ref<CategoryItem[]>([]);
const rooms = ref<RoomItem[]>([]);
const total = ref(0);

const filters = reactive({
  name: '',
  categoryId: undefined as number | undefined,
  status: undefined as StatusEnum | undefined,
  page: 1,
  pageSize: 8,
});

const [RoomDetailModalComponent, roomDetailModalApi] = useVbenModal({
  connectedComponent: RoomDetailModal,
});

const [SlotPickerModalComponent, slotModalApi] = useVbenModal({
  connectedComponent: SlotPickerModal,
});

async function loadCategories() {
  try {
    categories.value = await getCategoriesApi();
  } catch (error) {
    console.error('加载空间分类失败', error);
  }
}

async function loadRooms() {
  loading.value = true;
  try {
    const res = await getRoomsApi({
      name: filters.name || undefined,
      categoryId: filters.categoryId,
      status: filters.status,
      page: filters.page,
      pageSize: filters.pageSize,
    });

    const list = res.records || [];

    rooms.value = list;
    total.value = res.total ?? list.length;
  } catch (error) {
    console.error('加载研修室列表失败', error);
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  filters.page = 1;
  loadRooms();
}

function handleReset() {
  filters.name = '';
  filters.categoryId = undefined;
  filters.status = undefined;
  filters.page = 1;
  loadRooms();
}

function handlePageChange(page: number, pageSize: number) {
  filters.page = page;
  filters.pageSize = pageSize;
  loadRooms();
}

function handleCardClick(room: RoomItem) {
  roomDetailModalApi.setData(room);
  roomDetailModalApi.open();
}

function handleOpenBooking(room: RoomItem) {
  slotModalApi.setData({ room });
  slotModalApi.open();
}

onMounted(() => {
  loadCategories();
  loadRooms();
});
</script>

<template>
  <Page
    title="研修室预约大厅"
    description="支持按分类、位置、状态在线检索研修室，快速查看时段并提交预约或排队候补。"
  >
    <!-- 筛选工具卡片（全站统一单行分散布局，搜索/重置按钮同行显示，与下方列表保持充足留白间距） -->
    <Card :bordered="false" class="mb-7 rounded-xl border border-border shadow-sm">
      <div class="flex items-center gap-4 w-full">
        <Input
          v-model:value="filters.name"
          placeholder="搜索空间名称 / 位置"
          class="flex-1 min-w-[180px]"
          allow-clear
          @press-enter="handleSearch"
        />
        <Select
          v-model:value="filters.categoryId"
          placeholder="全部空间分类"
          class="w-[180px] shrink-0"
          allow-clear
          :options="
            categories.map((c) => ({
              label: c.name,
              value: c.categoryId,
            }))
          "
        />
        <Select
          v-model:value="filters.status"
          placeholder="全部研修室状态"
          class="w-[180px] shrink-0"
          allow-clear
          :options="[
            { label: '可借用', value: 'ENABLED' },
            { label: '维护中', value: 'DISABLED' },
          ]"
        />
        <Space align="center" class="shrink-0">
          <Button type="primary" @click="handleSearch">查询</Button>
          <Button @click="handleReset">重置</Button>
        </Space>
      </div>
    </Card>

    <!-- 研修室网格列表（外层增加间距容器，确保与上方筛选卡片保持清晰舒适的距离） -->
    <div class="mt-3">
      <Spin :spinning="loading">
        <div v-if="rooms.length > 0">
          <Row :gutter="[16, 16]">
          <Col
            v-for="room in rooms"
            :key="room.resourceId"
            :xs="24"
            :sm="12"
            :md="8"
            :lg="6"
          >
            <Card
              hoverable
              :bordered="false"
              class="flex h-full cursor-pointer flex-col justify-between rounded-xl border border-border transition-all"
              @click="handleCardClick(room)"
            >
              <div>
                <!-- 头部状态与名称 -->
                <div class="flex items-start justify-between">
                  <div class="text-base font-semibold text-foreground">
                    {{ room.name }}
                  </div>
                  <Tag :color="room.status === 'ENABLED' ? 'blue' : 'default'">
                    {{ room.categoryName || '研讨室' }}
                  </Tag>
                </div>

                <!-- 位置与容量 -->
                <div class="mt-2 space-y-1 text-xs text-muted-foreground">
                  <div class="flex items-center">
                    <span class="font-medium text-foreground/80">地点：</span>
                    <span class="truncate">{{ room.location }}</span>
                  </div>
                  <div class="flex items-center">
                    <span class="font-medium text-foreground/80">容纳：</span>
                    <span>{{ room.capacity }} 人</span>
                  </div>
                </div>

                <!-- 房间描述/设备 -->
                <div class="mt-3 line-clamp-2 min-h-[38px] text-xs text-muted-foreground">
                  {{ room.description || '标准配置无尘白板、投影显示设备与电源。' }}
                </div>
              </div>

              <!-- 底部操作与状态 -->
              <div class="mt-4 flex items-center justify-between border-t border-border pt-3">
                <Badge
                  :status="room.status === 'ENABLED' ? 'success' : 'default'"
                  :text="room.status === 'ENABLED' ? '可借用' : '维护中'"
                />
                <Button
                  type="primary"
                  size="small"
                  :disabled="room.status !== 'ENABLED'"
                  @click.stop="handleOpenBooking(room)"
                >
                  {{ room.status === 'ENABLED' ? '预约 / 选时段' : '暂停借用' }}
                </Button>
              </div>
            </Card>
          </Col>
        </Row>

        <!-- 分页 -->
        <div class="mt-6 flex justify-end">
          <Pagination
            :current="filters.page"
            :page-size="filters.pageSize"
            :total="total"
            show-size-changer
            :page-size-options="['8', '16', '24']"
            @change="handlePageChange"
          />
        </div>
      </div>
      <Empty v-else description="暂无符合条件的研修室" class="my-12" />
    </Spin>
    </div>

    <!-- 研修室详情弹窗 -->
    <RoomDetailModalComponent @book="handleOpenBooking" />

    <!-- 时段选择与预约弹窗 -->
    <SlotPickerModalComponent @success="loadRooms" />
  </Page>
</template>
