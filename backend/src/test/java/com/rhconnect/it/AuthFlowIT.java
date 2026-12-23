package com.rhconnect.it;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Parcours d'authentification de bout en bout : HTTP -> sécurité -> service -> MongoDB. */
class AuthFlowIT extends AbstractIT {

    @Test
    void health_repond_sans_authentification() {
        ResponseEntity<Map> response = http.getForEntity("/api/public/health", Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("OK", response.getBody().get("status"));
    }

    @Test
    void inscription_puis_connexion_donnent_acces_au_profil() {
        register("candidat@test.tn", "CANDIDATE", Map.of("firstName", "Amel", "lastName", "Ben Salah"));

        ResponseEntity<Map> login = http.postForEntity("/api/auth/login",
                Map.of("email", "candidat@test.tn", "password", PASSWORD), Map.class);
        assertEquals(HttpStatus.OK, login.getStatusCode());
        String token = (String) login.getBody().get("accessToken");
        assertNotNull(token);

        ResponseEntity<Map> me = exchange(HttpMethod.GET, "/api/auth/me", token, null, Map.class);
        assertEquals(HttpStatus.OK, me.getStatusCode());
        assertEquals("candidat@test.tn", me.getBody().get("email"));
    }

    @Test
    void mauvais_mot_de_passe_est_refuse_en_401() {
        register("candidat@test.tn", "CANDIDATE", Map.of());

        ResponseEntity<Map> login = http.postForEntity("/api/auth/login",
                Map.of("email", "candidat@test.tn", "password", "Mauvais!Mdp1"), Map.class);

        assertEquals(HttpStatus.UNAUTHORIZED, login.getStatusCode());
    }

    @Test
    void profil_sans_token_est_refuse_en_401() {
        ResponseEntity<Map> me = exchange(HttpMethod.GET, "/api/auth/me", null, null, Map.class);

        assertEquals(HttpStatus.UNAUTHORIZED, me.getStatusCode());
    }

    @Test
    void inscription_en_admin_est_refusee() {
        ResponseEntity<Map> response = http.postForEntity("/api/auth/register",
                Map.of("email", "pirate@test.tn", "password", PASSWORD, "role", "ADMIN"), Map.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }
}
