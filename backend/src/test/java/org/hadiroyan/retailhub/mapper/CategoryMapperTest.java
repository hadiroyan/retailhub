package org.hadiroyan.retailhub.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.response.CategoryResponse;
import org.hadiroyan.retailhub.model.Category;
import org.junit.jupiter.api.Test;

class CategoryMapperTest {

    CategoryMapper mapper = new CategoryMapper();

    @Test
    void should_map_root_category_with_children_and_product_counts() {
        Category root = category("Electronics", null);
        Category child = category("Phones", root);
        child.description = "Smartphones";

        CategoryResponse response = mapper.toResponse(root,
                Map.of(root.id, 2L, child.id, 5L), Map.of(root.id, List.of(child)));

        assertEquals(root.id, response.id);
        assertEquals("Electronics", response.name);
        assertEquals(2L, response.productCount);
        assertNull(response.parent);
        assertEquals(1, response.children.size());
        assertEquals("Phones", response.children.get(0).name);
        assertEquals("Smartphones", response.children.get(0).description);
        assertEquals(5L, response.children.get(0).productCount);
    }

    @Test
    void should_map_parent_info_and_no_children_for_child_category() {
        Category root = category("Electronics", null);
        Category child = category("Phones", root);

        CategoryResponse response = mapper.toResponse(child, Map.of(), Map.of());

        assertEquals(root.id, response.parent.id);
        assertNull(response.children);
    }

    @Test
    void should_use_zero_and_empty_list_when_counts_and_children_are_missing() {
        CategoryResponse response = mapper.toResponse(category("Electronics", null), Map.of(), Map.of());

        assertEquals(0L, response.productCount);
        assertTrue(response.children.isEmpty());
    }

    private Category category(String name, Category parent) {
        Category category = new Category();
        category.id = UUID.randomUUID();
        category.name = name;
        category.slug = name.toLowerCase();
        category.parent = parent;
        return category;
    }
}
