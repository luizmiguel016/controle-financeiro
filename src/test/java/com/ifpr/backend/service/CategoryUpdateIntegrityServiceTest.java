package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ifpr.backend.dto.CategoryResponseDTO;
import com.ifpr.backend.dto.CategoryUpdateDTO;
import com.ifpr.backend.entity.Category;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.repository.CategoryRepository;

@ExtendWith(MockitoExtension.class)
class CategoryUpdateIntegrityServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        categoryService = new CategoryService(categoryRepository);
    }

    @Test
    void shouldAllowRenamingCategoryWithTransactions() {

        User owner = new User();
        owner.setId(3L);

        Category category = new Category();
        category.setId(20L);
        category.setName("Alimentação");
        category.setType(TransactionType.EXPENSE);
        category.setUser(owner);

        CategoryUpdateDTO dto = new CategoryUpdateDTO(
                "Supermercado",
                TransactionType.EXPENSE
        );

        when(categoryRepository.findByIdAndUser_Id(20L, 3L))
                .thenReturn(Optional.of(category));

        when(categoryRepository.save(category))
                .thenReturn(category);

        Optional<CategoryResponseDTO> response =
                categoryService.updateOwned(20L, dto, owner);

        assertTrue(response.isPresent());
        assertEquals("Supermercado", response.get().name());
        assertEquals(TransactionType.EXPENSE, response.get().type());

        verify(categoryRepository, never())
                .hasTransactions(anyLong());

        verify(categoryRepository).save(category);
    }

    @Test
    void shouldRejectTypeChangeWhenCategoryHasTransactions() {

        User owner = new User();
        owner.setId(3L);

        Category category = new Category();
        category.setId(20L);
        category.setName("Alimentação");
        category.setType(TransactionType.EXPENSE);
        category.setUser(owner);

        CategoryUpdateDTO dto = new CategoryUpdateDTO(
                "Salário",
                TransactionType.INCOME
        );

        when(categoryRepository.findByIdAndUser_Id(20L, 3L))
                .thenReturn(Optional.of(category));

        when(categoryRepository.hasTransactions(20L))
                .thenReturn(true);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> categoryService.updateOwned(20L, dto, owner)
        );

        assertEquals(
                "Não é possível alterar o tipo de uma categoria que possui transações",
                exception.getMessage()
        );

        assertEquals("Alimentação", category.getName());
        assertEquals(TransactionType.EXPENSE, category.getType());

        verify(categoryRepository).hasTransactions(20L);
        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void shouldAllowTypeChangeWhenCategoryHasNoTransactions() {

        User owner = new User();
        owner.setId(3L);

        Category category = new Category();
        category.setId(20L);
        category.setName("Alimentação");
        category.setType(TransactionType.EXPENSE);
        category.setUser(owner);

        CategoryUpdateDTO dto = new CategoryUpdateDTO(
                "Salário",
                TransactionType.INCOME
        );

        when(categoryRepository.findByIdAndUser_Id(20L, 3L))
                .thenReturn(Optional.of(category));

        when(categoryRepository.hasTransactions(20L))
                .thenReturn(false);

        when(categoryRepository.save(category))
                .thenReturn(category);

        Optional<CategoryResponseDTO> response =
                categoryService.updateOwned(20L, dto, owner);

        assertTrue(response.isPresent());
        assertEquals("Salário", response.get().name());
        assertEquals(TransactionType.INCOME, response.get().type());
        assertEquals(20L, response.get().id());
        assertEquals(3L, response.get().userId());

        verify(categoryRepository).hasTransactions(20L);
        verify(categoryRepository).save(category);
    }

    @Test
    void shouldNotUpdateAnotherUsersCategory() {

        User owner = new User();
        owner.setId(4L);

        CategoryUpdateDTO dto = new CategoryUpdateDTO(
                "Alteração indevida",
                TransactionType.INCOME
        );

        when(categoryRepository.findByIdAndUser_Id(20L, 4L))
                .thenReturn(Optional.empty());

        Optional<CategoryResponseDTO> response =
                categoryService.updateOwned(20L, dto, owner);

        assertTrue(response.isEmpty());

        verify(categoryRepository, never())
                .hasTransactions(anyLong());

        verify(categoryRepository, never())
                .save(any(Category.class));
    }
}
