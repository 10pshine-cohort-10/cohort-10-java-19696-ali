package com.contactmanager.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.contactmanager.dto.ChangePasswordRequest;
import com.contactmanager.dto.UserResponse;
import com.contactmanager.entity.User;
import com.contactmanager.exception.BadRequestException;
import com.contactmanager.exception.ResourceNotFoundException;
import com.contactmanager.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @InjectMocks
    private UserService userService;

    private final User user = new User("Ali", "Khan", "ali@example.com", null, "old-hash");

    @Test
    void profileContainsTheUsersDetails() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        UserResponse profile = userService.getProfile(1L);

        assertThat(profile.firstName()).isEqualTo("Ali");
        assertThat(profile.email()).isEqualTo("ali@example.com");
        assertThat(profile.phone()).isNull();
    }

    @Test
    void unknownUserIsReportedAsNotFound() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getProfile(9L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void changePasswordStoresTheNewHash() {
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("OldPassw0rd", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("NewPassw0rd", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("NewPassw0rd")).thenReturn("new-hash");

        userService.changePassword(1L, new ChangePasswordRequest("OldPassw0rd", "NewPassw0rd"));

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        verify(userRepository).save(user);
    }

    @Test
    void changePasswordRejectsAWrongCurrentPassword() {
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "old-hash")).thenReturn(false);

        assertThatThrownBy(() -> userService.changePassword(1L, new ChangePasswordRequest("wrong", "NewPassw0rd")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Current password is incorrect");
        assertThat(user.getPasswordHash()).isEqualTo("old-hash");
        verify(userRepository, never()).save(user);
    }

    @Test
    void changePasswordRejectsReusingTheCurrentPassword() {
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("SamePassw0rd", "old-hash")).thenReturn(true);

        assertThatThrownBy(() -> userService.changePassword(1L, new ChangePasswordRequest("SamePassw0rd", "SamePassw0rd")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("different");
        verify(userRepository, never()).save(user);
    }
}
