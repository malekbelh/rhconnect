package com.rhconnect.security;

import com.rhconnect.model.enums.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Identité de l'utilisateur courant, avec et sans impersonation. */
class CurrentUserServiceTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static UsernamePasswordAuthenticationToken login(Object principal, Object details) {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE")));
        auth.setDetails(details);
        SecurityContextHolder.getContext().setAuthentication(auth);
        return auth;
    }

    private static void assertAnonyme() {
        assertNull(CurrentUserService.getCurrentUserId());
        assertEquals(Optional.empty(), CurrentUserService.getCurrentUserIdSafe());
        assertFalse(CurrentUserService.isAuthenticated());
    }

    @Test
    void sans_connexion_aucune_identite_ni_aucun_role() {
        assertAnonyme();
        assertNull(CurrentUserService.getCurrentClaims());
        assertNull(CurrentUserService.getCurrentUserEmail());
        assertNull(CurrentUserService.getImpersonatorId());
        assertNull(CurrentUserService.getImpersonatorEmail());
        assertFalse(CurrentUserService.hasRole(Role.CANDIDATE));
    }

    @Test
    void une_authentification_non_validee_ou_d_un_autre_type_n_est_pas_une_identite() {
        login("u1", Jwts.claims().build()).setAuthenticated(false);
        assertAnonyme();
        assertNull(CurrentUserService.getCurrentClaims());

        login(42, "pas un jeton");
        assertAnonyme();
        assertNull(CurrentUserService.getCurrentClaims());
    }

    @Test
    void un_utilisateur_connecte_a_son_identifiant_son_email_et_son_role() {
        login("u1", Jwts.claims().add("email", "ali@test.tn").build());

        assertTrue(CurrentUserService.isAuthenticated());
        assertEquals(Optional.of("u1"), CurrentUserService.getCurrentUserIdSafe());
        assertEquals("ali@test.tn", CurrentUserService.getCurrentUserEmail());
        assertTrue(CurrentUserService.hasRole(Role.CANDIDATE));
        assertFalse(CurrentUserService.hasRole(Role.ADMIN));
        assertNull(CurrentUserService.getImpersonatorId());
    }

    @Test
    void en_impersonation_l_administrateur_reel_reste_connu() {
        Claims claims = Jwts.claims().add(JwtService.IMPERSONATOR_ID, "admin")
                .add(JwtService.IMPERSONATOR_EMAIL, "admin@test.tn").build();
        login("u1", claims);

        assertEquals("u1", CurrentUserService.getCurrentUserId());
        assertEquals("admin", CurrentUserService.getImpersonatorId());
        assertEquals("admin@test.tn", CurrentUserService.getImpersonatorEmail());
    }
}
