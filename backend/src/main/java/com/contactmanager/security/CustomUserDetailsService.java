package com.contactmanager.security;

import com.contactmanager.entity.User;
import com.contactmanager.repository.UserRepository;
import com.contactmanager.util.Identifiers;
import java.util.Optional;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** Looks a user up by the email address or phone number they registered with. */
    @Override
    public UserDetails loadUserByUsername(String identifier) {
        return findByIdentifier(identifier)
                .map(UserPrincipal::from)
                .orElseThrow(() -> new UsernameNotFoundException("No account matches the given identifier"));
    }

    /** Used by the JWT filter: tokens carry the user id. */
    public UserPrincipal loadUserById(Long id) {
        return userRepository.findById(id)
                .map(UserPrincipal::from)
                .orElseThrow(() -> new UsernameNotFoundException("No account with id " + id));
    }

    private Optional<User> findByIdentifier(String identifier) {
        if (Identifiers.looksLikeEmail(identifier)) {
            String email = Identifiers.normalizeEmail(identifier);
            return email == null ? Optional.empty() : userRepository.findByEmail(email);
        }
        String phone = Identifiers.normalizePhone(identifier);
        return phone == null ? Optional.empty() : userRepository.findByPhone(phone);
    }
}
