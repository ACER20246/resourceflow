package com.github.acer20246.resourceflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.acer20246.resourceflow.entity.Resource;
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
}
