import type { PageResult, StatusEnum } from './common';

import { requestClient } from '#/api/request';

export type SlotStatus = 'AVAILABLE' | 'DISABLED' | 'EXPIRED' | 'FULL';

export interface ResourceSlot {
  slotId: number;
  resourceId: number;
  startTime: string;
  endTime: string;
  slotDate: string;
  bookingCapacity: number;
  reservedCount: number;
  version: number;
  status: SlotStatus;
  createdAt?: string;
  updatedAt?: string;
}

export interface RoomSlotsResponse {
  resourceId: number;
  slotDate: string;
  slots: ResourceSlot[];
}

export interface SlotPageQuery {
  resourceId?: number;
  slotDate?: string;
  startTime?: string;
  endTime?: string;
  status?: SlotStatus;
  page?: number;
  pageSize?: number;
}

export interface CreateSlotPayload {
  slotDate: string;
  startTime: string;
  endTime: string;
  bookingCapacity?: 1;
}

/**
 * 分页查询时间段
 */
export async function getSlotsPageApi(
  params?: SlotPageQuery,
): Promise<PageResult<ResourceSlot>> {
  return requestClient.get<PageResult<ResourceSlot>>('/resources/slots', {
    params,
  });
}

/**
 * 查询指定研修室指定日期的所有时间段
 */
export async function getRoomSlotsApi(
  resourceId: number,
  date: string,
): Promise<RoomSlotsResponse> {
  return requestClient.get<RoomSlotsResponse>(`/resources/${resourceId}/slots`, {
    params: { date },
  });
}

/**
 * 管理员：为指定研修室新增单个时段
 */
export async function createResourceSlotApi(
  resourceId: number,
  data: CreateSlotPayload,
): Promise<ResourceSlot> {
  return requestClient.post<ResourceSlot>(
    `/admin/resources/${resourceId}/slots`,
    data,
  );
}

/**
 * 管理员：启用/停用时段
 */
export async function updateSlotStatusApi(
  slotId: number,
  status: StatusEnum,
): Promise<ResourceSlot> {
  return requestClient.request<ResourceSlot>(`/admin/slots/${slotId}/status`, {
    method: 'PATCH',
    params: { status },
  });
}

/**
 * 管理员：按配置模板批量补齐指定日期窗口内的时段
 */
export async function generateSlotsApi(params?: {
  endDate?: string;
  startDate?: string;
}): Promise<number> {
  return requestClient.post<number>('/admin/slots/generate', undefined, {
    params,
  });
}
