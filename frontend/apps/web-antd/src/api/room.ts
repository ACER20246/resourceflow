import type { PageResult, StatusEnum } from './common';

import { requestClient } from '#/api/request';

export interface RoomItem {
  resourceId: number;
  categoryId: number;
  categoryName?: null | string;
  name: string;
  location: string;
  capacity: number;
  description: string;
  status: StatusEnum;
  createdAt?: string;
  updatedAt?: string;
}

export interface RoomQuery {
  name?: string;
  categoryId?: number;
  status?: StatusEnum;
  page?: number;
  pageSize?: number;
}

export interface RoomPayload {
  name: string;
  description?: string;
  categoryId: number;
  location: string;
  capacity: number;
}

/**
 * 分页获取研修室列表
 */
export async function getRoomsApi(params?: RoomQuery): Promise<PageResult<RoomItem>> {
  return requestClient.get<PageResult<RoomItem>>('/resources', { params });
}

/**
 * 获取研修室详情
 */
export async function getRoomDetailApi(resourceId: number): Promise<RoomItem> {
  return requestClient.get<RoomItem>(`/resources/${resourceId}`);
}

/**
 * 管理员：新增研修室
 */
export async function createRoomApi(data: RoomPayload): Promise<null> {
  return requestClient.post<null>('/admin/resources', data);
}

/**
 * 管理员：修改研修室
 */
export async function updateRoomApi(
  resourceId: number,
  data: Partial<RoomPayload>,
): Promise<null> {
  return requestClient.request<null>(`/admin/resources/${resourceId}`, {
    method: 'PATCH',
    data,
  });
}

/**
 * 管理员：修改研修室状态
 */
export async function updateRoomStatusApi(
  resourceId: number,
  status: StatusEnum,
): Promise<null> {
  return requestClient.request<null>(`/admin/resources/${resourceId}/status`, {
    method: 'PATCH',
    params: { status },
  });
}

/**
 * 管理员：删除研修室
 */
export async function deleteRoomApi(resourceId: number): Promise<null> {
  return requestClient.delete<null>(`/admin/resources/${resourceId}`);
}
