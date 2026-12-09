package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ResourceDTO;
import com.github.acer20246.resourceflow.dto.ResourcePageQueryDTO;
import com.github.acer20246.resourceflow.dto.ResourceSlotDTO;
import com.github.acer20246.resourceflow.vo.ResourceVO;

/**
 * 研修室资源服务：维护研修室的查询、新增、修改、启停和逻辑删除。
 *
 * <p>新增和修改会校验分类存在且字段合法；删除为逻辑停用，保留历史预约关联。</p>
 */
public interface ResourceService {
    /**
     * 分页查询研修室资源。
     *
     * @param queryDTO 分页与筛选条件，可为空
     * @return 资源分页结果
     */
    PageResult<ResourceVO> listResources(ResourcePageQueryDTO queryDTO);

    /**
     * 新增研修室资源，新资源默认启用。
     *
     * @param resourceDTO 资源信息
     */
    void addResource(ResourceDTO resourceDTO);

    /**
     * 修改研修室资源。
     *
     * @param resourceId  资源 ID
     * @param resourceDTO 新的资源信息
     */
    void updateResource(Long resourceId, ResourceDTO resourceDTO);

    /**
     * 逻辑删除（停用）资源，保留历史预约关联。
     *
     * @param resourceId 资源 ID
     */
    void deleteResource(Long resourceId);

    /**
     * 查询指定资源的详情。
     *
     * @param resourceId 资源 ID
     * @return 资源详情
     */
    ResourceVO getResource(Long resourceId);

    /**
     * 修改资源启用状态。
     *
     * @param resourceId 资源 ID
     * @param status     目标状态字符串
     */
    void changeResourceStatus(Long resourceId, String status);
}