package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.dto.CategoryDTO;
import com.github.acer20246.resourceflow.entity.Category;
import com.github.acer20246.resourceflow.entity.Resource;
import com.github.acer20246.resourceflow.mapper.CategoryMapper;
import com.github.acer20246.resourceflow.mapper.ResourceMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** {@link CategoryServiceImpl} 核心约束单元测试：重名校验与删前依赖校验。 */
@ExtendWith(MockitoExtension.class)
class CategoryServiceImplTest {

    @Mock
    private CategoryMapper categoryMapper;

    @Mock
    private ResourceMapper resourceMapper;

    @InjectMocks
    private CategoryServiceImpl categoryService;

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Category.class);
        TableInfoHelper.initTableInfo(assistant, Resource.class);
    }

    private Category buildCategory() {
        Category category = new Category();
        category.setCategoryId(1L);
        category.setName("研修室");
        category.setStatus(Status.ENABLED);
        return category;
    }

    @Test
    @DisplayName("新增分类：名称重复时抛出业务异常且不落库")
    void saveWithDuplicateName() {
        when(categoryMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> categoryService.save(new CategoryDTO("研修室", "重复分类")))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("分类名称已存在");
        verify(categoryMapper, never()).insert(any(Category.class));
    }

    @Test
    @DisplayName("删除分类：分类下存在资源时不允许删除")
    void deleteWithExistingResources() {
        when(categoryMapper.lockById(1L)).thenReturn(buildCategory());
        when(resourceMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> categoryService.delete(1L))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("分类下存在资源，无法删除");
        verify(categoryMapper, never()).deleteById(any(Long.class));
    }

    @Test
    @DisplayName("删除分类：分类下无资源时删除成功")
    void deleteSuccess() {
        when(categoryMapper.lockById(1L)).thenReturn(buildCategory());
        when(resourceMapper.selectCount(any())).thenReturn(0L);

        categoryService.delete(1L);

        verify(categoryMapper).deleteById(1L);
    }
}
