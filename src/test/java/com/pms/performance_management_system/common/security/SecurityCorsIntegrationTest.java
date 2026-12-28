
package com.pms.performance_management_system.common.security;


import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityCorsIntegrationTest {

    private static final String TRUSTED_ORIGIN =
            "http://localhost:5173";

    private static final String UNTRUSTED_ORIGIN =
            "http://malicious.example";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldAllowPreflightRequestFromTrustedOrigin()
            throws Exception {

        MockHttpServletResponse response = mockMvc.perform(
                options("/api/v1/auth/login")
                        .header(
                                HttpHeaders.ORIGIN,
                                TRUSTED_ORIGIN
                        )
                        .header(
                                HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD,
                                "POST"
                        )
                        .header(
                                HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                                "Content-Type, Authorization"
                        )
        ).andReturn().getResponse();

        assertEquals(200, response.getStatus());

        assertEquals(
                TRUSTED_ORIGIN,
                response.getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN
                )
        );

        assertTrue(
                response.getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS
                ).contains("POST")
        );

        assertTrue(
                response.getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS
                ).toLowerCase().contains("content-type")
        );
    }

    @Test
    void shouldRejectPreflightRequestFromUntrustedOrigin()
            throws Exception {

        MockHttpServletResponse response = mockMvc.perform(
                options("/api/v1/auth/login")
                        .header(
                                HttpHeaders.ORIGIN,
                                UNTRUSTED_ORIGIN
                        )
                        .header(
                                HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD,
                                "POST"
                        )
        ).andReturn().getResponse();

        assertNull(
                response.getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN
                )
        );
    }

    @Test
    void shouldRejectDisallowedRequestMethod()
            throws Exception {

        MockHttpServletResponse response = mockMvc.perform(
                options("/api/v1/auth/login")
                        .header(
                                HttpHeaders.ORIGIN,
                                TRUSTED_ORIGIN
                        )
                        .header(
                                HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD,
                                "TRACE"
                        )
        ).andReturn().getResponse();

        assertNull(
                response.getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN
                )
        );
    }

    @Test
    void shouldRejectDisallowedRequestHeader()
            throws Exception {

        MockHttpServletResponse response = mockMvc.perform(
                options("/api/v1/auth/login")
                        .header(
                                HttpHeaders.ORIGIN,
                                TRUSTED_ORIGIN
                        )
                        .header(
                                HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD,
                                "POST"
                        )
                        .header(
                                HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                                "X-Unauthorized-Header"
                        )
        ).andReturn().getResponse();

        assertNull(
                response.getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN
                )
        );
    }
}
