import type { PageResult } from './common';

import { requestClient } from '#/api/request';

export type NotificationType =
  | 'RESERVATION_EXPIRED'
  | 'WAITLIST_PROMOTED'
  | string;

export interface UserNotificationItem {
  notificationId: number;
  type: NotificationType;
  title: string;
  content: string;
  /** 0 未读 / 1 已读 */
  isRead: number;
  createdAt: string;
}

export interface NotificationQuery {
  unreadOnly?: boolean;
  page?: number;
  pageSize?: number;
}

/**
 * 分页查询当前用户的站内通知
 */
export async function getMyNotificationsApi(
  params?: NotificationQuery,
): Promise<PageResult<UserNotificationItem>> {
  return requestClient.get<PageResult<UserNotificationItem>>(
    '/notifications/me',
    { params },
  );
}

/**
 * 查询当前用户的未读通知数量
 */
export async function getUnreadNotificationCountApi(): Promise<number> {
  return requestClient.get<number>('/notifications/unread-count');
}

/**
 * 标记单条通知为已读
 */
export async function markNotificationReadApi(
  notificationId: number,
): Promise<null> {
  return requestClient.request<null>(
    `/notifications/${notificationId}/read`,
    {
      method: 'PATCH',
    },
  );
}

/**
 * 将当前用户全部未读通知标记为已读
 */
export async function markAllNotificationsReadApi(): Promise<number> {
  return requestClient.post<number>('/notifications/read-all');
}
