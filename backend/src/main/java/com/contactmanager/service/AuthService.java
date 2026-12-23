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
import org.springframework.transaction.annotation.Transactional;

/** Self-registration and login. Registering also signs the user in, so the UI can go straight into the application. */
@Service
public class AuthService {

    private static final Logger audit = LoggerFactory.getLogger("AUDIT");
    private static final String TOKEN_TYPE = "Bearer";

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
            throw new DuplicateResourceException("An account with this email address already exists");
        }
        if (phone != null && userRepository.existsByPhone(phone)) {
            throw new DuplicateResourceException("An account with this phone number already exists");
        }

        User user = new User(request.firstName().trim(), request.lastName().trim(), email, phone,
                passwordEncoder.encode(request.password()));
        User saved = userRepository.save(user);
        audit.info("event=USER_REGISTERED userId={}", saved.getId());
        return toAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String identifier = request.identifier().trim();
        User user = findByIdentifier(identifier)
                .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
                .orElseThrow(() -> {
                    audit.warn("event=LOGIN_FAILED identifier={}", Identifiers.mask(identifier));
                    return new InvalidCredentialsException();
                });
        audit.info("event=LOGIN_SUCCEEDED userId={}", user.getId());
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
        return new AuthResponse(jwtService.generateToken(user.getId()), TOKEN_TYPE,
                jwtService.getExpirationSeconds(), UserResponse.from(user));
    }
}
