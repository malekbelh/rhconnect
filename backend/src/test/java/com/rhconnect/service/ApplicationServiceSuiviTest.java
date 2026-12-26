package com.rhconnect.service;

import com.rhconnect.dto.response.ApplicationResponse;
import com.rhconnect.dto.response.TimelineEntryResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.AdminNote;
import com.rhconnect.model.Application;
import com.rhconnect.model.ApplicationTimelineEntry;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.ApplicationStatus;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.OfferRepository;
import com.rhconnect.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Y2 : tests unitaires d'ApplicationService, sur ce que ApplicationServiceTest (M2) ne couvre pas :
 * propagation après vérification, actions d'administration, accès et listes.
 */
@ExtendWith(MockitoExtension.class)
class ApplicationServiceSuiviTest {

    @Mock private ApplicationRepository applicationRepository;
    @Mock private CandidateProfileRepository candidateProfileRepository;
    @Mock private OfferRepository offerRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private MatchingService matchingService;
    @Mock private UserNotificationService userNotificationService;
    @Mock private EmailNotificationService emailNotificationService;
    @InjectMocks private ApplicationService service;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(String userId, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    /** Une candidature avec un score déjà calculé, pour que la conversion en réponse ne la réenregistre pas. */
    private static Application candidature(String id, String candidateId, String companyId, ApplicationStatus statut) {
        return Application.builder().id(id).candidateId(candidateId).offerId("o1").companyId(companyId)
                .statut(statut).matchingScore(70).build();
    }

    private Application givenApplication(String id, ApplicationStatus statut) {
        Application app = candidature(id, "c1", "k1", statut);
        when(applicationRepository.findById(id)).thenReturn(Optional.of(app));
        return app;
    }

    private void loginAsAdmin() {
        loginAs("admin1", "ADMIN");
        when(userRepository.findById("admin1")).thenReturn(Optional.of(User.builder().id("admin1").email("admin@rhconnect.tn").build()));
    }

    private void saveReturnsArgument() {
        when(applicationRepository.save(any(Application.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    // ─── Propagation après validation du dossier ───────────────────────────

    @Test
    void seules_les_candidatures_en_verification_sont_transmises_apres_validation() {
        loginAs("admin1", "ADMIN");
        Application enVerification = candidature("a1", "c1", "k1", ApplicationStatus.EN_VERIFICATION);
        Application dejaEnEntretien = candidature("a2", "c1", "k1", ApplicationStatus.ENTRETIEN);
        when(applicationRepository.findByCandidateId("c1")).thenReturn(List.of(enVerification, dejaEnEntretien));

        service.propagerStatutCandidaturesDuCandidat("c1");

        assertEquals(ApplicationStatus.TRANSMIS, enVerification.getStatut());
        assertEquals(List.of(ApplicationStatus.VERIFIE, ApplicationStatus.TRANSMIS),
                enVerification.getTimeline().stream().map(ApplicationTimelineEntry::getStatut).toList());
        assertEquals("admin1", enVerification.getTimeline().get(0).getActeurId());
        assertEquals(ApplicationStatus.ENTRETIEN, dejaEnEntretien.getStatut());
        verify(applicationRepository).save(enVerification);
        verify(applicationRepository, never()).save(dejaEnEntretien);
    }

    // ─── Actions d'administration ───────────────────────────────────────────

    @Test
    void forcer_un_statut_laisse_une_trace_avec_l_admin_et_le_motif() {
        loginAsAdmin();
        Application app = givenApplication("a1", ApplicationStatus.TRANSMIS);
        saveReturnsArgument();

        ApplicationResponse response = service.forceStatus("a1", ApplicationStatus.REFUSE, "Doublon");

        assertEquals(ApplicationStatus.REFUSE, response.getStatut());
        ApplicationTimelineEntry trace = app.getTimeline().get(0);
        assertEquals("admin1", trace.getActeurId());
        assertTrue(trace.getCommentaire().contains("admin@rhconnect.tn"));
        assertTrue(trace.getCommentaire().endsWith("Doublon"));
    }

    @Test
    void une_note_admin_vide_est_refusee() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.addAdminNote("a1", "   "));

        assertEquals("INVALID_ARGUMENT", ex.getCode());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void une_note_admin_est_ajoutee_avec_son_auteur() {
        loginAsAdmin();
        Application app = givenApplication("a1", ApplicationStatus.TRANSMIS);

        AdminNote note = service.addAdminNote("a1", "  Appeler le candidat ");

        assertEquals("Appeler le candidat", note.getContent());
        assertEquals("admin@rhconnect.tn", note.getAuthorEmail());
        assertEquals(List.of(note), app.getAdminNotes());
        verify(applicationRepository).save(app);
    }

    @Test
    void un_litige_s_ouvre_avec_un_motif_puis_se_resout() {
        loginAsAdmin();
        Application app = givenApplication("a1", ApplicationStatus.ENTRETIEN);
        saveReturnsArgument();

        assertThrows(BusinessException.class, () -> service.openDispute("a1", " "));
        ApplicationResponse ouvert = service.openDispute("a1", "Réclamation de l'entreprise");
        assertTrue(ouvert.getDisputeOpen());
        assertEquals("Réclamation de l'entreprise", app.getDisputeMotif());
        assertEquals("admin@rhconnect.tn", app.getDisputeOpenedBy());

        ApplicationResponse resolu = service.resolveDispute("a1", null);
        assertFalse(resolu.getDisputeOpen());
        assertEquals("admin@rhconnect.tn", app.getDisputeResolvedBy());
        assertEquals("Litige résolu et clôturé", app.getTimeline().get(1).getCommentaire());
        assertEquals(ApplicationStatus.ENTRETIEN, app.getStatut());
    }

    @Test
    void marquer_un_dossier_incomplet_puis_complet_est_trace() {
        loginAs("admin1", "ADMIN");
        Application app = givenApplication("a1", ApplicationStatus.EN_VERIFICATION);
        saveReturnsArgument();

        service.toggleDossierIncomplet("a1", true, "CIN manquante");
        assertTrue(app.getDossierIncomplet());
        assertEquals("Dossier marqué incomplet : CIN manquante", app.getTimeline().get(0).getCommentaire());

        service.toggleDossierIncomplet("a1", false, null);
        assertFalse(app.getDossierIncomplet());
        assertEquals("Dossier marqué complet / régularisé", app.getTimeline().get(1).getCommentaire());
    }

    @Test
    void supprimer_une_candidature_inconnue_renvoie_introuvable() {
        when(applicationRepository.existsById("a404")).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.deleteApplicationAdmin("a404"));

        assertEquals(404, ex.getHttpStatus());
        verify(applicationRepository, never()).deleteById(any());
    }

    // ─── Accès du candidat et de l'entreprise ───────────────────────────────

    @Test
    void un_candidat_ne_supprime_pas_la_candidature_d_un_autre() {
        loginAs("u9", "CANDIDATE");
        givenApplication("a1", ApplicationStatus.POSTULE);
        when(candidateProfileRepository.findByUserId("u9")).thenReturn(Optional.of(CandidateProfile.builder().id("c9").build()));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.deleteMyApplication("a1"));

        assertEquals(403, ex.getHttpStatus());
        verify(applicationRepository, never()).delete(any());
    }

    @Test
    void une_autre_entreprise_ne_lit_pas_la_candidature() {
        loginAs("u2", "COMPANY");
        givenApplication("a1", ApplicationStatus.TRANSMIS);
        when(companyProfileRepository.findByUserId("u2")).thenReturn(Optional.of(CompanyProfile.builder().id("k2").build()));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.getApplicationById("a1"));

        assertEquals(403, ex.getHttpStatus());
    }

    @Test
    void la_chronologie_affiche_l_email_de_l_acteur_ou_systeme() {
        loginAs("u1", "CANDIDATE");
        Application app = givenApplication("a1", ApplicationStatus.TRANSMIS);
        app.setTimeline(new ArrayList<>(List.of(
                ApplicationTimelineEntry.builder().statut(ApplicationStatus.POSTULE).acteurId("u1").build(),
                ApplicationTimelineEntry.builder().statut(ApplicationStatus.TRANSMIS).acteurId("robot").build())));
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(CandidateProfile.builder().id("c1").build()));
        when(userRepository.findById("u1")).thenReturn(Optional.of(User.builder().id("u1").email("ali@test.tn").build()));

        List<TimelineEntryResponse> chronologie = service.getApplicationTimeline("a1");

        assertEquals(List.of("ali@test.tn", "Système"), chronologie.stream().map(TimelineEntryResponse::getActeurName).toList());
    }

    @Test
    void une_entreprise_ne_voit_que_ses_candidatures_deja_verifiees() {
        loginAs("u2", "COMPANY");
        when(companyProfileRepository.findByUserId("u2")).thenReturn(Optional.of(CompanyProfile.builder().id("k1").build()));
        when(applicationRepository.findByCompanyId("k1")).thenReturn(List.of(
                candidature("a-postule", "c1", "k1", ApplicationStatus.POSTULE),
                candidature("a-verifie", "c2", "k1", ApplicationStatus.VERIFIE),
                candidature("a-entretien", "c3", "k1", ApplicationStatus.ENTRETIEN)));

        List<ApplicationResponse> result = service.getApplicationsByCompany();

        assertEquals(List.of("a-verifie", "a-entretien"), result.stream().map(ApplicationResponse::getId).toList());
    }

    @Test
    void un_candidat_n_a_pas_acces_aux_candidatures_des_entreprises() {
        loginAs("u1", "CANDIDATE");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.getApplicationsByCompany());

        assertEquals(403, ex.getHttpStatus());
    }

    @Test
    void la_liste_admin_garde_une_seule_candidature_par_candidat_et_par_offre() {
        Application refusee = candidature("a-refusee", "c1", "k1", ApplicationStatus.REFUSE);
        refusee.setCreatedAt(LocalDateTime.now());
        Application active = candidature("a-active", "c1", "k1", ApplicationStatus.ENTRETIEN);
        active.setCreatedAt(LocalDateTime.now().minusDays(1));
        Application autre = candidature("a-autre", "c2", "k1", ApplicationStatus.POSTULE);
        when(applicationRepository.findAll(any(Sort.class))).thenReturn(List.of(refusee, active, autre));

        List<ApplicationResponse> result = service.getAllApplicationsForAdmin();

        assertEquals(List.of("a-active", "a-autre"), result.stream().map(ApplicationResponse::getId).toList());
    }
}
