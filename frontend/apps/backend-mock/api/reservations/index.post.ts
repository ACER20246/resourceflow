import { defineEventHandler, readBody } from 'h3';
import { mockReservations, mockRooms } from '~/utils/study-room-data';
import { useResponseSuccess } from '~/utils/response';

export default defineEventHandler(async (event) => {
  const body = await readBody(event);
  const resourceId = Number(body.resourceId);
  const slotId = Number(body.slotId);
  const remark = body.remark || '';

  const room = mockRooms.find((r) => r.resourceId === resourceId);
  const resourceName = room?.name || `研修室 #${resourceId}`;

  const timeTemplates = [
    { start: '08:30:00', end: '10:00:00' },
    { start: '10:15:00', end: '11:45:00' },
    { start: '14:00:00', end: '15:30:00' },
    { start: '15:45:00', end: '17:15:00' },
    { start: '18:30:00', end: '20:30:00' },
  ];
  const slotIdx = (slotId % 100) - 1;
  const timeInfo = timeTemplates[slotIdx] || { start: '08:30:00', end: '10:00:00' };

  const newId = Math.max(0, ...mockReservations.map((r) => r.reservationId)) + 1;
  const slotDate = new Date().toISOString().slice(0, 10);

  const newReservation = {
    reservationId: newId,
    userId: 2,
    userName: '张三',
    studentNumber: '2023010101',
    resourceId,
    resourceName,
    slotId,
    slotDate,
    startTime: timeInfo.start,
    endTime: timeInfo.end,
    status: 'CONFIRMED' as const,
    remark,
    createdAt: new Date().toISOString(),
    cancelledAt: null,
    completedAt: null,
    checkedInAt: null,
    checkinDeadline: `${slotDate}T${timeInfo.start}`,
    canCheckIn: true,
  };

  mockReservations.unshift(newReservation);

  return useResponseSuccess(newReservation);
});
