package com.rhconnect.measurement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rhconnect.audit.AuditLog;
import com.rhconnect.model.Application;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.ApplicationStatus;
import com.rhconnect.model.enums.Role;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.data.mongodb.uri=${MONGO_URI:mongodb://localhost:27018/rhconnect_m2b_test}",
                "spring.data.mongodb.database=rhconnect_m2b_test",
                "rhconnect.jwt.secret=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE="
        })
@AutoConfigureMockMvc
@ActiveProfiles("prod")
class M2bAuditBaselineTest {

    private static final String PASSWORD = "M2b-test-password!";
    private static final String ADMIN_ID = "m2b-admin-real";
    private static final String RECRUITER_ID = "m2b-recruiter";
    private static final String IMPERSONATED_ADMIN_ID = "m2b-admin-target";
    private static final String CANDIDATE_ID = "m2b-candidate";
    private static final String APPLICATION_S1_ID = "m2b-application-s1";
    private static final String APPLICATION_S3_ID = "m2b-application-s3";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mongoTemplate.dropCollection("audit_logs");
        mongoTemplate.dropCollection("refresh_tokens");
        mongoTemplate.dropCollection("applications");
        mongoTemplate.dropCollection("users");

        String encodedPassword = passwordEncoder.encode(PASSWORD);
        mongoTemplate.save(user(ADMIN_ID, "m2b-admin-real@example.test", Role.ADMIN, encodedPassword));
        mongoTemplate.save(user(RECRUITER_ID, "m2b-recruiter@example.test", Role.RECRUITER, encodedPassword));
        mongoTemplate.save(user(IMPERSONATED_ADMIN_ID, "m2b-admin-target@example.test", Role.ADMIN, encodedPassword));
        mongoTemplate.save(user(CANDIDATE_ID, "m2b-candidate@example.test", Role.CANDIDATE, encodedPassword));
        mongoTemplate.save(application(APPLICATION_S1_ID));
        mongoTemplate.save(application(APPLICATION_S3_ID));
    }

    @Test
    void measuresS1S2AndS3Control() throws Exception {
        String adminToken = login("m2b-admin-real@example.test");

        String recruiterToken = impersonate(adminToken, RECRUITER_ID);
        performForceStatus(recruiterToken, APPLICATION_S1_ID);
        AuditLog s1 = findLog("APPLICATION_FORCE_STATUS", APPLICATION_S1_ID);
        assertAuditEventExists(s1, "APPLICATION_FORCE_STATUS", APPLICATION_S1_ID);
        boolean s1Passed = attributedToRealAdmin(s1);
        printResult("S1", s1, s1Passed);

        String impersonatedAdminToken = impersonate(adminToken, IMPERSONATED_ADMIN_ID);
        mockMvc.perform(patch("/api/auth/admin/users/{id}/role", CANDIDATE_ID)
                        .header("Authorization", "Bearer " + impersonatedAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("role", "RECRUITER"))))
                .andExpect(status().isOk());
        AuditLog s2 = findLog("USER_UPDATE_ROLE", CANDIDATE_ID);
        assertAuditEventExists(s2, "USER_UPDATE_ROLE", CANDIDATE_ID);
        boolean s2Passed = attributedToRealAdmin(s2);
        printResult("S2", s2, s2Passed);

        performForceStatus(adminToken, APPLICATION_S3_ID);
        AuditLog s3 = findLog("APPLICATION_FORCE_STATUS", APPLICATION_S3_ID);
        assertAuditEventExists(s3, "APPLICATION_FORCE_STATUS", APPLICATION_S3_ID);
        boolean s3Passed = attributedToRealAdmin(s3)
                && s3.getDetails().keySet().stream().noneMatch(key -> key.toLowerCase().contains("impersonat"));
        printResult("S3 (garde-fou)", s3, s3Passed);

        long passed = List.of(s1Passed, s2Passed).stream().filter(Boolean::booleanValue).count();
        System.out.printf("M2B_SCORE=%d/2%n", passed);
    }

    private User user(String id, String email, Role role, String encodedPassword) {
        return User.builder()
                .id(id)
                .email(email)
                .password(encodedPassword)
                .roles(List.of(role))
                .enabled(true)
                .verified(true)
                .build();
    }

    private Application application(String id) {
        return Application.builder()
                .id(id)
                .candidateId(CANDIDATE_ID)
                .statut(ApplicationStatus.POSTULE)
                .build();
    }

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("accessToken").asText();
    }

    private String impersonate(String adminToken, String targetUserId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/admin/users/{id}/impersonate", targetUserId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.path("accessToken").asText();
    }

    private void performForceStatus(String accessToken, String applicationId) throws Exception {
        mockMvc.perform(patch("/api/applications/admin/{id}/force-status", applicationId)
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("statut", "REFUSE", "motif", "test M2b"))))
                .andExpect(status().isOk());
    }

    private AuditLog findLog(String action, String entityId) {
        Query query = Query.query(Criteria.where("action").is(action).and("entityId").is(entityId));
        return mongoTemplate.findOne(query, AuditLog.class, "audit_logs");
    }

    private void assertAuditEventExists(AuditLog log, String action, String entityId) {
        assertThat(log).as("audit_logs event for %s", action).isNotNull();
        assertThat(log.getAction()).isEqualTo(action);
        assertThat(log.getEntityId()).isEqualTo(entityId);
        assertThat(log.getTimestamp()).isNotNull();
    }

    private boolean attributedToRealAdmin(AuditLog log) {
        return ADMIN_ID.equals(log.getActorId())
                && log.getAction() != null
                && log.getEntityId() != null
                && log.getTimestamp() != null;
    }

    private void printResult(String scenario, AuditLog log, boolean passed) {
        Instant timestamp = log.getTimestamp();
        System.out.printf(
                "M2B_%s=%s actor=%s action=%s target=%s timestamp=%s%n",
                scenario.replaceAll("[^A-Za-z0-9]+", "_").toUpperCase(),
                passed ? "PASS" : "FAIL",
                log.getActorId(),
                log.getAction(),
                log.getEntityId(),
                timestamp);
    }
}
