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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
 * propagation après vérification, accès et listes (les actions d'administration sont dans AdminApplicationServiceTest).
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
    private ApplicationService service;

    /** Le vrai mapper, sur les mêmes mocks : les réponses sont construites comme en production. */
    @BeforeEach
    void setUp() {
        ApplicationResponseMapper mapper = new ApplicationResponseMapper(applicationRepository, candidateProfileRepository,
                offerRepository, companyProfileRepository, userRepository, matchingService);
        service = new ApplicationService(applicationRepository, candidateProfileRepository, offerRepository,
                companyProfileRepository, userRepository, matchingService, userNotificationService, emailNotificationService, mapper);
    }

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
}
