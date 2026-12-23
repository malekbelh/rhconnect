package com.rhconnect.it;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Base des tests d'intégration : l'application complète (filtres de sécurité, contrôleurs,
 * services, repositories) démarre sur un port aléatoire, branchée à un vrai MongoDB lancé
 * par Testcontainers. La base est vidée avant chaque test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("it")
abstract class AbstractIT {

    /**
     * Un seul conteneur pour toute l'exécution (même version que l'environnement de mesure).
     * Pas de @Container : il arrêterait MongoDB à la fin de la première classe, alors que
     * Spring réutilise le même contexte (et donc le même port) pour les classes suivantes.
     * Ryuk, le conteneur de nettoyage de Testcontainers, l'arrête à la fin de la JVM.
     */
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0.14");

    static {
        MONGO.start();
    }

    /** Clé JWT tirée au hasard (384 bits) : aucune clé, même de test, n'est écrite dans le dépôt. */
    @DynamicPropertySource
    static void cleJwtAleatoire(DynamicPropertyRegistry registry) {
        byte[] key = new byte[48];
        new SecureRandom().nextBytes(key);
        String encoded = Base64.getEncoder().encodeToString(key);
        registry.add("rhconnect.jwt.secret", () -> encoded);
    }

    protected static final String PASSWORD = "Rhc0nnect!Test";

    @Autowired
    protected TestRestTemplate http;

    @Autowired
    protected MongoTemplate mongo;

    @BeforeEach
    void viderLaBase() {
        mongo.getCollectionNames().forEach(name -> mongo.remove(new Query(), name));
    }

    /** Inscrit un compte par l'API et renvoie son access token. */
    @SuppressWarnings("unchecked")
    protected String register(String email, String role, Map<String, String> extra) {
        Map<String, Object> body = new java.util.HashMap<>(extra);
        body.put("email", email);
        body.put("password", PASSWORD);
        body.put("role", role);
        ResponseEntity<Map> response = http.postForEntity("/api/auth/register", body, Map.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(), "inscription de " + email);
        return (String) response.getBody().get("accessToken");
    }

    protected <T> ResponseEntity<T> exchange(HttpMethod method, String url, String token, Object body, Class<T> type) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return http.exchange(url, method, new HttpEntity<>(body, headers), type);
    }
}
