package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ResourceDTO;
import com.github.acer20246.resourceflow.dto.ResourcePageQueryDTO;
import com.github.acer20246.resourceflow.dto.ResourceSlotDTO;
import com.github.acer20246.resourceflow.vo.ResourceVO;

/**
 * 研修室资源服务，提供资源分页查询、详情查看与维护能力。
 *
 * <p>资源删除采用逻辑停用而非物理删除，以保留历史预约与候补数据的关联。</p>
 */
public interface ResourceService {

    /**
     * 按分类、名称和状态分页查询研修室资源。
     *
     * @param queryDTO 分页与筛选条件；传 {@code null} 时使用默认分页并查询全部资源
     * @return 包含资源记录、当前页、每页条数和总条数的分页结果
     */
    PageResult<ResourceVO> listResources(ResourcePageQueryDTO queryDTO);

    /**
     * 新增研修室资源，并将初始状态设置为启用。
     *
     * @param resourceDTO 资源名称、分类、位置、容纳人数及描述
     */
    void addResource(ResourceDTO resourceDTO);

    /**
     * 修改指定研修室资源的基础信息。
     *
     * @param resourceId 资源 ID
     * @param resourceDTO 新的资源名称、分类、位置、容纳人数及描述
     */
    void updateResource(Long resourceId, ResourceDTO resourceDTO);

    /**
     * 逻辑停用研修室资源，保留历史预约关联。
     *
     * @param resourceId 资源 ID
     */
    void deleteResource(Long resourceId);

    /**
     * 查询指定研修室资源详情，并补充分类名称。
     *
     * @param resourceId 资源 ID
     * @return 资源详情视图
     */
    ResourceVO getResource(Long resourceId);

    /**
     * 修改研修室资源启用状态。
     *
     * @param resourceId 资源 ID
     * @param status 目标状态名称，支持不区分大小写的 {@code ENABLED} 或 {@code DISABLED}
     */
    void changeResourceStatus(Long resourceId, String status);
}
