package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.chaos.ChaosManager;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ResourceDTO;
import com.github.acer20246.resourceflow.dto.ResourcePageQueryDTO;
import com.github.acer20246.resourceflow.entity.Category;
import com.github.acer20246.resourceflow.entity.Resource;
import com.github.acer20246.resourceflow.mapper.CategoryMapper;
import com.github.acer20246.resourceflow.mapper.ResourceMapper;
import com.github.acer20246.resourceflow.service.ResourceService;
import com.github.acer20246.resourceflow.vo.ResourceVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 研修室资源服务实现（删除为逻辑停用，保留历史预约关联）。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ResourceServiceImpl implements ResourceService {
    private final ResourceMapper resourceMapper;
    private final CategoryMapper categoryMapper;
    private final ChaosManager chaosManager;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public PageResult<ResourceVO> listResources(ResourcePageQueryDTO queryDTO) {
        long start = System.currentTimeMillis();
        if (chaosManager.isEnabled(ChaosManager.SLOW_SQL)) {
            jdbcTemplate.execute("SELECT SLEEP(3)");
        }
        log.info("获取资源列表");
        ResourcePageQueryDTO query = queryDTO == null ? new ResourcePageQueryDTO() : queryDTO;
        long pageNum = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        long pageSize = query.getPageSize() == null || query.getPageSize() < 1 ? 20 : query.getPageSize();
        String name = query.getName() == null ? null : query.getName().trim();
        Page<ResourceVO> page = new Page<>(pageNum, pageSize);
        IPage<ResourceVO> resultPage = resourceMapper.listResources(
                page, query.getCategoryId(), name == null || name.isBlank() ? null : name, query.getStatus());
        List<ResourceVO> records = resultPage.getRecords() == null ? List.of() : resultPage.getRecords();
        long costMs = System.currentTimeMillis() - start;
        if (costMs > 1000) {
            log.warn("检测到慢SQL查询: method=ResourceServiceImpl.listResources, table=resource, costMs={}ms", costMs);
        }
        return new PageResult<>(records, page.getCurrent(), page.getSize(), resultPage.getTotal());
    }

    /** 将 Resource 转换为 ResourceVO，并补充分类名称。 */
    private ResourceVO convertToResourceVO(Resource resource) {
        ResourceVO resourceVO = new ResourceVO();
        BeanUtils.copyProperties(resource, resourceVO);
        if (resource.getCategoryId() != null) {
            Category category = categoryMapper.selectById(resource.getCategoryId());
            if (category != null) {
                resourceVO.setCategoryName(category.getName());
            }
        }
        return resourceVO;
    }

    /** 新增资源，默认启用。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addResource(ResourceDTO resourceDTO) {
        log.info("新增资源：{}", resourceDTO);
        validateResource(resourceDTO);
        validateCategoryId(resourceDTO.getCategoryId());
        Resource resource = new Resource();
        BeanUtils.copyProperties(resourceDTO, resource);
        resource.setCreatedAt(LocalDateTime.now());
        resource.setUpdatedAt(LocalDateTime.now());
        resource.setStatus(Status.ENABLED);
        try {
            resourceMapper.insert(resource);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.RESOURCE_ALREADY_EXISTS);
        }
    }

    /** 更新资源信息。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateResource(Long resourceId, ResourceDTO resourceDTO) {

        Resource resource = resourceMapper.selectById(resourceId);
        if (resource == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        validateResource(resourceDTO);
        validateCategoryId(resourceDTO.getCategoryId());
        BeanUtils.copyProperties(resourceDTO, resource);
        resource.setUpdatedAt(LocalDateTime.now());
        try {
            resourceMapper.updateById(resource);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.RESOURCE_ALREADY_EXISTS);
        }
    }

    /** 逻辑停用资源，保留历史预约关联。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteResource(Long resourceId) {
        Resource resource = resourceMapper.selectById(resourceId);
        if (resource == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        resource.setStatus(Status.DISABLED);
        resource.setUpdatedAt(LocalDateTime.now());
        resourceMapper.updateById(resource);
    }

    /** 查询资源详情。 */
    @Override
    public ResourceVO getResource(Long resourceId) {
        log.info("查询资源详情：{}", resourceId);
        if (resourceId == null) {
            throw new BusinessException("资源 ID 不能为空", ErrorCode.BAD_REQUEST);
        }
        Resource resource = resourceMapper.selectById(resourceId);
        if (resource == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        return convertToResourceVO(resource);
    }

    /** 修改资源启用状态。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeResourceStatus(Long resourceId, String status) {
        Resource resource = resourceMapper.selectById(resourceId);
        if (resource == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        Status newStatus;
        try {
            newStatus = Status.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("无效的资源状态: " + status, ErrorCode.BAD_REQUEST);
        }
        resource.setStatus(newStatus);
        resource.setUpdatedAt(LocalDateTime.now());
        resourceMapper.updateById(resource);
    }

    /** 验证资源请求字段是否合法。 */
    private void validateResource(ResourceDTO dto) {
        if (dto == null) {
            throw new BusinessException("资源请求不能为空");
        }
        if (dto.getCategoryId() == null) {
            throw new BusinessException("分类 ID 不能为空");
        }
        if (dto.getName() == null || dto.getName().isBlank()) {
            throw new BusinessException("资源名称不能为空");
        }
        if (dto.getLocation() == null || dto.getLocation().isBlank()) {
            throw new BusinessException("资源位置不能为空");
        }
        if (dto.getCapacity() == null || dto.getCapacity() <= 0) {
            throw new BusinessException("容纳人数必须大于 0");
        }
    }

    /** 校验分类是否存在。 */
    private void validateCategoryId(Long categoryId) {
        Category category = categoryMapper.lockSharedById(categoryId);
        if (category == null) {
            throw new BusinessException(ErrorCode.CATEGORY_NOT_FOUND);
        }
    }

}
