import { defineEventHandler, getQuery } from 'h3';
import { mockWaitlists } from '~/utils/study-room-data';
import { useResponseSuccess } from '~/utils/response';

export default defineEventHandler((event) => {
  const query = getQuery(event);
  const status = query.status ? String(query.status) : '';
  const resourceName = query.resourceName ? String(query.resourceName) : '';
  const startDate = query.startDate ? String(query.startDate) : '';
  const endDate = query.endDate ? String(query.endDate) : '';
  const page = query.page ? Math.max(1, Number(query.page)) : 1;
  const pageSize = query.pageSize ? Math.max(1, Number(query.pageSize)) : 10;

  let list = mockWaitlists.filter((w) => w.userId === 2);

  if (status) {
    list = list.filter((w) => w.status === status);
  }
  if (resourceName) {
    list = list.filter((w) => w.resourceName.includes(resourceName));
  }
  if (startDate) {
    list = list.filter((w) => w.slotDate >= startDate);
  }
  if (endDate) {
    list = list.filter((w) => w.slotDate <= endDate);
  }

  const total = list.length;
  const startIndex = (page - 1) * pageSize;
  const records = list.slice(startIndex, startIndex + pageSize);

  return useResponseSuccess({
    items: records,
    records,
    page,
    pageSize,
    total,
  });
});
