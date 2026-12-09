import { defineEventHandler, getQuery, getRouterParam } from 'h3';
import { mockUsers } from '~/utils/study-room-data';
import { useResponseError, useResponseSuccess } from '~/utils/response';

export default defineEventHandler(async (event) => {
  const id = Number(getRouterParam(event, 'id'));
  const query = getQuery(event);
  const status = query.status as 'DISABLED' | 'ENABLED' | undefined;
  const user = mockUsers.find((u) => u.userId === id);

  if (!user) {
    return useResponseError('用户不存在');
  }

  if (status !== undefined) {
    user.status = status;
  }

  return useResponseSuccess(true);
});
