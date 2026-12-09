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

/**
 * 研修室资源数据访问接口，对应 {@code resource} 表。
 */
@Mapper
public interface ResourceMapper extends BaseMapper<Resource> {
    /**
     * 查询所有启用状态（ENABLED）的研修室 ID。
     *
     * <p>供定时任务为启用中的研修室生成预约时段。</p>
     *
     * @return 启用的研修室 ID 列表，没有时返回空列表
     */
    @Select("SELECT resource_id FROM resource WHERE status='ENABLED'")
    List<Long> selectEnabledResourceIds();

    /**
     * 分页查询研修室列表，并关联分类名称。
     *
     * <p>各筛选参数为空时忽略该条件；名称使用模糊匹配。结果按分类 ID、研修室 ID 升序排列。</p>
     *
     * @param page       分页参数
     * @param categoryId 分类 ID，为空时不限制
     * @param name       研修室名称关键字，为空时不限制
     * @param status     研修室状态，为空时不限制
     * @return 研修室分页结果
     */
    IPage<ResourceVO> listResources(Page<ResourceVO> page, Long categoryId, String name, Status status);
}
