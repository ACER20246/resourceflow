package com.github.acer20246.resourceflow.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 操作审计日志视图。 */
@Schema(description = "操作审计日志详情")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationLogVO {

    /** 日志 ID */
    private Long logId;
    /** 操作用户 ID，系统任务可为空 */
    private Long operatorUserId;
    /** 操作用户名快照 */
    private String operatorUsername;
    /** 业务模块 */
    private String module;
    /** 操作类型 */
    private String action;
    /** 操作对象类型 */
    private String targetType;
    /** 操作对象 ID */
    private String targetId;
    /** 业务请求 ID */
    private String requestId;
    /** 链路追踪 ID */
    private String traceId;
    /** 操作结果：SUCCESS 或 FAILURE */
    private String result;
    /** 操作详情 JSON 字符串 */
    private String detailJson;
    /** 客户端 IP */
    private String ipAddress;
    /** 客户端 User-Agent */
    private String userAgent;
    /** 操作时间 */
    private LocalDateTime createdAt;
}
