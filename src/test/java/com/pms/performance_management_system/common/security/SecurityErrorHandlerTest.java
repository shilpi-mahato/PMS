
package com.pms.performance_management_system.common.security;

import com.pms.performance_management_system.common.exception_handling.ApiError;
import org.springframework.security.access.AccessDeniedException;
import jakarta.servlet.ServletException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;

import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

class SecurityErrorHandlerTest {

    private SecurityErrorHandler handler;
    private JsonMapper jsonMapper;

    @BeforeEach
    void setUp() {
        jsonMapper = JsonMapper.builder().build();
        handler = new SecurityErrorHandler(jsonMapper);
    }

    @Test
    void shouldReturnJson401WhenAuthenticationIsRequired()
            throws IOException, ServletException {

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        handler.commence(
                request,
                response,
                new BadCredentialsException("Invalid credentials")
        );

        // Verify HTTP status.
        assertEquals(
                HttpStatus.UNAUTHORIZED.value(),
                response.getStatus()
        );

        // Verify JSON media type without comparing charset parameters.
        MediaType actualContentType =
                MediaType.parseMediaType(response.getContentType());

        assertEquals("application", actualContentType.getType());
        assertEquals("json", actualContentType.getSubtype());

        // Verify UTF-8 encoding.
        assertEquals(
                StandardCharsets.UTF_8.name(),
                response.getCharacterEncoding()
        );

        // Verify authentication responses are not cached.
        assertEquals(
                "no-store",
                response.getHeader("Cache-Control")
        );

        // Deserialize and verify the JSON error response.
        ApiError error = jsonMapper.readValue(
                response.getContentAsByteArray(),
                ApiError.class
        );

        assertNotNull(error.timestamp());
        assertEquals(401, error.status());
        assertEquals("UNAUTHORIZED", error.code());
        assertEquals("Authentication required", error.message());
        assertNotNull(error.fieldErrors());
        assertTrue(error.fieldErrors().isEmpty());
    }
    @Test
    void shouldReturnJson403WhenAccessIsDenied()
            throws IOException, ServletException {

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        handler.handle(
                request,
                response,
                new AccessDeniedException("Internal access-denied details")
        );

        // Verify HTTP status.
        assertEquals(
                HttpStatus.FORBIDDEN.value(),
                response.getStatus()
        );

        // Verify JSON media type.
        MediaType actualContentType =
                MediaType.parseMediaType(response.getContentType());

        assertEquals("application", actualContentType.getType());
        assertEquals("json", actualContentType.getSubtype());

        // Verify UTF-8 encoding.
        assertEquals(
                StandardCharsets.UTF_8.name(),
                response.getCharacterEncoding()
        );

        // Verify response is not cached.
        assertEquals(
                "no-store",
                response.getHeader("Cache-Control")
        );

        // Verify JSON error structure.
        ApiError error = jsonMapper.readValue(
                response.getContentAsByteArray(),
                ApiError.class
        );

        assertNotNull(error.timestamp());
        assertEquals(403, error.status());
        assertEquals("FORBIDDEN", error.code());
        assertEquals("Access denied", error.message());
        assertNotNull(error.fieldErrors());
        assertTrue(error.fieldErrors().isEmpty());

        // Internal exception details must not leak.
        assertFalse(
                error.message().contains("Internal access-denied details")
        );
    }
}
