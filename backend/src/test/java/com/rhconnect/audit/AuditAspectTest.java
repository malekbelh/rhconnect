package com.rhconnect.audit;

import com.rhconnect.dto.request.UpdateCandidateRequest;
import com.rhconnect.model.enums.ApplicationStatus;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Le journal d'audit garde l'action, l'auteur et les identifiants : ni mot de passe, ni donnée personnelle. */
class AuditAspectTest {

    @Test
    void un_mot_de_passe_est_masque_d_apres_le_nom_du_parametre() {
        assertFalse(AuditAspect.isSafeToLog("newPassword", "Rhc0nnect!Test"));
        assertFalse(AuditAspect.isSafeToLog("refreshToken", "abc"));
        assertFalse(AuditAspect.isSafeToLog("password", null));
    }

    @Test
    void les_identifiants_et_valeurs_de_reference_restent_en_clair() {
        assertTrue(AuditAspect.isSafeToLog("id", "a1"));
        assertTrue(AuditAspect.isSafeToLog("userId", "u1"));
        assertTrue(AuditAspect.isSafeToLog("companyIdFromAdmin", "k1"));
        assertTrue(AuditAspect.isSafeToLog("status", "EN_ATTENTE"));
        assertTrue(AuditAspect.isSafeToLog("roleStr", "RECRUITER"));
    }

    @Test
    void les_valeurs_sans_donnee_personnelle_restent_en_clair() {
        assertTrue(AuditAspect.isSafeToLog("anyName", null));
        assertTrue(AuditAspect.isSafeToLog("newStatut", ApplicationStatus.REFUSE));
        assertTrue(AuditAspect.isSafeToLog("incomplet", Boolean.TRUE));
        assertTrue(AuditAspect.isSafeToLog("page", 3));
    }

    @Test
    void un_texte_libre_ou_un_formulaire_est_masque() {
        assertFalse(AuditAspect.isSafeToLog("motif", "Le candidat habite rue de Carthage"));
        assertFalse(AuditAspect.isSafeToLog("newEmail", "ali@test.tn"));
        assertFalse(AuditAspect.isSafeToLog(null, "texte sans nom de paramètre"));
        assertFalse(AuditAspect.isSafeToLog("request", UpdateCandidateRequest.builder().phone("+21698765432").build()));
    }

    @Test
    void les_details_gardent_l_identifiant_et_masquent_le_formulaire() {
        MethodSignature signature = mock(MethodSignature.class);
        when(signature.getParameterNames()).thenReturn(new String[] {"id", "request"});
        when(signature.getDeclaringTypeName()).thenReturn("com.rhconnect.service.CandidateService");
        when(signature.getName()).thenReturn("updateMyProfile");
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(joinPoint.getArgs()).thenReturn(new Object[] {"c1", UpdateCandidateRequest.builder().phone("+21698765432").build()});

        Map<String, Object> details = new AuditAspect(null).buildDetails(joinPoint);

        assertEquals("com.rhconnect.service.CandidateService.updateMyProfile", details.get("method"));
        assertEquals(Map.of("id", "c1", "request", "[REDACTED]"), details.get("args"));
    }
}
