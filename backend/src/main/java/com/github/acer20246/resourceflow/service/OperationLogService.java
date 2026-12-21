package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.OperationLogPageQueryDTO;
import com.github.acer20246.resourceflow.entity.OperationLog;
import com.github.acer20246.resourceflow.vo.OperationLogVO;

/** 操作审计日志服务接口。 */
public interface OperationLogService {

    /**
     * 异步写入单条操作审计日志。
     *
     * @param log 操作日志实体
     */
    void record(OperationLog log);

    /**
     * 管理端分页查询操作审计日志。
     *
     * @param queryDTO 分页与筛选条件
     * @return 操作审计日志分页结果
     */
    PageResult<OperationLogVO> listOperationLogs(OperationLogPageQueryDTO queryDTO);
}
