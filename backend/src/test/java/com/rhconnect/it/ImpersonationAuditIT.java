package com.rhconnect.it;

import com.rhconnect.audit.AuditLog;
import com.rhconnect.model.Application;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.ApplicationStatus;
import com.rhconnect.model.enums.Role;
import org.junit.jupiter.api.BeforeEach;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Responsabilité (M2b) : une action faite en impersonation est attribuée à l'administrateur réel.
 * Mêmes scénarios que la mesure de la phase 2 (scripts/mesures/responsabilite/m2b-impersonation) :
 * S1 admin -> recruteur -> changement forcé de statut ; S2 admin -> autre admin -> changement de rôle ;
 * S3 (garde-fou) l'admin agit sans impersonation. En v0 : S1 et S2 échouaient (0/2).
 */
class ImpersonationAuditIT extends AbstractIT {

    private static final String ADMIN = "admin-reel";
    private static final String RECRUITER = "recruteur";
    private static final String OTHER_ADMIN = "admin-cible";
    private static final String CANDIDATE = "candidat";
    private static final String APPLICATION_S1 = "candidature-s1";
    private static final String APPLICATION_S3 = "candidature-s3";

    @Autowired private PasswordEncoder passwordEncoder;

    private String adminToken;

    @BeforeEach
    void comptesEtCandidatures() {
        String hash = passwordEncoder.encode(PASSWORD);
        mongo.save(user(ADMIN, Role.ADMIN, hash));
        mongo.save(user(RECRUITER, Role.RECRUITER, hash));
        mongo.save(user(OTHER_ADMIN, Role.ADMIN, hash));
        mongo.save(user(CANDIDATE, Role.CANDIDATE, hash));
        mongo.save(Application.builder().id(APPLICATION_S1).candidateId(CANDIDATE).statut(ApplicationStatus.POSTULE).build());
        mongo.save(Application.builder().id(APPLICATION_S3).candidateId(CANDIDATE).statut(ApplicationStatus.POSTULE).build());
        adminToken = login(ADMIN);
    }

    @Test
    void s1_changement_force_en_impersonation_est_attribue_a_l_admin_reel() {
        String recruiterToken = impersonate(adminToken, RECRUITER);

        assertEquals(HttpStatus.OK, forceStatus(recruiterToken, APPLICATION_S1).getStatusCode());

        AuditLog log = auditLog("APPLICATION_FORCE_STATUS", APPLICATION_S1);
        assertEquals(ADMIN, log.getActorId());
        assertEquals(ADMIN + "@test.tn", log.getActorEmail());
        assertEquals("ADMIN", log.getActorRole());
        assertEquals(RECRUITER, log.getImpersonatedUserId());
        assertNotNull(log.getTimestamp());
    }

    @Test
    void s2_changement_de_role_en_impersonation_est_attribue_a_l_admin_reel() {
        String otherAdminToken = impersonate(adminToken, OTHER_ADMIN);

        ResponseEntity<Map> response = exchange(HttpMethod.PATCH, "/api/auth/admin/users/" + CANDIDATE + "/role",
                otherAdminToken, Map.of("role", "RECRUITER"), Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        AuditLog log = auditLog("USER_UPDATE_ROLE", CANDIDATE);
        assertEquals(ADMIN, log.getActorId());
        assertEquals(OTHER_ADMIN, log.getImpersonatedUserId());
    }

    @Test
    void s3_sans_impersonation_le_journal_ne_mentionne_aucune_impersonation() {
        assertEquals(HttpStatus.OK, forceStatus(adminToken, APPLICATION_S3).getStatusCode());

        AuditLog log = auditLog("APPLICATION_FORCE_STATUS", APPLICATION_S3);
        assertEquals(ADMIN, log.getActorId());
        assertNull(log.getImpersonatedUserId());
        assertTrue(log.getDetails().keySet().stream().noneMatch(k -> k.toLowerCase().contains("impersonat")));
    }

    @Test
    void une_impersonation_imbriquee_est_refusee() {
        String otherAdminToken = impersonate(adminToken, OTHER_ADMIN);

        ResponseEntity<Map> response = exchange(HttpMethod.POST, "/api/auth/admin/users/" + RECRUITER + "/impersonate",
                otherAdminToken, null, Map.class);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void le_jeton_d_impersonation_est_refuse_si_l_admin_reel_est_desactive() {
        String recruiterToken = impersonate(adminToken, RECRUITER);
        User admin = mongo.findById(ADMIN, User.class);
        admin.setEnabled(false);
        mongo.save(admin);

        assertEquals(HttpStatus.UNAUTHORIZED, forceStatus(recruiterToken, APPLICATION_S1).getStatusCode());
    }

    private static User user(String id, Role role, String hash) {
        return User.builder().id(id).email(id + "@test.tn").password(hash)
                .roles(List.of(role)).enabled(true).verified(true).build();
    }

    private String login(String id) {
        ResponseEntity<Map> response = http.postForEntity("/api/auth/login",
                Map.of("email", id + "@test.tn", "password", PASSWORD), Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode(), "connexion de " + id);
        return (String) response.getBody().get("accessToken");
    }

    private String impersonate(String token, String targetId) {
        ResponseEntity<Map> response = exchange(HttpMethod.POST, "/api/auth/admin/users/" + targetId + "/impersonate",
                token, null, Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode(), "impersonation de " + targetId);
        return (String) response.getBody().get("accessToken");
    }

    private ResponseEntity<Map> forceStatus(String token, String applicationId) {
        return exchange(HttpMethod.PATCH, "/api/applications/admin/" + applicationId + "/force-status",
                token, Map.of("statut", "REFUSE", "motif", "test M2b"), Map.class);
    }

    private AuditLog auditLog(String action, String entityId) {
        AuditLog log = mongo.findOne(Query.query(Criteria.where("action").is(action).and("entityId").is(entityId)),
                AuditLog.class, "audit_logs");
        assertNotNull(log, "journal d'audit " + action + " " + entityId);
        return log;
    }
}
