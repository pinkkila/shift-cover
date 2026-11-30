package com.pinkkila.backend.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestIdFilterTests {

    private final RequestIdFilter filter = new RequestIdFilter();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    // The MDC is per thread and all tests run on the same one: one failing test mustn't break the others.
    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    static Stream<String> validIds() {
        return Stream.of("3f2a9c1e-7b4d-4e8a-9f60-2c5d8e1a4b7f", "abc-123", "a".repeat(64));
    }

    @ParameterizedTest
    @MethodSource("validIds")
    void reusesAndEchoesAValidId(String incoming) throws Exception {
        request.addHeader(RequestIdFilter.HEADER, incoming);

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(RequestIdFilter.HEADER)).isEqualTo(incoming);
    }

    static Stream<String> invalidIds() {
        return Stream.of("", "abc\n", "abc\r\n2026-11-30 INFO forged log line", "a".repeat(65));
    }

    @ParameterizedTest
    @MethodSource("invalidIds")
    void replacesAnInvalidIdWithAGeneratedUuid(String incoming) throws Exception {
        request.addHeader(RequestIdFilter.HEADER, incoming);

        filter.doFilter(request, response, new MockFilterChain());

        String requestId = response.getHeader(RequestIdFilter.HEADER);
        assertThat(requestId).isNotEqualTo(incoming);
        assertThat(UUID.fromString(requestId)).hasToString(requestId);
    }

    @Test
    void generatesAUuidWhenTheHeaderIsMissing() throws Exception {
        filter.doFilter(request, response, new MockFilterChain());

        String requestId = response.getHeader(RequestIdFilter.HEADER);
        assertThat(UUID.fromString(requestId)).hasToString(requestId);
    }

    @Test
    void theMdcHoldsTheReturnedIdWhileTheChainRunsAndIsClearedAfterwards() throws Exception {
        // An invalid ID, so the test also shows that the raw header value never reaches the logs.
        request.addHeader(RequestIdFilter.HEADER, "abc\nforged");
        AtomicReference<String> idInChain = new AtomicReference<>();
        FilterChain chain = (req, res) -> idInChain.set(MDC.get(RequestIdFilter.MDC_KEY));

        filter.doFilter(request, response, chain);

        assertThat(idInChain.get()).isNotNull().isEqualTo(response.getHeader(RequestIdFilter.HEADER));
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void theMdcIsClearedEvenWhenTheChainThrows() {
        AtomicReference<String> idInChain = new AtomicReference<>();
        FilterChain chain = (req, res) -> {
            idInChain.set(MDC.get(RequestIdFilter.MDC_KEY));
            throw new ServletException("failure in the chain");
        };

        assertThatThrownBy(() -> filter.doFilter(request, response, chain))
                .isInstanceOf(ServletException.class)
                .hasMessage("failure in the chain");

        assertThat(idInChain.get()).isNotNull();
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }

}
