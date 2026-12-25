package com.rhconnect.security;

import com.rhconnect.model.User;
import com.rhconnect.model.enums.Role;
import com.rhconnect.repository.UserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Authentifie la requête à partir de l'access token.
 * Le compte est relu en base à chaque requête : un compte désactivé ou supprimé,
 * ou un rôle modifié, prend effet immédiatement sans attendre l'expiration du token.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        final String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        Claims claims = parseAccessToken(authHeader.substring(7));
        User user = claims != null ? userRepository.findById(claims.getSubject()).orElse(null) : null;

        if (user == null || !user.isEnabled() || user.getRoles() == null
                || (claims.get(JwtService.IMPERSONATOR_ID) != null && !impersonatorIsActiveAdmin(claims))) {
            SecurityContextHolder.clearContext();
            if (toleratesInvalidToken(request)) {
                filterChain.doFilter(request, response);
            } else {
                // 401 explicite, y compris sur les routes publiques (ex. liste des offres) :
                // le client sait alors qu'il doit rafraîchir sa session.
                SecurityResponses.unauthorized(response);
            }
            return;
        }

        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            List<SimpleGrantedAuthority> authorities = user.getRoles().stream()
                    .map(r -> new SimpleGrantedAuthority("ROLE_" + r.name()))
                    .toList();
            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(user.getId(), null, authorities);
            auth.setDetails(claims);
            SecurityContextHolder.getContext().setAuthentication(auth);
        }
        filterChain.doFilter(request, response);
    }

    private Claims parseAccessToken(String token) {
        try {
            Claims claims = JwtService.extractAllClaims(token);
            boolean isAccess = "access".equals(claims.get("type", String.class));
            return isAccess && claims.getSubject() != null ? claims : null;
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Jeton d'impersonation : l'administrateur réel doit toujours exister, être actif et ADMIN.
     * Sinon le jeton est refusé, comme celui d'un compte désactivé.
     */
    private boolean impersonatorIsActiveAdmin(Claims claims) {
        String adminId = claims.get(JwtService.IMPERSONATOR_ID, String.class);
        return userRepository.findById(adminId)
                .filter(User::isEnabled)
                .filter(admin -> admin.getRoles() != null && admin.getRoles().contains(Role.ADMIN))
                .isPresent();
    }

    /** Connexion, refresh, inscription... doivent rester joignables avec un token périmé. */
    private boolean toleratesInvalidToken(HttpServletRequest request) {
        String path = request.getServletPath();
        return (path.startsWith("/api/auth/") && !path.startsWith("/api/auth/me") && !path.startsWith("/api/auth/admin"))
                || path.startsWith("/api/public/");
    }
}
