import { defineEventHandler, getQuery } from 'h3';
import { mockUsers } from '~/utils/study-room-data';
import { useResponseSuccess } from '~/utils/response';

export default defineEventHandler((event) => {
  const query = getQuery(event);
  const realName = query.realName ? String(query.realName) : '';
  const studentNumber = query.studentNumber ? String(query.studentNumber) : '';
  const status = query.status ? String(query.status) : '';
  const page = query.page ? Math.max(1, Number(query.page)) : 1;
  const pageSize = query.pageSize ? Math.max(1, Number(query.pageSize)) : 10;

  let list = [...mockUsers];

  if (realName) {
    list = list.filter((u) => u.realName.includes(realName));
  }
  if (studentNumber) {
    list = list.filter((u) => u.studentNumber.includes(studentNumber));
  }
  if (status) {
    list = list.filter((u) => u.status === status);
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
