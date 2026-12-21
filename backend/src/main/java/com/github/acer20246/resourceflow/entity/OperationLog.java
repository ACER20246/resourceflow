package com.github.acer20246.resourceflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 操作审计日志实体，对应表 operation_log。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationLog {

    /** 日志 ID，自增主键。*/
    @TableId(value = "log_id", type = IdType.AUTO)
    private Long logId;

    /** 操作用户 ID，系统任务可为空。*/
    private Long operatorUserId;

    /** 操作 usernames 快照，防止用户改名后历史日志失真。*/
    private String operatorUsername;

    /** 业务模块，如用户管理、预约管理、资源管理。*/
    private String module;

    /** 操作类型，如禁用账号、取消预约、新增时段。*/
    private String action;

    /** 操作对象类型，如 USER、RESERVATION、RESOURCE_SLOT。*/
    private String targetType;

    /** 操作对象 ID，使用字符串以兼容不同类型主键或复合标识。*/
    private String targetId;

    /** 业务请求 ID，用于关联同一次业务操作。*/
    private String requestId;

    /** 链路追踪 ID，用于日志排障。*/
    private String traceId;

    /** 操作结果，取值 SUCCESS 或 FAILURE。*/
    private String result;

    /** 操作详情 JSON 字符串，记录脱敏后的参数、变更内容或失败原因。*/
    private String detailJson;

    /** 客户端 IP，兼容 IPv6。*/
    private String ipAddress;

    /** 客户端 User-Agent。*/
    private String userAgent;

    /** 操作时间*/
    private LocalDateTime createdAt;
}