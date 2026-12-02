package com.ifpr.backend.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ifpr.backend.dto.CategoryCreationDTO;
import com.ifpr.backend.dto.CategoryResponseDTO;
import com.ifpr.backend.dto.CategoryUpdateDTO;
import com.ifpr.backend.entity.Category;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.repository.CategoryRepository;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional
    public CategoryResponseDTO create(CategoryCreationDTO dto, User owner) {

        Category category = new Category();

        category.setName(dto.name().trim());
        category.setType(dto.type());
        category.setUser(owner);

        Category savedCategory = categoryRepository.save(category);

        return new CategoryResponseDTO(
                savedCategory.getId(),
                savedCategory.getName(),
                savedCategory.getType(),
                savedCategory.getUser().getId()
        );
    }

    @Transactional(readOnly = true)
    public List<CategoryResponseDTO> listOwned(User owner) {

        List<Category> categories = categoryRepository.findByUser_Id(owner.getId());

        return categories.stream()
                .map(category -> new CategoryResponseDTO(
                        category.getId(),
                        category.getName(),
                        category.getType(),
                        category.getUser().getId()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<CategoryResponseDTO> findOwnedById(Long id, User owner) {

        return categoryRepository
                .findByIdAndUser_Id(id, owner.getId())
                .map(category -> new CategoryResponseDTO(
                        category.getId(),
                        category.getName(),
                        category.getType(),
                        category.getUser().getId()
                ));
    }

    @Transactional
    public Optional<CategoryResponseDTO> updateOwned(Long id, CategoryUpdateDTO dto, User owner) {

        Optional<Category> existingCategory = categoryRepository.findByIdAndUser_Id(id, owner.getId());

        if (existingCategory.isEmpty()) {
            return Optional.empty();
        }

        Category category = existingCategory.get();

        boolean typeChanged = category.getType() != dto.type();

        if (typeChanged && categoryRepository.hasTransactions(id)) {
            throw new BusinessException("Não é possível alterar o tipo de uma categoria que possui transações");
        }

        category.setName(dto.name().trim());
        category.setType(dto.type());

        Category savedCategory = categoryRepository.save(category);

        return Optional.of(new CategoryResponseDTO(
                savedCategory.getId(),
                savedCategory.getName(),
                savedCategory.getType(),
                savedCategory.getUser().getId()
        ));
    }

    @Transactional
    public boolean deleteOwned(Long id, User owner) {

        Optional<Category> category = categoryRepository.findByIdAndUser_Id(id, owner.getId());

        if (category.isEmpty()) {
            return false;
        }

        if (categoryRepository.hasTransactions(id)) {
            throw new BusinessException("Não é possível excluir uma categoria que possui transações");
        }

        categoryRepository.delete(category.get());

        return true;
    }
}
