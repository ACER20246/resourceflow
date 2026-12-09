import { defineEventHandler, readBody } from 'h3';
import { mockRooms, mockWaitlists } from '~/utils/study-room-data';
import { useResponseSuccess } from '~/utils/response';

export default defineEventHandler(async (event) => {
  const body = await readBody(event);
  const slotId = Number(body.slotId);
  const resourceId = Math.floor(slotId / 100);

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

  const newId = Math.max(0, ...mockWaitlists.map((w) => w.waitlistId)) + 1;
  const currentSlotWaitlistCount = mockWaitlists.filter(
    (w) => w.slotId === slotId && w.status === 'WAITING',
  ).length;

  const newItem = {
    waitlistId: newId,
    userId: 2,
    slotId,
    resourceId,
    resourceName,
    slotDate: new Date().toISOString().slice(0, 10),
    startTime: timeInfo.start,
    endTime: timeInfo.end,
    status: 'WAITING' as const,
    queueNo: currentSlotWaitlistCount + 1,
    createdAt: new Date().toISOString(),
  };

  mockWaitlists.unshift(newItem);

  return useResponseSuccess({
    waitlistId: newId,
    slotId,
    status: 'WAITING',
    queueNo: newItem.queueNo,
  });
});
