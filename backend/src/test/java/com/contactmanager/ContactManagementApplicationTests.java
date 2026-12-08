package com.contactmanager;

import static org.assertj.core.api.Assertions.assertThat;

import com.contactmanager.config.RequestLoggingFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

/** Smoke test: the whole Spring context (JPA, filters, ...) starts against the in-memory test database. */
@SpringBootTest
@ActiveProfiles("test")
class ContactManagementApplicationTests {

    @Autowired
    private ApplicationContext context;

    @Test
    void contextLoads() {
        assertThat(context).isNotNull();
        assertThat(context.getBean(RequestLoggingFilter.class)).isNotNull();
    }
}
