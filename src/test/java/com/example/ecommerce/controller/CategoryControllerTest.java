package com.example.ecommerce.controller;

import com.example.ecommerce.dto.CategoryResponse;
import com.example.ecommerce.security.JwtAuthenticationFilter;
import com.example.ecommerce.service.CategoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Controller-layer test: verifies the HTTP contract (status codes, JSON
 * shape) without touching the real database. The service layer is mocked,
 * so this test is fast and only checks "does the controller wire requests
 * and responses correctly" — not business logic, which is covered
 * separately in OrderServiceTest.
 *
 * @WebMvcTest still loads our real SecurityConfig (Spring Security's
 * intentional behavior, so security rules can be tested realistically).
 * SecurityConfig needs UserDetailsService and JwtAuthenticationFilter beans
 * to construct — we supply empty Mockito mocks for both here just to
 * satisfy that dependency, since we don't care about real auth behavior
 * in this particular test. addFilters = false then skips actually running
 * the security filter chain against our test requests.
 */
@WebMvcTest(CategoryController.class)
@AutoConfigureMockMvc(addFilters = false)
class CategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoryService categoryService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void getAllCategories_returnsOkWithCategoryList() throws Exception {
        CategoryResponse category = CategoryResponse.builder()
                .id(1L)
                .name("Electronics")
                .description("Electronic gadgets and accessories")
                .build();

        when(categoryService.getAllCategories()).thenReturn(List.of(category));

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("Electronics"));
    }

    @Test
    void getCategoryById_returnsOkWithSingleCategory() throws Exception {
        CategoryResponse category = CategoryResponse.builder()
                .id(1L)
                .name("Electronics")
                .description("Electronic gadgets and accessories")
                .build();

        when(categoryService.getCategoryById(1L)).thenReturn(category);

        mockMvc.perform(get("/api/categories/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Electronics"))
                .andExpect(jsonPath("$.description").value("Electronic gadgets and accessories"));
    }
}