package com.contactmanager.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestLoggingFilterTest {

    @Test
    void logsChainFailureOnceAndRethrowsBeforeTheContainerSetsTheStatus() {
        Logger logger = (Logger) LoggerFactory.getLogger(RequestLoggingFilter.class);
        ListAppender<ILoggingEvent> events = new ListAppender<>();
        events.start();
        logger.addAppender(events);
        try {
            var request = new MockHttpServletRequest("GET", "/contacts");
            var response = new MockHttpServletResponse();
            var failure = new ServletException("Request processing failed");
            var filter = new RequestLoggingFilter();

            assertThatThrownBy(() -> filter.doFilter(request, response, (req, res) -> {
                assertThat(MDC.get("requestId")).isEqualTo(response.getHeader("X-Request-Id"));
                throw failure;
            })).isSameAs(failure);

            assertThat(events.list).singleElement().satisfies(event -> {
                assertThat(event.getLevel()).isEqualTo(Level.ERROR);
                assertThat(event.getFormattedMessage()).startsWith("GET /contacts failed");
                assertThat(event.getThrowableProxy().getClassName()).isEqualTo(ServletException.class.getName());
            });
            assertThat(response.getHeader("X-Request-Id")).isNotBlank();
            assertThat(MDC.get("requestId")).isNull();
        } finally {
            logger.detachAppender(events);
            events.stop();
        }
    }
}
