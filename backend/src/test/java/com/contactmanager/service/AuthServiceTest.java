package com.contactmanager.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.contactmanager.dto.AuthResponse;
import com.contactmanager.dto.LoginRequest;
import com.contactmanager.dto.RegisterRequest;
import com.contactmanager.entity.User;
import com.contactmanager.exception.BadRequestException;
import com.contactmanager.exception.DuplicateResourceException;
import com.contactmanager.exception.InvalidCredentialsException;
import com.contactmanager.repository.UserRepository;
import com.contactmanager.security.JwtService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @InjectMocks
    private AuthService authService;

    @Test
    void registerWithEmailNormalisesValuesHashesPasswordAndReturnsToken() {
        RegisterRequest request = new RegisterRequest(" Ali ", "Khan ", "  Ali@Example.COM ", null, "Passw0rd!");
        when(userRepository.existsByEmail("ali@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Passw0rd!")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(7200L);

        AuthResponse response = authService.register(request);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getFirstName()).isEqualTo("Ali");
        assertThat(saved.getValue().getLastName()).isEqualTo("Khan");
        assertThat(saved.getValue().getEmail()).isEqualTo("ali@example.com");
        assertThat(saved.getValue().getPhone()).isNull();
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed");
        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(7200L);
        assertThat(response.user().email()).isEqualTo("ali@example.com");
    }

    @Test
    void registerWithPhoneOnlyStripsFormatting() {
        RegisterRequest request = new RegisterRequest("Sara", "Ahmed", null, "0300-123 4567", "Passw0rd!");
        when(userRepository.existsByPhone("03001234567")).thenReturn(false);
        when(passwordEncoder.encode("Passw0rd!")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token");

        authService.register(request);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getPhone()).isEqualTo("03001234567");
        assertThat(saved.getValue().getEmail()).isNull();
    }

    @Test
    void registerWithoutEmailAndPhoneIsRejected() {
        RegisterRequest request = new RegisterRequest("Ali", "Khan", "  ", "", "Passw0rd!");

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("email address or a phone number");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerWithTakenEmailIsRejected() {
        RegisterRequest request = new RegisterRequest("Ali", "Khan", "ali@example.com", null, "Passw0rd!");
        when(userRepository.existsByEmail("ali@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already registered");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerWithTakenPhoneIsRejected() {
        RegisterRequest request = new RegisterRequest("Ali", "Khan", null, "+923001234567", "Passw0rd!");
        when(userRepository.existsByPhone("+923001234567")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already registered");
    }

    @Test
    void loginWithEmailReturnsToken() {
        User user = new User("Ali", "Khan", "ali@example.com", null, "hashed");
        when(userRepository.findByEmail("ali@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Passw0rd!", "hashed")).thenReturn(true);
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token");

        AuthResponse response = authService.login(new LoginRequest("  ALI@example.com ", "Passw0rd!"));

        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.user().firstName()).isEqualTo("Ali");
    }

    @Test
    void loginSuccessIsAuditedOnlyAfterCommit() {
        User user = new User("Ali", "Khan", "ali@example.com", null, "hashed");
        when(userRepository.findByEmail("ali@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Passw0rd!", "hashed")).thenReturn(true);
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token");
        Logger audit = (Logger) LoggerFactory.getLogger("AUDIT");
        ListAppender<ILoggingEvent> events = new ListAppender<>();
        events.start();
        audit.addAppender(events);
        TransactionSynchronizationManager.initSynchronization();
        try {
            authService.login(new LoginRequest("ali@example.com", "Passw0rd!"));
            assertThat(events.list).isEmpty();

            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            assertThat(events.list).extracting(ILoggingEvent::getMessage)
                    .containsExactly("event=LOGIN_SUCCEEDED userId={}");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            audit.detachAppender(events);
        }
    }

    @Test
    void loginWithPhoneIgnoresFormatting() {
        User user = new User("Sara", "Ahmed", null, "+923001234567", "hashed");
        when(userRepository.findByPhone("+923001234567")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Passw0rd!", "hashed")).thenReturn(true);
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token");

        AuthResponse response = authService.login(new LoginRequest("+92 300 123-4567", "Passw0rd!"));

        assertThat(response.user().phone()).isEqualTo("+923001234567");
    }

    @Test
    void loginWithWrongPasswordFailsWithoutIssuingToken() {
        User user = new User("Ali", "Khan", "ali@example.com", null, "hashed");
        when(userRepository.findByEmail("ali@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("ali@example.com", "wrong")))
                .isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(jwtService);
    }

    @Test
    void loginForUnknownAccountGivesTheSameError() {
        when(userRepository.findByEmail("ghost@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.matches(eq("whatever1"), any())).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("ghost@example.com", "whatever1")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage(new InvalidCredentialsException().getMessage());
        verify(passwordEncoder).matches(eq("whatever1"), any());
        verifyNoInteractions(jwtService);
    }
}
