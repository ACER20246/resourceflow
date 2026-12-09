import { defineEventHandler, getRouterParam, setResponseStatus } from 'h3';
import { mockCategories, mockRooms } from '~/utils/study-room-data';
import { useResponseError, useResponseSuccess } from '~/utils/response';

export default defineEventHandler((event) => {
  const idStr = getRouterParam(event, 'id');
  const resourceId = Number(idStr);

  const room = mockRooms.find((r) => r.resourceId === resourceId);
  if (!room) {
    setResponseStatus(event, 404);
    return useResponseError('Resource not found');
  }

  const category = mockCategories.find((c) => c.categoryId === room.categoryId);

  return useResponseSuccess({
    ...room,
    categoryName: category?.name || null,
  });
});
