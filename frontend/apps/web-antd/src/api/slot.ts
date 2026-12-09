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
