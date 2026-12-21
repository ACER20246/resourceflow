import type { PageResult } from './common';

import { requestClient } from '#/api/request';

export type ReservationStatus = 'CANCELLED' | 'COMPLETED' | 'CONFIRMED' | 'EXPIRED';

export interface ReservationItem {
  reservationId: number;
  userId: number;
  username?: string;
  studentNumber?: string;
  resourceId: number;
  resourceName: string;
  slotId: number;
  slotDate: string;
  startTime: string;
  endTime: string;
  status: ReservationStatus;
  remark?: null | string;
  createdAt: string;
  cancelledAt?: null | string;
  completedAt?: null | string;
  checkedInAt?: null | string;
  confirmedAt?: null | string;
  expiredAt?: null | string;
  checkinDeadline?: null | string;
  canCheckIn: boolean;
  cancelReason?: string;
}

export interface CreateReservationParams {
  resourceId: number;
  slotId: number;
  requestId: string;
  remark?: null | string;
}

export interface ReservationQuery {
  status?: ReservationStatus;
  startDate?: string;
  endDate?: string;
  resourceName?: string;
  page?: number;
  pageSize?: number;
}

/**
 * 提交创建预约
 */
export async function createReservationApi(
  data: CreateReservationParams,
): Promise<ReservationItem> {
  return requestClient.post<ReservationItem>('/reservations', data);
}

/**
 * 获取当前用户的预约记录
 */
export async function getMyReservationsApi(
  params?: ReservationQuery,
): Promise<PageResult<ReservationItem>> {
  return requestClient.get<PageResult<ReservationItem>>('/reservations/my', {
    params,
  });
}

/**
 * 取消个人预约
 */
export async function cancelReservationApi(
  reservationId: number,
): Promise<ReservationItem> {
  return requestClient.post<ReservationItem>(`/reservations/${reservationId}`);
}

/**
 * 主动完成个人预约
 */
export async function completeReservationApi(
  reservationId: number,
): Promise<ReservationItem> {
  return requestClient.post<ReservationItem>(
    `/reservations/${reservationId}/complete`,
  );
}

/**
 * 预约签到打卡
 */
export async function checkInReservationApi(
  reservationId: number,
): Promise<boolean> {
  return requestClient.post<boolean>(`/reservations/${reservationId}/checkin`);
}

/**
 * 管理员：查询所有预约记录
 */
export async function getAdminReservationsApi(
  params?: ReservationQuery & { studentNumber?: string },
): Promise<PageResult<ReservationItem>> {
  return requestClient.get<PageResult<ReservationItem>>('/admin/reservations', {
    params,
  });
}

/**
 * 管理员：代签到
 */
export async function adminCheckInApi(
  reservationId: number,
): Promise<boolean> {
  return requestClient.request<boolean>(`/admin/reservations/${reservationId}/check-in`, {
    method: 'PATCH',
  });
}

/**
 * 管理员：取消预约
 */
export async function adminCancelReservationApi(
  reservationId: number,
): Promise<ReservationItem> {
  return requestClient.post<ReservationItem>(`/admin/reservations/${reservationId}/cancel`);
}

/**
 * 管理员：修改预约状态（仅支持 CANCELLED 或 COMPLETED）
 */
export async function adminUpdateReservationStatusApi(
  reservationId: number,
  status: 'CANCELLED' | 'COMPLETED',
): Promise<ReservationItem> {
  return requestClient.request<ReservationItem>(
    `/admin/reservations/${reservationId}/status`,
    {
      method: 'PATCH',
      params: { status },
    },
  );
}
