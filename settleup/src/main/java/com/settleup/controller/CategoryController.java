package com.settleup.controller;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.settleup.dto.ApiResponse;
import com.settleup.entity.ExpenseCategory;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    public record CategoryItem(String code, String name) {
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CategoryItem>>> getCategories() {
        List<CategoryItem> categories = Arrays.stream(ExpenseCategory.values())
                .map(c -> new CategoryItem(c.name(), c.getDisplayName()))
                .toList();

        return ResponseEntity.ok(
                new ApiResponse<>(true, "Categories fetched successfully", categories, Instant.now())
        );
    }
}
