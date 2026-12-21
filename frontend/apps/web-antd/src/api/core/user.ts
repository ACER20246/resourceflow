import { requestClient } from '#/api/request';

/**
 * 对应后端 UserVO
 */
export interface UserInfo {
  userId: number;
  studentNumber: null | string;
  username: string;
  phone: null | string;
  email: null | string;
  role: string;
  status: string;
  realName?: string;
  roles?: string[];
  avatar?: string;
  createdAt?: string;
  updatedAt?: string;
}

/**
 * 获取当前登录用户信息（对应后端 GET /api/users/me）
 */
export async function getUserInfoApi() {
  return requestClient.get<UserInfo>('/users/me');
}

export interface UpdateUserInfoParams {
  email?: string;
  phone?: string;
}

/** 修改当前登录用户资料，用户身份由后端认证上下文获取。 */
export async function updateUserInfoApi(data: UpdateUserInfoParams) {
  return requestClient.request<boolean>('/users/me', { data, method: 'PATCH' });
}

/** 注销当前登录用户账号（逻辑停用并使旧令牌失效）。 */
export async function deleteCurrentUserApi() {
  return requestClient.delete<boolean>('/users/me');
}
