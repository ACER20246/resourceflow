import { defineEventHandler, getRouterParam, readBody } from 'h3';
import { mockCategories } from '~/utils/study-room-data';
import { useResponseError, useResponseSuccess } from '~/utils/response';

export default defineEventHandler(async (event) => {
  const id = Number(getRouterParam(event, 'id'));
  const body = await readBody(event);
  const category = mockCategories.find((c) => c.categoryId === id);

  if (!category) {
    return useResponseError('空间分类不存在');
  }

  if (body.name !== undefined) category.name = body.name;
  if (body.description !== undefined) category.description = body.description;
  if (body.status !== undefined) category.status = body.status;
  category.updatedAt = new Date().toISOString();

  return useResponseSuccess(null);
});
