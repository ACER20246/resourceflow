import { defineEventHandler, readBody } from 'h3';
import { mockRooms } from '~/utils/study-room-data';
import { useResponseSuccess } from '~/utils/response';

export default defineEventHandler(async (event) => {
  const body = await readBody(event);
  const newId = Math.max(0, ...mockRooms.map((r) => r.resourceId)) + 1;

  const now = new Date().toISOString();
  mockRooms.unshift({
    resourceId: newId,
    categoryId: Number(body.categoryId) || 1,
    name: body.name || '新研修室',
    location: body.location || '图书馆',
    capacity: Number(body.capacity) || 4,
    description: body.description || '',
    coverImage: body.coverImage || 'https://images.unsplash.com/photo-1497366216548-37526070297c?w=600&q=80',
    status: body.status || 'ENABLED',
    createdAt: now,
    updatedAt: now,
  });

  return useResponseSuccess(null);
});
