package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.acer20246.resourceflow.chaos.ChaosManager;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.dto.ResourceDTO;
import com.github.acer20246.resourceflow.entity.Category;
import com.github.acer20246.resourceflow.entity.Resource;
import com.github.acer20246.resourceflow.mapper.CategoryMapper;
import com.github.acer20246.resourceflow.mapper.ResourceMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** {@link ResourceServiceImpl} 核心规则单元测试：分类校验、默认启用态与逻辑停用。 */
@ExtendWith(MockitoExtension.class)
class ResourceServiceImplTest {

    @Mock
    private ResourceMapper resourceMapper;

    @Mock
    private CategoryMapper categoryMapper;

    @Mock
    private ChaosManager chaosManager;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private ResourceServiceImpl resourceService;

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Resource.class);
        TableInfoHelper.initTableInfo(assistant, Category.class);
    }

    private Resource buildResource() {
        Resource resource = new Resource();
        resource.setResourceId(1001L);
        resource.setCategoryId(1L);
        resource.setName("A101 研修室");
        resource.setStatus(Status.ENABLED);
        return resource;
    }

    private Category buildCategory() {
        Category category = new Category();
        category.setCategoryId(1L);
        category.setStatus(Status.ENABLED);
        return category;
    }

    private ResourceDTO buildResourceDTO() {
        return new ResourceDTO("A101 研修室", "配备投影仪", 1L, "1 楼 A101", 12);
    }

    @Test
    @DisplayName("新增资源：分类不存在时抛出业务异常")
    void addResourceWithUnknownCategory() {
        when(categoryMapper.lockSharedById(999L)).thenReturn(null);

        ResourceDTO dto = buildResourceDTO();
        dto.setCategoryId(999L);
        assertThatThrownBy(() -> resourceService.addResource(dto))
                .isInstanceOf(BusinessException.class)
                .hasMessage("分类不存在");
        verify(resourceMapper, never()).insert(any(Resource.class));
    }

    @Test
    @DisplayName("新增资源：成功时默认状态 ENABLED 并写入时间戳")
    void addResourceSuccess() {
        when(categoryMapper.lockSharedById(1L)).thenReturn(buildCategory());

        resourceService.addResource(buildResourceDTO());

        ArgumentCaptor<Resource> captor = ArgumentCaptor.forClass(Resource.class);
        verify(resourceMapper).insert(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(Status.ENABLED);
        assertThat(captor.getValue().getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("删除资源（逻辑停用）：置为 DISABLED 而非物理删除")
    void deleteResourceSuccess() {
        when(resourceMapper.selectById(1001L)).thenReturn(buildResource());

        resourceService.deleteResource(1001L);

        ArgumentCaptor<Resource> captor = ArgumentCaptor.forClass(Resource.class);
        verify(resourceMapper).updateById(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(Status.DISABLED);
        verify(resourceMapper, never()).deleteById(any(Long.class));
    }
}
