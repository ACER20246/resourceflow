import type { PageResult } from './common';

import { requestClient } from '#/api/request';

export type OperationResult = 'FAILURE' | 'SUCCESS';

export interface OperationLogItem {
  logId: number;
  operatorUserId?: null | number;
  operatorUsername?: null | string;
  module: string;
  action: string;
  targetType?: null | string;
  targetId?: null | string;
  requestId?: null | string;
  traceId?: null | string;
  result: OperationResult;
  detailJson?: null | string;
  ipAddress?: null | string;
  userAgent?: null | string;
  createdAt: string;
}

export interface OperationLogQuery {
  operatorUserId?: number;
  module?: string;
  action?: string;
  targetType?: string;
  targetId?: string;
  traceId?: string;
  result?: OperationResult;
  startDate?: string;
  endDate?: string;
  page?: number;
  pageSize?: number;
}

/**
 * 管理员：分页查询操作审计日志
 */
export async function getAdminOperationLogsApi(
  params?: OperationLogQuery,
): Promise<PageResult<OperationLogItem>> {
  return requestClient.get<PageResult<OperationLogItem>>(
    '/admin/operation-logs',
    { params },
  );
}
