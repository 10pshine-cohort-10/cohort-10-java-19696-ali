package com.contactmanager.security;

import com.contactmanager.entity.User;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** The authenticated user as seen by Spring Security and by controllers ({@code @AuthenticationPrincipal}). */
public class UserPrincipal implements UserDetails {

    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String username;
    private final String passwordHash;
    private final String securityKey;

    public UserPrincipal(Long id, String username, String passwordHash, String securityKey) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.securityKey = securityKey;
    }

    public static UserPrincipal from(User user) {
        String username = user.getEmail() != null ? user.getEmail() : user.getPhone();
        return new UserPrincipal(user.getId(), username, user.getPasswordHash(), user.getSecurityKey());
    }

    public Long getId() {
        return id;
    }

    public String getSecurityKey() {
        return securityKey;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
