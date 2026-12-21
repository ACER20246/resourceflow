package com.github.acer20246.resourceflow.common.enums;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 业务错误码。
 *
 * <p>编码规则：{@code {模块}_{4位序号}}，序号模块内从 0001 递增，不复用已删除的码。</p>
 * <ul>
 *   <li>COMMON_xxxx       通用        0xxx</li>
 *   <li>AUTH_xxxx         认证        10xx</li>
 *   <li>USER_xxxx         用户        11xx</li>
 *   <li>CATEGORY_xxxx     分类        20xx</li>
 *   <li>RESOURCE_xxxx     资源        21xx</li>
 *   <li>RESERVATION_xxxx  预约        30xx</li>
 *   <li>WAITLIST_xxxx     候补        40xx</li>
 *   <li>REPORT_xxxx       报告        50xx</li>
 *   <li>NOTIFICATION_xxxx 通知        60xx</li>
 * </ul>
 *
 * <p>新增模块请顺延编号段（如 50xx、60xx），并在此补充一行说明。</p>
 */
@Getter
public enum ErrorCode {

    // ===== 通用 0xxx =====
    BAD_REQUEST("COMMON_0001", "请求参数不合法", HttpStatus.BAD_REQUEST),
    UNAUTHORIZED("COMMON_0002", "未登录或登录状态已失效", HttpStatus.UNAUTHORIZED),
    FORBIDDEN("COMMON_0003", "无权执行该操作", HttpStatus.FORBIDDEN),
    TOO_MANY_REQUESTS("COMMON_0004", "请求过于频繁，请稍后再试", HttpStatus.TOO_MANY_REQUESTS),
    INTERNAL_ERROR("COMMON_0009", "服务器内部错误", HttpStatus.INTERNAL_SERVER_ERROR),
    NOT_FOUND("COMMON_0010", "请求的资源不存在", HttpStatus.NOT_FOUND),

    // ===== 认证 10xx =====
    AUTH_BAD_CREDENTIALS("AUTH_1001", "用户名或密码错误", HttpStatus.UNAUTHORIZED),
    AUTH_USER_DISABLED("AUTH_1002", "用户已被禁用", HttpStatus.FORBIDDEN),
    AUTH_USERNAME_EXISTS("AUTH_1003", "用户名已存在", HttpStatus.CONFLICT),

    // ===== 用户 11xx =====
    USER_NOT_FOUND("USER_1101", "用户不存在", HttpStatus.NOT_FOUND),

    // ===== 分类 20xx =====
    CATEGORY_NOT_FOUND("CATEGORY_2001", "分类不存在", HttpStatus.NOT_FOUND),
    CATEGORY_NAME_EXISTS("CATEGORY_2002", "分类名称已存在", HttpStatus.CONFLICT),
    CATEGORY_HAS_RESOURCES("CATEGORY_2003", "分类下存在资源，无法删除", HttpStatus.CONFLICT),

    // ===== 资源 21xx =====
    RESOURCE_NOT_FOUND("RESOURCE_2101", "资源不存在", HttpStatus.NOT_FOUND),
    RESOURCE_SLOT_CONCURRENT_MODIFIED("RESOURCE_2102", "资源时段已被并发修改，请刷新后重试", HttpStatus.CONFLICT),
    RESOURCE_SLOT_NOT_FOUND("RESOURCE_2103", "资源时段不存在", HttpStatus.NOT_FOUND),
    RESOURCE_ALREADY_EXISTS("RESOURCE_2104", "同名同位置的研修室已存在", HttpStatus.CONFLICT),

    // ===== 预约 30xx =====
    RESERVATION_NOT_FOUND("RESERVATION_3001", "预约不存在", HttpStatus.NOT_FOUND),
    RESERVATION_FORBIDDEN("RESERVATION_3002", "无权操作他人的预约", HttpStatus.FORBIDDEN),
    RESERVATION_SLOT_FULL("RESERVATION_3003", "该时段已约满，可加入候补", HttpStatus.CONFLICT),
    RESERVATION_OVERLAP("RESERVATION_3005", "该时段与已有预约冲突", HttpStatus.CONFLICT),
    RESERVATION_STATUS_INVALID("RESERVATION_3006", "当前预约状态不允许该操作", HttpStatus.CONFLICT),
    RESERVATION_CONCURRENT_MODIFIED("RESERVATION_3007", "预约状态已被并发修改，请刷新后重试", HttpStatus.CONFLICT),
    RESERVATION_REQUEST_IN_PROGRESS("RESERVATION_3008", "请求正在处理中，请稍后重试", HttpStatus.CONFLICT),
    RESERVATION_REQUEST_CONFLICT("RESERVATION_3009", "requestId 已用于其他预约请求", HttpStatus.CONFLICT),
    RESERVATION_CREATE_FAILED("RESERVATION_3004", "创建预约失败", HttpStatus.INTERNAL_SERVER_ERROR),

    // ===== 候补 40xx =====
    WAITLIST_NOT_FOUND("WAITLIST_4001", "候补记录不存在", HttpStatus.NOT_FOUND),
    WAITLIST_ALREADY_JOINED("WAITLIST_4002", "你已在该时段的候补队列中", HttpStatus.CONFLICT),
    WAITLIST_ALREADY_RESERVED("WAITLIST_4003", "你已预约该时段", HttpStatus.CONFLICT),
    WAITLIST_STATUS_INVALID("WAITLIST_4004", "当前候补状态不允许该操作", HttpStatus.CONFLICT),
    WAITLIST_REQUEST_CONFLICT("WAITLIST_4005", "requestId 已用于其他候补请求", HttpStatus.CONFLICT),

    // ===== 通知 60xx =====
    NOTIFICATION_NOT_FOUND("NOTIFICATION_6001", "通知不存在", HttpStatus.NOT_FOUND);


    /** 业务码，如 {@code COMMON_0001}。 */
    private final String code;
    /** 默认提示文案。 */
    private final String message;
    /** 对应的 HTTP 状态。 */
    private final HttpStatus httpStatus;

    ErrorCode(String code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    /**
     * 返回对应 HTTP 状态的整数编码。
     *
     * @return HTTP 状态码，例如 {@code 400}、{@code 404}
     */
    public int httpStatusValue() {
        return httpStatus.value();
    }
}