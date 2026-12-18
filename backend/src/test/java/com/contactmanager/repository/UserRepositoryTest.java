package com.contactmanager.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.contactmanager.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void findsUsersByEmailOrPhone() {
        userRepository.save(new User("Ali", "Khan", "ali@example.com", null, "hash"));
        userRepository.save(new User("Sara", "Ahmed", null, "+923001234567", "hash"));

        assertThat(userRepository.findByEmail("ali@example.com")).isPresent();
        assertThat(userRepository.findByEmail("nobody@example.com")).isEmpty();
        assertThat(userRepository.findByPhone("+923001234567").orElseThrow().getFirstName()).isEqualTo("Sara");
        assertThat(userRepository.existsByEmail("ali@example.com")).isTrue();
        assertThat(userRepository.existsByPhone("+923009999999")).isFalse();
    }

    @Test
    void createdAtIsFilledOnInsert() {
        User saved = userRepository.saveAndFlush(new User("Ali", "Khan", "ali@example.com", null, "hash"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void severalUsersMayRegisterWithoutAnEmailAddress() {
        userRepository.save(new User("A", "One", null, "+923000000001", "hash"));
        userRepository.save(new User("B", "Two", null, "+923000000002", "hash"));
        userRepository.flush();

        assertThat(userRepository.count()).isEqualTo(2);
    }

    @Test
    void requiresAtLeastOneLoginIdentifier() {
        User unidentified = new User("Ali", "Khan", null, null, "hash");

        assertThatThrownBy(() -> userRepository.saveAndFlush(unidentified))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void duplicateEmailIsRejectedByTheDatabase() {
        userRepository.saveAndFlush(new User("Ali", "Khan", "ali@example.com", null, "hash"));
        User duplicate = new User("Other", "Person", "ali@example.com", null, "hash");

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
