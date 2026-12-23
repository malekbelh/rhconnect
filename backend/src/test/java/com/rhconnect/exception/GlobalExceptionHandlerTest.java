package com.rhconnect.exception;

import com.rhconnect.dto.response.ApiResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de non-régression pour GlobalExceptionHandler (tâche C1).
 *
 * Contexte (v0-baseline) :
 * - GET /api/company/contacts n'existait pas dans le backend.
 * - GlobalExceptionHandler ne gérait pas NoResourceFoundException : la requête
 *   tombait dans handleGenericException (Exception.class) et renvoyait HTTP 500
 *   au lieu de HTTP 404, exposant même le message d'erreur interne.
 */
class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        // Standalone MockMvc : pas besoin de MongoDB ni de Redis pour valider le contrat HTTP.
        mockMvc = MockMvcBuilders.standaloneSetup(new DummyErrorController())
                .setControllerAdvice(handler)
                .build();
    }

    @Test
    void unknown_company_contacts_route_returns_404_instead_of_500() {
        NoResourceFoundException ex = new NoResourceFoundException(HttpMethod.GET, "api/company/contacts");

        ResponseEntity<ApiResponse<Void>> response = handler.handleNoResource(ex);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isSuccess());
        assertEquals("Ressource introuvable", response.getBody().getMessage());
    }

    @Test
    void no_resource_found_is_serialized_as_http_404_json() throws Exception {
        mockMvc.perform(get("/test/company-contacts"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Ressource introuvable"));
    }

    @Test
    void unexpected_exception_returns_500_without_leaking_internal_details() throws Exception {
        mockMvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Erreur interne du serveur"));
    }

    /** Contrôleur minimal servant uniquement à déclencher les exceptions via MockMvc. */
    @RestController
    static class DummyErrorController {

        @GetMapping("/test/company-contacts")
        void missingResource() throws NoResourceFoundException {
            throw new NoResourceFoundException(HttpMethod.GET, "api/company/contacts");
        }

        @GetMapping("/test/boom")
        void boom() {
            throw new RuntimeException("secret-internal-detail");
        }
    }
}
