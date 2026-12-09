import { defineEventHandler } from 'h3';
import { mockCategories } from '~/utils/study-room-data';
import { useResponseSuccess } from '~/utils/response';

export default defineEventHandler(() => {
  return useResponseSuccess(mockCategories);
});
