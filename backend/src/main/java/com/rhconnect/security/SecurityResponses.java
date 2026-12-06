package com.rhconnect.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Réponses d'erreur JSON émises par les filtres (hors contrôleurs). */
public final class SecurityResponses {

    private SecurityResponses() {
    }

    public static void unauthorized(HttpServletResponse response) throws IOException {
        write(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentification requise ou session expirée", "UNAUTHORIZED");
    }

    public static void forbidden(HttpServletResponse response) throws IOException {
        write(response, HttpServletResponse.SC_FORBIDDEN, "Accès refusé", "FORBIDDEN");
    }

    public static void write(HttpServletResponse response, int status, String message, String code) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"success\":false,\"message\":\"" + message
                + "\",\"data\":null,\"errors\":[\"Code : " + code + " - " + message + "\"]}");
    }
}
