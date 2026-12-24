package com.rhconnect.controller;

import com.rhconnect.config.SecurityConfig;
import com.rhconnect.dto.response.ApplicationResponse;
import com.rhconnect.repository.UserRepository;
import com.rhconnect.security.RateLimitingService;
import com.rhconnect.service.AdminApplicationService;
import com.rhconnect.service.ApplicationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Intégrité (contrat qualité, seuil ferme 3/3) : les trois routes qui changent le statut
 * d'une candidature refusent les appelants non autorisés, avec la vraie configuration de sécurité.
 * La route force-status est servie par AdminApplicationController depuis la séparation des services admin.
 */
@WebMvcTest({ApplicationController.class, AdminApplicationController.class})
@Import(SecurityConfig.class)
class ApplicationStatusRoutesSecurityTest {

    @Autowired private MockMvc mvc;
    @MockBean private ApplicationService applicationService;
    @MockBean private AdminApplicationService adminApplicationService;
    @MockBean private UserRepository userRepository;
    @MockBean private RateLimitingService rateLimitingService;
    /** Exigé par @EnableMongoAuditing sur la classe principale ; aucune base n'est utilisée ici. */
    @MockBean(name = "mongoMappingContext") private MongoMappingContext mongoMappingContext;

    static Stream<Arguments> statusRoutes() {
        return Stream.of(
                Arguments.of(HttpMethod.PATCH, "/api/applications/a1/status"),
                Arguments.of(HttpMethod.PUT, "/api/applications/a1"),
                Arguments.of(HttpMethod.PATCH, "/api/applications/admin/a1/force-status"));
    }

    private static MockHttpServletRequestBuilder changeStatus(HttpMethod method, String url) {
        return request(method, url).contentType(MediaType.APPLICATION_JSON)
                .content("{\"statut\":\"ACCEPTE\"}");
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("statusRoutes")
    void candidate_is_forbidden(HttpMethod method, String url) throws Exception {
        mvc.perform(changeStatus(method, url).with(user("u1").roles("CANDIDATE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(applicationService, adminApplicationService);
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("statusRoutes")
    void anonymous_is_unauthorized(HttpMethod method, String url) throws Exception {
        mvc.perform(changeStatus(method, url)).andExpect(status().isUnauthorized());

        verifyNoInteractions(applicationService, adminApplicationService);
    }

    /** Forcer un statut contourne les règles de transition : l'entreprise n'y a pas droit. */
    @Test
    void company_cannot_force_a_status() throws Exception {
        mvc.perform(changeStatus(HttpMethod.PATCH, "/api/applications/admin/a1/force-status")
                        .with(user("u2").roles("COMPANY")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(applicationService, adminApplicationService);
    }

    /** Contre-épreuve : les refus ci-dessus viennent bien du rôle, pas d'une requête invalide. */
    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("statusRoutes")
    void admin_is_allowed(HttpMethod method, String url) throws Exception {
        when(applicationService.updateApplicationStatus(eq("a1"), any())).thenReturn(new ApplicationResponse());

        mvc.perform(changeStatus(method, url).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
    }
}
