package com.github.acer20246.resourceflow.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 分页查询基类，各分页请求 DTO 通过继承复用页码和每页条数。
 */
@Data
public class PageQuery {
    /** 页码，从 1 开始；为空时使用接口默认值 1 */
    @Min(value = 1, message = "页码必须大于等于 1")
    private Integer page;
    /** 每页条数；为空时使用接口默认值（10 或 20），最大 100 */
    @Min(value = 1, message = "每页条数必须大于等于 1")
    @Max(value = 100, message = "每页条数不能超过 100")
    private Integer pageSize;
}
