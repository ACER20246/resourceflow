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

@Mapper
public interface ResourceMapper extends BaseMapper<Resource> {
    /**
     * 查询所有启用的资源 ID
     *
     * @return
     */
    @Select("SELECT resource_id FROM resource WHERE status='ENABLED'")
    List<Long> selectEnabledResourceIds();

    /**
     * 分页查询资源列表
     *
     * @param page       分页信息
     * @param categoryId 分类 ID
     * @param name       资源名称
     * @param status     资源状态
     * @return 资源列表
     */
    IPage<ResourceVO> listResources(Page<ResourceVO> page, Long categoryId, String name, Status status);
}
