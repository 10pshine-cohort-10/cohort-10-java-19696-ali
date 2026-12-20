package com.contactmanager.exception;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.ServletWebRequest;

class GlobalExceptionHandlerTest {

    @RestController
    static class FailingController {

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("secret internal details");
        }

        @GetMapping("/conflict")
        String conflict() {
            throw new DataIntegrityViolationException("duplicate key value (ali@example.com)");
        }
    }

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new FailingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void unexpectedErrorsReturnAGenericMessageWithoutLeakingDetails() throws Exception {
        mockMvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred. Please try again later."))
                .andExpect(content().string(not(containsString("secret internal details"))));
    }

    @Test
    void dataIntegrityViolationsBecomeConflictsWithoutLeakingData() throws Exception {
        Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            mockMvc.perform(get("/conflict"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("The request conflicts with existing data"))
                    .andExpect(content().string(not(containsString("ali@example.com"))));

            Assertions.assertEquals(1, appender.list.size());
            Assertions.assertEquals(Level.WARN, appender.list.get(0).getLevel());
            Assertions.assertTrue(appender.list.get(0).getFormattedMessage()
                    .contains("Data integrity violation on /conflict"));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void wrongHttpMethodReturns405InTheSameFormat() throws Exception {
        mockMvc.perform(post("/boom"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("Method Not Allowed"))
                .andExpect(jsonPath("$.path").value("/boom"));
    }

    @Test
    void serverErrorsAreLoggedAtErrorWithTheException() {
        Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            new GlobalExceptionHandler().handleExceptionInternal(
                    new IllegalStateException("database unavailable"),
                    null,
                    new HttpHeaders(),
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    new ServletWebRequest(new MockHttpServletRequest("GET", "/broken")));

            Assertions.assertEquals(1, appender.list.size());
            Assertions.assertEquals(Level.ERROR, appender.list.get(0).getLevel());
            Assertions.assertNotNull(appender.list.get(0).getThrowableProxy());
            Assertions.assertTrue(appender.list.get(0).getFormattedMessage().contains("path=/broken"));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void clientErrorsRemainWarningsWithoutAnExceptionStackTrace() {
        Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            new GlobalExceptionHandler().handleExceptionInternal(
                    new IllegalArgumentException("invalid request"),
                    null,
                    new HttpHeaders(),
                    HttpStatus.BAD_REQUEST,
                    new ServletWebRequest(new MockHttpServletRequest("GET", "/invalid")));

            Assertions.assertEquals(1, appender.list.size());
            Assertions.assertEquals(Level.WARN, appender.list.get(0).getLevel());
            Assertions.assertNull(appender.list.get(0).getThrowableProxy());
            Assertions.assertTrue(appender.list.get(0).getFormattedMessage().contains("path=/invalid"));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
