import { defineEventHandler, getRouterParam, setResponseStatus } from 'h3';
import { mockRooms } from '~/utils/study-room-data';
import { useResponseError, useResponseSuccess } from '~/utils/response';

export default defineEventHandler((event) => {
  const idStr = getRouterParam(event, 'id');
  const resourceId = Number(idStr);

  const index = mockRooms.findIndex((r) => r.resourceId === resourceId);
  if (index === -1) {
    setResponseStatus(event, 404);
    return useResponseError('Resource not found');
  }

  mockRooms.splice(index, 1);
  return useResponseSuccess(null);
});
