package com.rhconnect.security;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Limitation de débit : blocage, routes concernées, et identification de l'appelant non falsifiable. */
@ExtendWith(MockitoExtension.class)
class RateLimitingFilterTest {

    @Mock private RateLimitingService rateLimitingService;
    private RateLimitingFilter filter;
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final MockFilterChain chain = new MockFilterChain();

    @BeforeEach
    void setUp() {
        filter = new RateLimitingFilter(rateLimitingService);
    }

    private static MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        request.setRemoteAddr("10.0.0.1");
        return request;
    }

    @Test
    void au_dela_de_la_limite_la_requete_est_bloquee_en_429() throws ServletException, IOException {
        when(rateLimitingService.isAllowed("ip:10.0.0.1", "login")).thenReturn(false);

        filter.doFilter(request("POST", "/api/auth/login"), response, chain);

        assertEquals(429, response.getStatus());
        assertEquals("60", response.getHeader("Retry-After"));
        assertTrue(response.getContentAsString().contains("RATE_LIMIT_EXCEEDED"));
        assertNull(chain.getRequest(), "la requête ne doit pas atteindre l'application");
    }

    @Test
    void sous_la_limite_la_requete_passe_et_indique_les_essais_restants() throws ServletException, IOException {
        when(rateLimitingService.isAllowed("ip:10.0.0.1", "login")).thenReturn(true);
        when(rateLimitingService.getRemainingTokens("ip:10.0.0.1", "login")).thenReturn(4L);

        filter.doFilter(request("POST", "/api/auth/login"), response, chain);

        assertEquals("4", response.getHeader("X-RateLimit-Remaining"));
        assertNotNull(chain.getRequest());
    }

    @Test
    void changer_x_forwarded_for_ne_contourne_pas_la_limite() throws ServletException, IOException {
        when(rateLimitingService.isAllowed(anyString(), eq("login"))).thenReturn(true);
        MockHttpServletRequest request = request("POST", "/api/auth/login");
        request.addHeader("X-Forwarded-For", "1.2.3.4");

        filter.doFilter(request, response, chain);

        verify(rateLimitingService).isAllowed("ip:10.0.0.1", "login");
    }

    @ParameterizedTest
    @CsvSource(value = {"'1.2.3.4, 41.226.0.9'|ip:41.226.0.9", "' '|ip:10.0.0.1", "|ip:10.0.0.1"}, delimiter = '|')
    void derriere_un_proxy_de_confiance_seule_la_derniere_adresse_compte(String entete, String attendu)
            throws ServletException, IOException {
        ReflectionTestUtils.setField(filter, "trustForwardedHeaders", true);
        when(rateLimitingService.isAllowed(anyString(), eq("login"))).thenReturn(true);
        MockHttpServletRequest request = request("POST", "/api/auth/login");
        if (entete != null) request.addHeader("X-Forwarded-For", entete);

        filter.doFilter(request, response, chain);

        verify(rateLimitingService).isAllowed(attendu, "login");
    }

    @ParameterizedTest
    @CsvSource({"GET,/api/candidates/me/cv", "GET,/api/offers", "OPTIONS,/api/auth/login", "GET,/swagger-ui/index.html",
            "GET,/v3/api-docs", "GET,/actuator/health", "GET,/static/logo.png"})
    void telechargements_pages_courantes_et_pre_requetes_ne_sont_pas_limites(String method, String path)
            throws ServletException, IOException {
        filter.doFilter(request(method, path), response, chain);

        assertNotNull(chain.getRequest());
        verifyNoInteractions(rateLimitingService);
    }

    @Test
    void l_envoi_d_un_cv_est_limite() throws ServletException, IOException {
        when(rateLimitingService.isAllowed("ip:10.0.0.1", "upload")).thenReturn(false);

        filter.doFilter(request("POST", "/api/candidates/me/cv"), response, chain);

        assertEquals(429, response.getStatus());
    }
}
