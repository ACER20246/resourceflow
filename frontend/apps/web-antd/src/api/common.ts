export type StatusEnum = 'DISABLED' | 'ENABLED';

export interface PageResult<T> {
  records: T[];
  page: number;
  pageSize: number;
  total: number;
}
