<script lang="ts" setup>
import type { FormProps } from 'ant-design-vue';

import { computed, onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { preferences } from '@vben/preferences';
import { useUserStore } from '@vben/stores';

import {
  Avatar,
  Badge,
  Button,
  Card,
  Col,
  Descriptions,
  DescriptionsItem,
  Form,
  FormItem,
  Input,
  message,
  Modal,
  Row,
  Space,
  Tag,
} from 'ant-design-vue';

import { getUserInfoApi, updateUserInfoApi } from '#/api';

const userStore = useUserStore();
const editModalVisible = ref(false);
const editFormRef = ref();
const saving = ref(false);

// 计算当前角色
const roleLabels = computed(() => {
  const role = (userStore.userInfo as any)?.role;
  const roles = userStore.userRoles || userStore.userInfo?.roles || [];
  if (role === 'admin' || role === 'ADMIN' || roles.includes('admin') || roles.includes('ADMIN') || roles.includes('super')) {
    return '系统管理员';
  }
  return '普通用户';
});

const isCurrentAdmin = computed(() => {
  const role = (userStore.userInfo as any)?.role;
  const roles = userStore.userRoles || userStore.userInfo?.roles || [];
  return role === 'admin' || role === 'ADMIN' || roles.includes('admin') || roles.includes('ADMIN') || roles.includes('super');
});

// 资料模型（直接映射后端 UserVO）
const profileData = reactive({
  username: '',
  studentNumber: '',
  phone: '',
  email: '',
  status: 'ENABLED',
});

function syncDataFromStore() {
  const info = (userStore.userInfo as any) || {};
  profileData.username = info.username || '';
  profileData.studentNumber = info.studentNumber || '';
  profileData.phone = info.phone || '';
  profileData.email = info.email || '';
  profileData.status = info.status || 'ENABLED';
}

// 编辑中的临时表单数据
const editFormData = reactive({
  studentNumber: '',
  phone: '',
  email: '',
});

// 格式校验规则
const formRules: FormProps['rules'] = {
  studentNumber: [
    { required: true, message: '请输入学号或工号', trigger: 'blur' },
    {
      pattern: /^[a-zA-Z0-9]{6,16}$/,
      message: '学号/工号格式为 6-16 位字母或数字',
      trigger: 'blur',
    },
  ],
  phone: [
    { required: true, message: '请输入联系手机号', trigger: 'blur' },
    {
      pattern: /^1[3-9]\d{9}$/,
      message: '请输入合法的 11 位手机号码',
      trigger: 'blur',
    },
  ],
  email: [
    { required: true, message: '请输入电子邮箱', trigger: 'blur' },
    {
      type: 'email',
      message: '请输入合法的邮箱格式（如 student@edu.cn）',
      trigger: 'blur',
    },
  ],
};

function handleOpenEdit() {
  editFormData.studentNumber = profileData.studentNumber;
  editFormData.phone = profileData.phone;
  editFormData.email = profileData.email;
  editModalVisible.value = true;
}

async function handleSaveEdit() {
  try {
    await editFormRef.value.validate();
  } catch {
    message.warning('请修正表单中填写的格式错误！');
    return;
  }

  saving.value = true;
  try {
    await updateUserInfoApi({ ...editFormData });
    profileData.studentNumber = editFormData.studentNumber;
    profileData.phone = editFormData.phone;
    profileData.email = editFormData.email;

    if (userStore.userInfo) {
      userStore.setUserInfo({
        ...userStore.userInfo,
        studentNumber: profileData.studentNumber,
        phone: profileData.phone,
        email: profileData.email,
      });
    }
    editModalVisible.value = false;
    message.success('个人信息修改成功！');
  } catch {
    // 请求错误由全局响应拦截器展示，本地状态和弹窗保持不变。
  } finally {
    saving.value = false;
  }
}

onMounted(async () => {
  // 1. 优先使用当前 store 已有的登录缓存快速呈现
  syncDataFromStore();

  // 2. 尝试从后端获取最新 UserVO 数据刷新视图
  try {
    const latestInfo = await getUserInfoApi();
    if (latestInfo) {
      userStore.setUserInfo({
        ...userStore.userInfo,
        ...latestInfo,
        userId: String(latestInfo.userId),
        avatar: latestInfo.avatar || userStore.userInfo?.avatar || preferences.app.defaultAvatar,
        realName: latestInfo.realName || latestInfo.username,
      });
      syncDataFromStore();
    }
  } catch (error) {
    console.warn('获取最新用户信息失败，使用当前登录缓存', error);
  }
});
</script>

<template>
  <Page
    title="个人中心"
    description="查看并维护您的个人基本信息及校园研修室借用认证资料。"
  >
    <!-- 使用 flex 与 items-stretch 保证左右两栏高度完全一致、底部自然齐平且向下充分延伸 -->
    <Row :gutter="16" class="flex flex-col md:flex-row items-stretch min-h-[560px]">
      <!-- 左侧个人卡片：纯净展示头像、姓名、学号与角色，向下延伸并与右侧底部水平对齐 -->
      <Col :xs="24" :md="8" class="flex flex-col mb-4 md:mb-0">
        <Card
          :bordered="false"
          class="flex flex-1 flex-col justify-center rounded-xl border border-border bg-card p-6 shadow-sm min-h-[560px]"
        >
          <!-- 头像与基本名称及角色 -->
          <div class="flex flex-col items-center justify-center py-10 text-center">
            <Avatar
              :size="108"
              :src="userStore.userInfo?.avatar || preferences.app.defaultAvatar"
              class="border-4 border-primary/20 shadow-lg"
            />
            <div class="mt-4 text-xl font-bold text-foreground">
              {{ profileData.username }}
            </div>
            <div class="mt-2 text-sm text-muted-foreground">
              学号 / 工号：{{ profileData.studentNumber }}
            </div>
            <div class="mt-4">
              <Tag :color="isCurrentAdmin ? 'blue' : 'green'" class="px-4 py-1 text-sm font-medium">
                {{ roleLabels }}
              </Tag>
            </div>
          </div>
        </Card>
      </Col>

      <!-- 右侧详细信息卡片：展示详细信息，底部放「修改」按钮，与左侧卡片底部保持水平对齐 -->
      <Col :xs="24" :md="16" class="flex flex-col">
        <Card
          :bordered="false"
          :body-style="{
            flex: 1,
            display: 'flex',
            flexDirection: 'column',
            justifyContent: 'space-between',
          }"
          class="flex flex-1 flex-col rounded-xl border border-border bg-card p-2 shadow-sm min-h-[560px]"
          title="个人详细信息"
        >
          <!-- 详细信息展示区域（垂直居中展示表格） -->
          <div class="flex flex-1 items-center justify-center py-4">
            <Descriptions :column="1" size="middle" bordered class="w-full">
              <DescriptionsItem label="登录用户名">
                <span class="font-mono font-medium text-foreground">{{ profileData.username }}</span>
              </DescriptionsItem>
              <DescriptionsItem label="学号 / 工号">
                <span class="font-mono text-foreground">{{ profileData.studentNumber }}</span>
              </DescriptionsItem>
              <DescriptionsItem label="角色权限">
                <Space>
                  <Tag :color="isCurrentAdmin ? 'blue' : 'default'">
                    {{ roleLabels }}
                  </Tag>
                  <span class="text-xs text-muted-foreground">
                    {{ isCurrentAdmin ? '具备研修室与调度运营管理权限' : '具备全校研修室自主预约与排队候补权限' }}
                  </span>
                </Space>
              </DescriptionsItem>
              <DescriptionsItem label="联系手机号">
                <span class="font-mono text-foreground">{{ profileData.phone }}</span>
              </DescriptionsItem>
              <DescriptionsItem label="电子邮箱">
                <span class="font-mono text-foreground">{{ profileData.email }}</span>
              </DescriptionsItem>
              <DescriptionsItem label="账号状态">
                <Badge status="success" text="正常启用 (可随时预约)" />
              </DescriptionsItem>
            </Descriptions>
          </div>

          <!-- 底部修改按钮 -->
          <div class="mt-auto flex items-center justify-end border-t border-border pt-4">
            <Button type="primary" size="middle" @click="handleOpenEdit">
              修改个人信息
            </Button>
          </div>
        </Card>
      </Col>
    </Row>

    <!-- 资料修改弹窗（含格式校验） -->
    <Modal
      v-model:open="editModalVisible"
      title="修改个人信息"
      :width="500"
      :confirm-loading="saving"
      ok-text="保存修改"
      cancel-text="取消"
      @ok="handleSaveEdit"
    >
      <Form
        ref="editFormRef"
        :model="editFormData"
        :rules="formRules"
        layout="vertical"
        class="pt-3"
      >
        <FormItem label="学号 / 工号" name="studentNumber">
          <Input v-model:value="editFormData.studentNumber" placeholder="请输入学号或工号" />
        </FormItem>

        <FormItem label="联系手机号" name="phone">
          <Input v-model:value="editFormData.phone" placeholder="用于接收签到提醒通知的11位手机号" />
        </FormItem>

        <FormItem label="电子邮箱" name="email">
          <Input v-model:value="editFormData.email" placeholder="用于接收预约结果凭证的邮箱" />
        </FormItem>
      </Form>
    </Modal>
  </Page>
</template>
