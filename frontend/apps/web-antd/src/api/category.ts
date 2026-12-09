import type { StatusEnum } from './common';

import { requestClient } from '#/api/request';

export interface CategoryItem {
  categoryId:number;
  name: string;
  description?: string;
  status: StatusEnum;
  createdAt?: string;
  updatedAt?: string;
}

export interface CategoryPayload {
  name: string;
  description?: string;
  status?: StatusEnum;
}

/**
 * 获取空间分类列表
 */
export async function getCategoriesApi(): Promise<CategoryItem[]> {
  return requestClient.get<CategoryItem[]>('/categories');
}

/**
 * 管理员：新增分类
 */
export async function createCategoryApi(data: CategoryPayload): Promise<null> {
  return requestClient.post<null>('/admin/categories', data);
}

/**
 * 管理员：修改分类
 */
export async function updateCategoryApi(
  categoryId: number,
  data: Partial<CategoryPayload>,
): Promise<null> {
  return requestClient.request(`/admin/categories/${categoryId}`, {
    method: 'PATCH',
    data,
  });
}
/**
 * 管理员：修改分类状态
 */
export async function updateCategoryStatusApi(
  categoryId: number,
  status: StatusEnum,
): Promise<null> {
  return requestClient.request(`/admin/categories/${categoryId}/status`, {
    method: 'PATCH',
    params: { status },
  });
}

/**
 * 管理员：删除分类
 */
export async function deleteCategoryApi(categoryId: number): Promise<null> {
  return requestClient.delete<null>(`/admin/categories/${categoryId}`);
}
