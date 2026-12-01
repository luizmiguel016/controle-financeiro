
package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

import com.ifpr.backend.entity.Category;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.exception.ConflictException;
import com.ifpr.backend.repository.CategoryRepository;

@ExtendWith(MockitoExtension.class)
class CategoryDeletionServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        categoryService = new CategoryService(categoryRepository);
    }

    @Test
    void shouldDeleteOwnedCategoryWithoutTransactions() {

        User owner = new User();
        owner.setId(3L);

        Category category = new Category();
        category.setId(20L);
        category.setName("Alimentação");
        category.setType(TransactionType.EXPENSE);
        category.setUser(owner);

        when(categoryRepository.findByIdAndUser_Id(20L, 3L))
                .thenReturn(Optional.of(category));

        when(categoryRepository.hasTransactions(20L))
                .thenReturn(false);

        boolean deleted = categoryService.deleteOwned(20L, owner);

        assertTrue(deleted);

        verify(categoryRepository).findByIdAndUser_Id(20L, 3L);
        verify(categoryRepository).hasTransactions(20L);
        verify(categoryRepository).delete(category);
    }

    @Test
    void shouldRejectDeletionOfCategoryWithTransactions() {

        User owner = new User();
        owner.setId(3L);

        Category category = new Category();
        category.setId(20L);
        category.setName("Alimentação");
        category.setType(TransactionType.EXPENSE);
        category.setUser(owner);

        when(categoryRepository.findByIdAndUser_Id(20L, 3L))
                .thenReturn(Optional.of(category));

        when(categoryRepository.hasTransactions(20L))
                .thenReturn(true);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> categoryService.deleteOwned(20L, owner)
        );

        assertEquals(
                "Não é possível excluir uma categoria que possui transações",
                exception.getMessage()
        );

        verify(categoryRepository).findByIdAndUser_Id(20L, 3L);
        verify(categoryRepository).hasTransactions(20L);

        verify(categoryRepository, never())
                .delete(any(Category.class));
    }

    @Test
    void shouldNotDeleteAnotherUsersCategory() {

        User owner = new User();
        owner.setId(4L);

        when(categoryRepository.findByIdAndUser_Id(20L, 4L))
                .thenReturn(Optional.empty());

        boolean deleted = categoryService.deleteOwned(20L, owner);

        assertFalse(deleted);

        verify(categoryRepository).findByIdAndUser_Id(20L, 4L);

        verify(categoryRepository, never())
                .hasTransactions(anyLong());

        verify(categoryRepository, never())
                .delete(any(Category.class));
    }
}
