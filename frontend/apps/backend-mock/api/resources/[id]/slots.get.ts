import { defineEventHandler, getQuery, getRouterParam } from 'h3';
import { generateSlotsForDate } from '~/utils/study-room-data';
import { useResponseSuccess } from '~/utils/response';

export default defineEventHandler((event) => {
  const idStr = getRouterParam(event, 'id');
  const resourceId = Number(idStr);
  const query = getQuery(event);
  const dateStr = query.date ? String(query.date) : new Date().toISOString().slice(0, 10);

  const slots = generateSlotsForDate(resourceId, dateStr);

  return useResponseSuccess({
    resourceId,
    slotDate: dateStr,
    slots,
  });
});
