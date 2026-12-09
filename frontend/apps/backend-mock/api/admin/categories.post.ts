import { defineEventHandler, readBody } from 'h3';
import { mockCategories } from '~/utils/study-room-data';
import { useResponseSuccess } from '~/utils/response';

export default defineEventHandler(async (event) => {
  const body = await readBody(event);
  const newId = Math.max(0, ...mockCategories.map((c) => c.categoryId)) + 1;
  const now = new Date().toISOString();

  mockCategories.push({
    categoryId: newId,
    name: body.name || '新分类',
    description: body.description || '',
    status: body.status || 'ENABLED',
    createdAt: now,
    updatedAt: now,
  });

  return useResponseSuccess(null);
});
