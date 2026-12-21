package com.settleup.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.dto.RegisterRequest;
import com.settleup.dto.UserRequest;
import com.settleup.dto.UserResponse;
import com.settleup.entity.User;
import com.settleup.repository.UserRepository;

@Service
public class UserService {

    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;

    public UserService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder) {

    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
}

    // Create a user
    public UserResponse createUser(UserRequest request) {

        if (userRepository.findByEmail(request.email()).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already exists"
            );
        }

        User user = new User(
                request.name(),
                request.email(),
                ""
        );

        User savedUser = userRepository.save(user);

        return mapToResponse(savedUser);
    }

    // Retrieve all users
    public List<UserResponse> getAllUsers() {

        return userRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Retrieve one user
    public UserResponse getUserById(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found with id: " + id
                ));

        return mapToResponse(user);
    }

    // Update a user
    public UserResponse updateUser(Long id, UserRequest request) {

        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found with id: " + id
                ));

        userRepository.findByEmail(request.email())
                .filter(existingUser -> !existingUser.getId().equals(id))
                .ifPresent(existingUser -> {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Email already exists"
                    );
                });

        user.setName(request.name());
        user.setEmail(request.email());

        User updatedUser = userRepository.save(user);

        return mapToResponse(updatedUser);
    }

    // Delete a user
    public void deleteUser(Long id) {

        if (!userRepository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found with id: " + id
            );
        }

        userRepository.deleteById(id);
    }

    public UserResponse registerUser(RegisterRequest request) {

    if (userRepository.findByEmail(request.email()).isPresent()) {
        throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Email already exists"
        );
    }

    String hashedPassword = passwordEncoder.encode(request.password());

    User user = new User(
            request.name(),
            request.email(),
            hashedPassword
    );

    User savedUser = userRepository.save(user);

    return mapToResponse(savedUser);
}

    // Convert Entity to Response DTO
    private UserResponse mapToResponse(User user) {

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail()
        );
    }

    public UserResponse getCurrentUser(String email) {
    User user = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "User not found"
                    )
            );

    return mapToResponse(user);
}
}