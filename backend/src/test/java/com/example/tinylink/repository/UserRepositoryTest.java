package com.example.tinylink.repository;

import com.example.tinylink.entity.UserEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Should save and find user by email")
    void findByEmail_shouldReturnUser_whenEmailExists() {
        UserEntity user = createUser("user@example.com");
        userRepository.saveAndFlush(user);

        Optional<UserEntity> result = userRepository.findByEmail("user@example.com");

        assertTrue(result.isPresent());
        assertEquals("user@example.com", result.get().getEmail());
        assertEquals("Test User", result.get().getName());
        assertNotNull(result.get().getCreatedAt());
    }

    @Test
    @DisplayName("Should return empty when email does not exist")
    void findByEmail_shouldReturnEmpty_whenEmailDoesNotExist() {
        assertTrue(userRepository.findByEmail("missing@example.com").isEmpty());
    }

    @Test
    @DisplayName("Should check whether an email exists")
    void existsByEmail_shouldReturnCorrectResult() {
        userRepository.saveAndFlush(createUser("exists@example.com"));

        assertTrue(userRepository.existsByEmail("exists@example.com"));
        assertFalse(userRepository.existsByEmail("missing@example.com"));
    }

    @Test
    @DisplayName("Should reject duplicate email because email is unique")
    void save_shouldFail_whenEmailIsDuplicated() {
        userRepository.saveAndFlush(createUser("duplicate@example.com"));

        UserEntity duplicate = createUser("duplicate@example.com");

        assertThrows(RuntimeException.class, () -> {
            userRepository.saveAndFlush(duplicate);
        });
    }

    private UserEntity createUser(String email) {
        UserEntity user = new UserEntity();
        user.setName("Test User");
        user.setEmail(email);
        user.setPassword("test-password");
        user.setProvider("LOCAL");
        user.setProviderId("test-provider-id");
        return user;
    }
}
