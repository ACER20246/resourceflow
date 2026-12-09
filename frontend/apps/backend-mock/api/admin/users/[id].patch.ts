import { defineEventHandler, getRouterParam, readBody } from 'h3';
import { mockUsers } from '~/utils/study-room-data';
import { useResponseError, useResponseSuccess } from '~/utils/response';

export default defineEventHandler(async (event) => {
  const id = Number(getRouterParam(event, 'id'));
  const body = await readBody(event);
  const user = mockUsers.find((u) => u.userId === id);

  if (!user) {
    return useResponseError('用户不存在');
  }

  if (body.status !== undefined) user.status = body.status;
  if (body.roles !== undefined) user.roles = body.roles;

  return useResponseSuccess(null);
});
