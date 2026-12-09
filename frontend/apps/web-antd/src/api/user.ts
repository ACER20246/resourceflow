import type { PageResult, StatusEnum } from './common';

import { requestClient } from '#/api/request';

export interface UserItem {
  userId: number;
  username: string;
  realName?: string;
  studentNumber: null | string;
  phone?: null | string;
  role?: string;
  roles?: string[];
  status: StatusEnum;
  email: null | string;
  createdAt: string;
  updatedAt?: string;
}

export interface UserQuery {
  username?: string;
  studentNumber?: string;
  status?: StatusEnum;
  page?: number;
  pageSize?: number;
}

/**
 * 管理员：获取用户列表
 */
export async function getAdminUsersApi(
  params?: UserQuery,
): Promise<PageResult<UserItem>> {
  return requestClient.get<PageResult<UserItem>>('/admin/users', {
    params,
  });
}

/**
 * 管理员：修改用户角色
 */
export async function updateAdminUserRolesApi(
  userId: number,
  role: string | string[],
): Promise<boolean> {
  return requestClient.request<boolean>(`/admin/users/${userId}/role`, {
    method: 'PATCH',
    params: { role },
  });
}

/**
 * 管理员：修改用户状态
 */
export async function updateAdminUserStatusApi(
  userId: number,
  status: StatusEnum,
): Promise<boolean> {
  return requestClient.request<boolean>(`/admin/users/${userId}/status`, {
    method: 'PATCH',
    params: { status },
  });
}
