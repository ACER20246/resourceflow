import type { PageResult } from './common';

import { requestClient } from '#/api/request';

export type WaitlistStatus = 'CANCELLED' | 'EXPIRED' | 'PROMOTED' | 'WAITING';

export interface WaitlistItem {
  waitlistId: number;
  userId?: number;
  userName?: string;
  username?: string;
  studentNumber?: string;
  slotId: number;
  resourceId?: number;
  resourceName?: string;
  slotDate?: string;
  startTime?: string;
  endTime?: string;
  status: WaitlistStatus;
  queueNo: number;
  createdAt?: string;
  requestId: string;
  promotedAt?: string;
  cancelledAt?: string;
}

export interface CreateWaitlistParams {
  slotId: number;
  requestId: string;
}

export interface WaitlistQuery {
  status?: WaitlistStatus;
  startDate?: string;
  endDate?: string;
  resourceName?: string;
  studentNumber?: string;
  page?: number;
  pageSize?: number;
}

/**
 * 加入候补队列
 */
export async function createWaitlistApi(
  data: CreateWaitlistParams,
): Promise<{ queueNo: number; slotId: number; status: WaitlistStatus; waitlistId: number }> {
  return requestClient.post('/waitlists', data);
}

/**
 * 查询当前用户的候补记录
 */
export async function getMyWaitlistsApi(
  params?: WaitlistQuery,
): Promise<PageResult<WaitlistItem>> {
  return requestClient.get<PageResult<WaitlistItem>>('/waitlists/me', {
    params,
  });
}

/**
 * 取消候补记录
 */
export async function cancelWaitlistApi(
  waitlistId: number,
): Promise<null> {
  return requestClient.request<null>(`/waitlists/${waitlistId}/cancel`,{
    method: 'PATCH',
  });
}

/**
 * 管理员：查询所有候补记录
 */
export async function getAdminWaitlistsApi(
  params?: WaitlistQuery,
): Promise<PageResult<WaitlistItem>> {
  return requestClient.get<PageResult<WaitlistItem>>('/admin/waitlists', {
    params,
  });
}

/**
 * 管理员：取消候补记录
 */
export async function adminCancelWaitlistApi(
  waitlistId: number,
): Promise<null> {
  return requestClient.request<null>(`/admin/waitlists/${waitlistId}/cancel`,{
    method: 'PATCH',
  });
}
