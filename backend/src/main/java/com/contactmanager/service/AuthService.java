package com.contactmanager.service;

import com.contactmanager.dto.AuthResponse;
import com.contactmanager.dto.LoginRequest;
import com.contactmanager.dto.RegisterRequest;
import com.contactmanager.dto.UserResponse;
import com.contactmanager.entity.User;
import com.contactmanager.exception.BadRequestException;
import com.contactmanager.exception.DuplicateResourceException;
import com.contactmanager.exception.InvalidCredentialsException;
import com.contactmanager.repository.UserRepository;
import com.contactmanager.security.JwtService;
import com.contactmanager.util.Identifiers;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.annotation.Transactional;

/** Self-registration and login. Registering also signs the user in, so the UI can go straight into the application. */
@Service
public class AuthService {

    private static final Logger audit = LoggerFactory.getLogger("AUDIT");
    private static final String TOKEN_TYPE = "Bearer";
    private static final String DUMMY_BCRYPT_HASH =
            "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = Identifiers.normalizeEmail(request.email());
        String phone = Identifiers.normalizePhone(request.phone());

        if (email == null && phone == null) {
            throw new BadRequestException("Provide an email address or a phone number to register");
        }
        if (email != null && userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("An account is already registered with these details");
        }
        if (phone != null && userRepository.existsByPhone(phone)) {
            throw new DuplicateResourceException("An account is already registered with these details");
        }

        User user = new User(request.firstName().trim(), request.lastName().trim(), email, phone,
                passwordEncoder.encode(request.password()));
        User saved = userRepository.save(user);
        runAfterCommit(() -> audit.info("event=USER_REGISTERED userId={}", saved.getId()));
        return toAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String identifier = request.identifier().trim();
        Optional<User> candidate = findByIdentifier(identifier);
        User user = candidate
                .filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
                .orElse(null);
        if (user == null) {
            if (candidate.isEmpty()) {
                passwordEncoder.matches(request.password(), DUMMY_BCRYPT_HASH);
            }
            audit.warn("event=LOGIN_FAILED identifier={}", Identifiers.mask(identifier));
            throw new InvalidCredentialsException();
        }
        runAfterCommit(() -> audit.info("event=LOGIN_SUCCEEDED userId={}", user.getId()));
        return toAuthResponse(user);
    }

    private Optional<User> findByIdentifier(String identifier) {
        if (Identifiers.looksLikeEmail(identifier)) {
            String email = Identifiers.normalizeEmail(identifier);
            return email == null ? Optional.empty() : userRepository.findByEmail(email);
        }
        String phone = Identifiers.normalizePhone(identifier);
        return phone == null ? Optional.empty() : userRepository.findByPhone(phone);
    }

    private AuthResponse toAuthResponse(User user) {
        return new AuthResponse(jwtService.generateToken(user), TOKEN_TYPE,
                jwtService.getExpirationSeconds(), UserResponse.from(user));
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
