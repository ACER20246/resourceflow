import { defineEventHandler, getRouterParam, readBody, setResponseStatus } from 'h3';
import { mockRooms } from '~/utils/study-room-data';
import { useResponseError, useResponseSuccess } from '~/utils/response';

export default defineEventHandler(async (event) => {
  const idStr = getRouterParam(event, 'id');
  const resourceId = Number(idStr);
  const body = await readBody(event);

  const room = mockRooms.find((r) => r.resourceId === resourceId);
  if (!room) {
    setResponseStatus(event, 404);
    return useResponseError('Resource not found');
  }

  if (body.name !== undefined) room.name = body.name;
  if (body.categoryId !== undefined) room.categoryId = Number(body.categoryId);
  if (body.location !== undefined) room.location = body.location;
  if (body.capacity !== undefined) room.capacity = Number(body.capacity);
  if (body.description !== undefined) room.description = body.description;
  if (body.coverImage !== undefined) room.coverImage = body.coverImage;
  if (body.status !== undefined) room.status = body.status;
  room.updatedAt = new Date().toISOString();

  return useResponseSuccess(null);
});
