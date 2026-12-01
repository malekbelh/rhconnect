package com.rhconnect.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;

/**
 * Filtre HTTP qui applique le rate limiting sur les endpoints critiques.
 * Retourne 429 Too Many Requests si dépassé.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RateLimitingFilter extends OncePerRequestFilter {

    private final RateLimitingService rateLimitingService;

    @Value("${rhconnect.security.trust-forwarded-headers:false}")
    private boolean trustForwardedHeaders;

    // Endpoints soumis au rate limiting
    private static final Map<String, String> RATE_LIMITED_ENDPOINTS = new HashMap<>();

    static {
        RATE_LIMITED_ENDPOINTS.put("/api/auth/login", "login");
        RATE_LIMITED_ENDPOINTS.put("/api/auth/register", "register");
        RATE_LIMITED_ENDPOINTS.put("/api/auth/forgot-password", "password_reset");
        RATE_LIMITED_ENDPOINTS.put("/api/auth/reset-password", "password_reset_confirm");
        RATE_LIMITED_ENDPOINTS.put("/api/verifications/upload-piece", "upload");
        RATE_LIMITED_ENDPOINTS.put("/api/verifications/company/upload-piece", "upload");
        RATE_LIMITED_ENDPOINTS.put("/api/candidates/me/cv", "upload");
        RATE_LIMITED_ENDPOINTS.put("/api/candidates/me/photo", "upload");
        RATE_LIMITED_ENDPOINTS.put("/api/companies/me/logo", "upload");
        RATE_LIMITED_ENDPOINTS.put("/api/ai", "ai");
        RATE_LIMITED_ENDPOINTS.put("/api/auth/refresh-token", "api_general");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, 
                                    HttpServletResponse response, 
                                    FilterChain filterChain) throws ServletException, IOException {
        
        String path = request.getServletPath();
        String endpoint = null;

        // Trouver l'endpoint correspondant
        for (Map.Entry<String, String> entry : RATE_LIMITED_ENDPOINTS.entrySet()) {
            boolean isDownload = "upload".equals(entry.getValue()) && "GET".equals(request.getMethod());
            if (path.startsWith(entry.getKey()) && !isDownload) {
                endpoint = entry.getValue();
                break;
            }
        }

        // Si c'est un endpoint rate-limited, vérifier le rate limit
        if (endpoint != null) {
            String identifier = getIdentifier(request);
            
            if (!rateLimitingService.isAllowed(identifier, endpoint)) {
                // Rate limit dépassé
                long remainingTokens = rateLimitingService.getRemainingTokens(identifier, endpoint);
                
                response.setHeader("Retry-After", "60");
                response.setHeader("X-RateLimit-Remaining", String.valueOf(remainingTokens));
                SecurityResponses.write(response, HttpStatus.TOO_MANY_REQUESTS.value(),
                        "Trop de requêtes. Veuillez réessayer plus tard.", "RATE_LIMIT_EXCEEDED");
                
                log.warn("Rate limit triggered - IP: {}, Endpoint: {}, User: {}", 
                    request.getRemoteAddr(), endpoint, identifier);
                return;
            }

            // Ajouter les headers de rate limit
            long remaining = rateLimitingService.getRemainingTokens(identifier, endpoint);
            response.setHeader("X-RateLimit-Remaining", String.valueOf(remaining));
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Identifie l'appelant par son adresse IP.
     * Aucun en-tête fourni par le client n'est pris en compte (il suffirait de le falsifier),
     * sauf X-Forwarded-For si l'application est explicitement déclarée derrière un proxy de confiance.
     */
    private String getIdentifier(HttpServletRequest request) {
        if (trustForwardedHeaders) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                // La dernière valeur est celle ajoutée par notre proxy ; les précédentes viennent du client.
                String[] hops = forwarded.split(",");
                return "ip:" + hops[hops.length - 1].trim();
            }
        }
        return "ip:" + request.getRemoteAddr();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        if ("OPTIONS".equals(request.getMethod())) {
            return true; // pré-requêtes CORS
        }
        // Ne pas filtrer les requêtes static/health check
        String path = request.getServletPath();
        return path.startsWith("/swagger-ui") || 
               path.startsWith("/v3/api-docs") ||
               path.startsWith("/actuator/health") ||
               path.startsWith("/static");
    }
}
