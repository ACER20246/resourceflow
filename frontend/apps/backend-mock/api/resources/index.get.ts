import { defineEventHandler, getQuery } from 'h3';
import { mockCategories, mockRooms } from '~/utils/study-room-data';
import { useResponseSuccess } from '~/utils/response';

export default defineEventHandler((event) => {
  const query = getQuery(event);
  const name = query.name ? String(query.name).trim() : '';
  const categoryId = query.categoryId ? Number(query.categoryId) : undefined;
  const status = query.status ? String(query.status) : undefined;
  const page = query.page ? Math.max(1, Number(query.page)) : 1;
  const pageSize = query.pageSize ? Math.max(1, Number(query.pageSize)) : 10;

  let filtered = [...mockRooms];

  if (name) {
    filtered = filtered.filter((r) => r.name.includes(name) || r.location.includes(name));
  }

  if (categoryId) {
    filtered = filtered.filter((r) => r.categoryId === categoryId);
  }

  if (status) {
    filtered = filtered.filter((r) => r.status === status);
  }

  const categoryMap = new Map(mockCategories.map((c) => [c.categoryId, c.name]));
  const enriched = filtered.map((r) => ({
    ...r,
    categoryName: categoryMap.get(r.categoryId) || null,
  }));

  const total = enriched.length;
  const startIndex = (page - 1) * pageSize;
  const records = enriched.slice(startIndex, startIndex + pageSize);

  return useResponseSuccess({
    items: records,
    records,
    page,
    pageSize,
    total,
  });
});
