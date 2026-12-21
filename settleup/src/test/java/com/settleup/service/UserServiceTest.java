package com.settleup.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.dto.RegisterRequest;
import com.settleup.dto.UserRequest;
import com.settleup.dto.UserResponse;
import com.settleup.entity.User;
import com.settleup.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    void registerUser_newEmail_shouldEncodePasswordAndSave() {
        RegisterRequest req = new RegisterRequest("Alice", "alice@test.com", "Secret123!");
        when(userRepository.findByEmail("alice@test.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Secret123!")).thenReturn("$2a$encoded");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        UserResponse res = userService.registerUser(req);

        assertEquals(1L, res.id());
        assertEquals("Alice", res.name());
        assertEquals("alice@test.com", res.email());
        verify(passwordEncoder).encode("Secret123!");
    }

    @Test
    void registerUser_duplicateEmail_shouldThrowConflict() {
        RegisterRequest req = new RegisterRequest("Alice", "alice@test.com", "Secret123!");
        when(userRepository.findByEmail("alice@test.com"))
                .thenReturn(Optional.of(new User("Alice", "alice@test.com", "hash")));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> userService.registerUser(req));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void getCurrentUser_found_shouldReturnUserResponse() {
        User user = new User("Bob", "bob@test.com", "hash");
        user.setId(2L);
        when(userRepository.findByEmail("bob@test.com")).thenReturn(Optional.of(user));

        UserResponse res = userService.getCurrentUser("bob@test.com");
        assertEquals(2L, res.id());
        assertEquals("Bob", res.name());
    }

    @Test
    void getCurrentUser_notFound_shouldThrowNotFound() {
        when(userRepository.findByEmail("missing@test.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> userService.getCurrentUser("missing@test.com"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void updateUser_duplicateEmailOnOtherUser_shouldThrowConflict() {
        User target = new User("User1", "u1@test.com", "hash");
        target.setId(1L);
        User other = new User("User2", "u2@test.com", "hash");
        other.setId(2L);

        when(userRepository.findById(1L)).thenReturn(Optional.of(target));
        when(userRepository.findByEmail("u2@test.com")).thenReturn(Optional.of(other));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> userService.updateUser(1L, new UserRequest("User1", "u2@test.com")));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void deleteUser_missingId_shouldThrowNotFound() {
        when(userRepository.existsById(99L)).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> userService.deleteUser(99L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }
}
