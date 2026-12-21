package com.github.acer20246.resourceflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.entity.Resource;
import com.github.acer20246.resourceflow.vo.ResourceVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 研修室资源数据访问接口（{@code resource} 表）。 */
@Mapper
public interface ResourceMapper extends BaseMapper<Resource> {
    /**
     * 查询所有已启用（ENABLED）的研修室 ID。
     *
     * @return 已启用研修室的 ID 列表；无匹配记录时返回空列表
     */
    @Select("SELECT resource_id FROM resource WHERE status='ENABLED'")
    List<Long> selectEnabledResourceIds();

    /**
     * 排他锁定研修室行（FOR UPDATE），用于新增时段时串行化重叠校验。
     *
     * @param resourceId 研修室资源 ID
     * @return 锁定的研修室资源；不存在时返回 {@code null}
     */
    @Select("SELECT * FROM resource WHERE resource_id = #{resourceId} FOR UPDATE")
    Resource lockById(Long resourceId);

    /**
     * 分页查询研修室列表并关联分类名称，按分类 ID 和资源 ID 排序。
     *
     * @param page 分页参数及结果承载对象
     * @param categoryId 分类 ID；为 {@code null} 时不按分类过滤
     * @param name 研修室名称模糊查询关键字；为 {@code null} 或空串时不按名称过滤
     * @param status 资源状态；为 {@code null} 时不按状态过滤
     * @return 包含分类名称的研修室分页结果
     */
    IPage<ResourceVO> listResources(Page<ResourceVO> page, Long categoryId, String name, Status status);
}
