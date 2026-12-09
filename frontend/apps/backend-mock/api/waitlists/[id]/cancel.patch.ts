import { defineEventHandler, getRouterParam, setResponseStatus } from 'h3';
import { mockWaitlists } from '~/utils/study-room-data';
import { useResponseError, useResponseSuccess } from '~/utils/response';

export default defineEventHandler((event) => {
  const idStr = getRouterParam(event, 'id');
  const waitlistId = Number(idStr);

  const item = mockWaitlists.find((w) => w.waitlistId === waitlistId);
  if (!item) {
    setResponseStatus(event, 404);
    return useResponseError('Waitlist not found');
  }

  item.status = 'CANCELLED';
  return useResponseSuccess(null);
});
