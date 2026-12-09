import { defineEventHandler, getRouterParam } from 'h3';
import { mockCategories, mockRooms } from '~/utils/study-room-data';
import { useResponseError, useResponseSuccess } from '~/utils/response';

export default defineEventHandler((event) => {
  const id = Number(getRouterParam(event, 'id'));
  const hasRooms = mockRooms.some((r) => r.categoryId === id);
  if (hasRooms) {
    return useResponseError('该分类下仍有关联研修室，禁止直接删除');
  }

  const index = mockCategories.findIndex((c) => c.categoryId === id);
  if (index !== -1) {
    mockCategories.splice(index, 1);
  }

  return useResponseSuccess(null);
});
