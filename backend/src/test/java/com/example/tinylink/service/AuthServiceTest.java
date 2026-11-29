package com.example.tinylink.service;

import com.example.tinylink.dto.auth.AuthResponse;
import com.example.tinylink.dto.auth.LoginRequest;
import com.example.tinylink.dto.auth.RegisterRequest;
import com.example.tinylink.entity.UserEntity;
import com.example.tinylink.repository.UserRepository;
import com.example.tinylink.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    private UserEntity savedUser;

    @BeforeEach
    void setUp() {
        savedUser = new UserEntity();
        ReflectionTestUtils.setField(savedUser, "id", 10L);
        savedUser.setName("Test User");
        savedUser.setEmail("test@example.com");
        savedUser.setPassword("$2a$encodedPassword");
        savedUser.setProvider("LOCAL");
    }

    @Test
    void register_shouldCreateUserAndReturnToken_whenDetailsAreValid() {
        RegisterRequest request =
                new RegisterRequest("Test User", " TEST@example.com ", "Password123");

        when(userRepository.existsByEmail("test@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123")).thenReturn("$2a$encodedPassword");
        when(userRepository.save(any(UserEntity.class))).thenReturn(savedUser);
        when(jwtService.generateToken(any())).thenReturn("jwt-token");

        AuthResponse response = authService.register(request);

        assertEquals("jwt-token", response.getToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals(10L, response.getUserId());
        assertEquals("Test User", response.getName());
        assertEquals("test@example.com", response.getEmail());

        verify(userRepository).existsByEmail("test@example.com");
        verify(passwordEncoder).encode("Password123");
        verify(userRepository).save(argThat(user ->
                user.getEmail().equals("test@example.com")
                        && user.getPassword().equals("$2a$encodedPassword")
                        && "LOCAL".equals(user.getProvider())));
        verify(jwtService).generateToken(any());
    }

    @Test
    void register_shouldRejectDuplicateEmail() {
        RegisterRequest request =
                new RegisterRequest("Test User", "test@example.com", "Password123");

        when(userRepository.existsByEmail("test@example.com")).thenReturn(true);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> authService.register(request));

        assertEquals("Email is already registered", exception.getMessage());
        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void login_shouldAuthenticateAndReturnToken_whenCredentialsAreValid() {
        LoginRequest request = new LoginRequest(" TEST@example.com ", "Password123");

        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(savedUser));
        when(jwtService.generateToken(any())).thenReturn("jwt-token");

        AuthResponse response = authService.login(request);

        assertEquals("jwt-token", response.getToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals(10L, response.getUserId());
        assertEquals("Test User", response.getName());
        assertEquals("test@example.com", response.getEmail());

        verify(authenticationManager).authenticate(
                argThat(authentication ->
                        "test@example.com".equals(authentication.getPrincipal())
                                && "Password123".equals(authentication.getCredentials())));
        verify(userRepository).findByEmail("test@example.com");
        verify(jwtService).generateToken(any());
    }

    @Test
    void login_shouldPropagateAuthenticationFailure_whenPasswordIsWrong() {
        LoginRequest request =
                new LoginRequest("test@example.com", "WrongPassword");

        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(request));

        verify(userRepository, never()).findByEmail(any());
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void login_shouldThrow_whenAuthenticatedUserCannotBeFoundInRepository() {
        LoginRequest request =
                new LoginRequest("test@example.com", "Password123");

        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> authService.login(request));

        verify(jwtService, never()).generateToken(any());
    }
}
