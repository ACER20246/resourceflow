package com.github.acer20246.resourceflow.common.result;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 通用分页响应结果。
 *
 * @param records 当前页的数据记录；没有数据时通常为空列表
 * @param page 当前页码，从 1 开始
 * @param pageSize 每页条数
 * @param total 满足查询条件的总记录数
 * @param <T> 分页记录类型
 */
@Schema(description = "分页结果")
public record PageResult<T>(
        @Schema(description = "当前页数据")
        List<T> records,

        @Schema(description = "页码")
        long page,

        @Schema(description = "每页条数")
        long pageSize,

        @Schema(description = "总条数")
        long total
) {
}
