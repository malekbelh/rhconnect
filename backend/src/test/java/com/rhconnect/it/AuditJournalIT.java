package com.rhconnect.it;

import com.rhconnect.audit.AuditLog;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.Role;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Responsabilité (M1) : les endpoints sensibles laissent une trace dans audit_logs, à l'exécution
 * (M1 ne vérifie que la présence de @Audit dans le code). Le journal garde l'action, l'auteur et les
 * identifiants : ni mot de passe, ni donnée personnelle d'un formulaire n'y est écrit.
 */
class AuditJournalIT extends AbstractIT {

    private static final String NEW_PASSWORD = "Nouveau!Mdp2026";
    private static final String PHONE = "+21698765432";
    private static final String ADDRESS = "12 rue de Carthage, Tunis";
    private static final String BIO = "Developpeuse Java passionnee";

    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void changer_son_mot_de_passe_est_journalise_sans_les_mots_de_passe() {
        String token = register("candidat@test.tn", "CANDIDATE", Map.of("firstName", "Amel"));

        ResponseEntity<Map> response = exchange(HttpMethod.PUT, "/api/auth/me/password", token,
                Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD), Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        AuditLog log = auditLog("USER_CHANGE_PASSWORD");
        assertEquals(userId("candidat@test.tn"), log.getActorId());
        Map<?, ?> args = (Map<?, ?>) log.getDetails().get("args");
        assertEquals("[REDACTED]", args.get("currentPassword"));
        assertEquals("[REDACTED]", args.get("newPassword"));
        assertAucunMotDePasseDansLeJournal();
    }

    /** Avant correction, l'aspect écrivait en clair le nouveau mot de passe choisi par l'admin. */
    @Test
    void reinitialisation_par_l_admin_ne_journalise_pas_le_nouveau_mot_de_passe() {
        register("candidat@test.tn", "CANDIDATE", Map.of("firstName", "Amel"));
        String adminToken = adminToken();

        ResponseEntity<Map> response = exchange(HttpMethod.PATCH,
                "/api/auth/admin/users/" + userId("candidat@test.tn") + "/reset-password",
                adminToken, Map.of("newPassword", NEW_PASSWORD), Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        AuditLog log = auditLog("USER_RESET_PASSWORD");
        Map<?, ?> args = (Map<?, ?>) log.getDetails().get("args");
        assertEquals("[REDACTED]", args.get("newPassword"));
        assertEquals(userId("candidat@test.tn"), args.get("userId"), "l'identifiant reste dans le journal");
        assertAucunMotDePasseDansLeJournal();
    }

    /** Avant correction, String.valueOf écrivait tout le formulaire : téléphone, adresse et bio en clair. */
    @Test
    void modifier_son_profil_est_journalise_sans_les_donnees_personnelles() {
        String token = register("candidat@test.tn", "CANDIDATE", Map.of("firstName", "Amel"));

        ResponseEntity<Map> response = exchange(HttpMethod.PUT, "/api/candidates/me", token,
                Map.of("phone", PHONE, "address", ADDRESS, "bio", BIO), Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        AuditLog log = auditLog("CANDIDATE_UPDATE_PROFILE");
        assertEquals(userId("candidat@test.tn"), log.getActorId());
        assertEquals("[REDACTED]", ((Map<?, ?>) log.getDetails().get("args")).get("request"));
        for (Document entry : mongo.findAll(Document.class, "audit_logs")) {
            String json = entry.toJson();
            assertFalse(json.contains(PHONE) || json.contains(ADDRESS) || json.contains(BIO),
                    "donnée personnelle dans audit_logs : " + json);
        }
    }

    @Test
    void consulter_les_verifications_est_journalise() {
        ResponseEntity<List> response = exchange(HttpMethod.GET, "/api/verifications", adminToken(), null, List.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        assertEquals("admin", auditLog("VERIFICATION_LIST").getActorId());
    }

    private String adminToken() {
        mongo.save(User.builder().id("admin").email("admin@test.tn").password(passwordEncoder.encode(PASSWORD))
                .roles(List.of(Role.ADMIN)).enabled(true).verified(true).build());
        ResponseEntity<Map> login = http.postForEntity("/api/auth/login",
                Map.of("email", "admin@test.tn", "password", PASSWORD), Map.class);
        assertEquals(HttpStatus.OK, login.getStatusCode());
        return (String) login.getBody().get("accessToken");
    }

    private AuditLog auditLog(String action) {
        AuditLog log = mongo.findOne(Query.query(Criteria.where("action").is(action)), AuditLog.class, "audit_logs");
        assertNotNull(log, "journal d'audit " + action);
        return log;
    }

    private void assertAucunMotDePasseDansLeJournal() {
        for (Document entry : mongo.findAll(Document.class, "audit_logs")) {
            String json = entry.toJson();
            assertFalse(json.contains(PASSWORD) || json.contains(NEW_PASSWORD), "mot de passe dans audit_logs : " + json);
        }
    }

    private String userId(String email) {
        return mongo.findOne(Query.query(Criteria.where("email").is(email)), User.class).getId();
    }
}
