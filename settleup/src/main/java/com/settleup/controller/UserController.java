package com.settleup.controller;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.settleup.dto.ApiResponse;
import com.settleup.dto.UserRequest;
import com.settleup.dto.UserResponse;
import com.settleup.service.UserService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // Create a user
    @PostMapping
    public ResponseEntity<ApiResponse<UserResponse>> createUser(
            @Valid @RequestBody UserRequest request) {

        UserResponse user = userService.createUser(request);

        ApiResponse<UserResponse> response = new ApiResponse<>(
                true,
                "User created successfully",
                user,
                Instant.now()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Get all users
    @GetMapping
    public ResponseEntity<ApiResponse<List<UserResponse>>> getAllUsers() {

        List<UserResponse> users = userService.getAllUsers();

        ApiResponse<List<UserResponse>> response = new ApiResponse<>(
                true,
                "Users retrieved successfully",
                users,
                Instant.now()
        );

        return ResponseEntity.ok(response);
    }

    // Get user by ID
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(
            @PathVariable Long id) {

        UserResponse user = userService.getUserById(id);

        ApiResponse<UserResponse> response = new ApiResponse<>(
                true,
                "User retrieved successfully",
                user,
                Instant.now()
        );

        return ResponseEntity.ok(response);
    }

    // Update a user
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UserRequest request) {

        UserResponse user = userService.updateUser(id, request);

        ApiResponse<UserResponse> response = new ApiResponse<>(
                true,
                "User updated successfully",
                user,
                Instant.now()
        );

        return ResponseEntity.ok(response);
    }

    // Delete a user
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteUser(
            @PathVariable Long id) {

        userService.deleteUser(id);

        ApiResponse<Void> response = new ApiResponse<>(
                true,
                "User deleted successfully",
                null,
                Instant.now()
        );

        return ResponseEntity.ok(response);
    }

    @GetMapping("/me")
public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser(
        Authentication authentication) {

    String email = authentication.getName();

    UserResponse user = userService.getCurrentUser(email);

    ApiResponse<UserResponse> response = new ApiResponse<>(
            true,
            "User profile fetched successfully",
            user,
            Instant.now()
    );

    return ResponseEntity.ok(response);
}
}