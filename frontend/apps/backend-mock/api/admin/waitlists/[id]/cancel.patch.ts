import { defineEventHandler, getRouterParam } from 'h3';
import { mockWaitlists } from '~/utils/study-room-data';
import { useResponseError, useResponseSuccess } from '~/utils/response';

export default defineEventHandler((event) => {
  const id = Number(getRouterParam(event, 'id'));
  const waitlist = mockWaitlists.find((w) => w.waitlistId === id);

  if (!waitlist) {
    return useResponseError('候补记录不存在');
  }

  waitlist.status = 'CANCELLED';
  return useResponseSuccess(null);
});
