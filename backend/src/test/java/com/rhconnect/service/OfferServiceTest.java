package com.rhconnect.service;

import com.rhconnect.dto.request.CreateOfferRequest;
import com.rhconnect.dto.request.UpdateOfferRequest;
import com.rhconnect.dto.response.OfferResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.Application;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.ModerationHistoryEntry.ModerationAction;
import com.rhconnect.model.Offer;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.OfferStatus;
import com.rhconnect.model.enums.VerificationStatus;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.OfferRepository;
import com.rhconnect.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Y2 : tests unitaires d'OfferService (création, droits de l'entreprise, modération, visibilité). */
@ExtendWith(MockitoExtension.class)
class OfferServiceTest {

    @Mock private OfferRepository offerRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @Mock private ApplicationRepository applicationRepository;
    @Mock private UserRepository userRepository;
    @Mock private MongoTemplate mongoTemplate;
    @Mock private MatchingService matchingService;
    @Mock private CandidateService candidateService;
    @Mock private UserNotificationService userNotificationService;
    @InjectMocks private OfferService service;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(String userId, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private void loginAsCompany(String userId, String companyId, VerificationStatus status) {
        loginAs(userId, "COMPANY");
        when(companyProfileRepository.findByUserId(userId)).thenReturn(Optional.of(
                CompanyProfile.builder().id(companyId).userId(userId).companyName("Acme").verifiedStatus(status).build()));
    }

    private Offer givenOffer(String id, String companyId, OfferStatus statut) {
        Offer offer = Offer.builder().id(id).companyId(companyId).title("Développeur Java").statut(statut)
                .moderationHistory(new ArrayList<>()).build();
        when(offerRepository.findById(id)).thenReturn(Optional.of(offer));
        return offer;
    }

    private void saveReturnsArgument() {
        when(offerRepository.save(any(Offer.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static CreateOfferRequest request() {
        return CreateOfferRequest.builder().title("Développeur Java").description("Spring Boot")
                .salaireMin(1500).salaireMax(2500).dateExpiration(LocalDate.now().plusDays(10)).build();
    }

    // ─── Création ───────────────────────────────────────────────────────────

    @Test
    void une_entreprise_non_verifiee_ne_peut_pas_creer_d_offre() {
        loginAsCompany("u1", "k1", VerificationStatus.EN_ATTENTE);
        when(userRepository.findById("u1")).thenReturn(Optional.of(User.builder().id("u1").verified(false).build()));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.createOffer(request(), null));

        assertEquals("COMPANY_NOT_VERIFIED", ex.getCode());
        assertEquals(403, ex.getHttpStatus());
        verify(offerRepository, never()).save(any());
    }

    @Test
    void l_offre_d_une_entreprise_reste_en_brouillon_meme_si_elle_demande_active() {
        loginAsCompany("u1", "k1", VerificationStatus.VALIDE);
        saveReturnsArgument();
        CreateOfferRequest request = request();
        request.setStatut(OfferStatus.ACTIVE);

        OfferResponse response = service.createOffer(request, "k-ignore");

        assertEquals(OfferStatus.DRAFT, response.getStatut());
        assertEquals("k1", response.getCompanyId());
        assertNull(response.getDatePublication());
    }

    @Test
    void un_admin_doit_indiquer_l_entreprise_de_l_offre() {
        loginAs("admin1", "ADMIN");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.createOffer(request(), " "));

        assertEquals("COMPANY_ID_REQUIRED", ex.getCode());
    }

    @Test
    void un_admin_peut_publier_directement_une_offre() {
        loginAs("admin1", "ADMIN");
        saveReturnsArgument();
        CreateOfferRequest request = request();
        request.setStatut(OfferStatus.ACTIVE);

        OfferResponse response = service.createOffer(request, "k1");

        assertEquals(OfferStatus.ACTIVE, response.getStatut());
        assertEquals(LocalDate.now(), response.getDatePublication());
    }

    @ParameterizedTest
    @CsvSource({"-1, 100", "100, -1", "3000, 2000"})
    void un_salaire_negatif_ou_un_minimum_superieur_au_maximum_est_refuse(int min, int max) {
        CreateOfferRequest request = request();
        request.setSalaireMin(min);
        request.setSalaireMax(max);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.createOffer(request, null));

        assertEquals("INVALID_SALARY", ex.getCode());
        assertEquals(400, ex.getHttpStatus());
    }

    @Test
    void une_date_d_expiration_passee_est_refusee() {
        CreateOfferRequest request = request();
        request.setDateExpiration(LocalDate.now().minusDays(1));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.createOffer(request, null));

        assertEquals("INVALID_EXPIRATION_DATE", ex.getCode());
    }

    // ─── Modification par l'entreprise ──────────────────────────────────────

    @Test
    void une_entreprise_ne_modifie_pas_l_offre_d_une_autre() {
        loginAsCompany("u1", "k1", VerificationStatus.VALIDE);
        givenOffer("o1", "k2", OfferStatus.DRAFT);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.updateOffer("o1", UpdateOfferRequest.builder().title("Pirate").build()));

        assertEquals(403, ex.getHttpStatus());
        verify(offerRepository, never()).save(any());
    }

    @Test
    void une_entreprise_ne_publie_pas_son_offre_sans_moderation() {
        loginAsCompany("u1", "k1", VerificationStatus.VALIDE);
        givenOffer("o1", "k1", OfferStatus.DRAFT);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.updateOffer("o1", UpdateOfferRequest.builder().statut(OfferStatus.ACTIVE).build()));

        assertEquals("INVALID_STATUS_TRANSITION", ex.getCode());
        verify(offerRepository, never()).save(any());
    }

    @Test
    void une_entreprise_peut_depublier_son_offre_active_et_changer_son_titre() {
        loginAsCompany("u1", "k1", VerificationStatus.VALIDE);
        Offer offer = givenOffer("o1", "k1", OfferStatus.ACTIVE);
        saveReturnsArgument();

        service.updateOffer("o1", UpdateOfferRequest.builder()
                .statut(OfferStatus.UNPUBLISHED).title("Développeur Java senior").build());

        assertEquals(OfferStatus.UNPUBLISHED, offer.getStatut());
        assertEquals("Développeur Java senior", offer.getTitle());
    }

    @Test
    void le_proprietaire_supprime_son_offre() {
        loginAsCompany("u1", "k1", VerificationStatus.VALIDE);
        Offer offer = givenOffer("o1", "k1", OfferStatus.DRAFT);

        service.deleteOffer("o1");

        verify(offerRepository).delete(offer);
    }

    // ─── Modération ─────────────────────────────────────────────────────────

    @Test
    void approuver_publie_l_offre_trace_l_action_et_previent_l_entreprise() {
        loginAs("admin1", "ADMIN");
        Offer offer = givenOffer("o1", "k1", OfferStatus.PENDING_MODERATION);
        offer.setDateExpiration(LocalDate.now().minusDays(2));
        saveReturnsArgument();
        when(companyProfileRepository.findById("k1")).thenReturn(Optional.of(
                CompanyProfile.builder().id("k1").userId("u1").companyName("Acme").build()));

        OfferResponse response = service.moderateOffer("o1", "approve", "Conforme");

        assertEquals(OfferStatus.ACTIVE, offer.getStatut());
        assertEquals(LocalDate.now(), offer.getDatePublication());
        assertEquals(LocalDate.now().plusDays(30), offer.getDateExpiration());
        assertEquals("admin1", offer.getModeratorId());
        assertEquals(ModerationAction.APPROVE, offer.getModerationHistory().get(0).getAction());
        assertEquals("Acme", response.getCompanyName());
        verify(userNotificationService).createCandidateNotification(
                eq("u1"), eq("OFFER_APPROVED"), anyString(), anyString(), eq("/company/offers"));
    }

    @Test
    void rejeter_une_offre_transmet_la_raison_a_l_entreprise() {
        loginAs("admin1", "ADMIN");
        Offer offer = givenOffer("o1", "k1", OfferStatus.PENDING_MODERATION);
        saveReturnsArgument();
        when(companyProfileRepository.findById("k1")).thenReturn(Optional.of(
                CompanyProfile.builder().id("k1").userId("u1").build()));

        service.moderateOffer("o1", "REJECT", "Salaire manquant");

        assertEquals(OfferStatus.REJECTED, offer.getStatut());
        assertEquals("Salaire manquant", offer.getModerationComment());
        verify(userNotificationService).createCandidateNotification(
                eq("u1"), eq("OFFER_REJECTED"), anyString(), contains("Salaire manquant"), anyString());
    }

    @Test
    void une_action_de_moderation_inconnue_est_refusee() {
        loginAs("admin1", "ADMIN");
        givenOffer("o1", "k1", OfferStatus.PENDING_MODERATION);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.moderateOffer("o1", "SUPPRIMER", null));

        assertEquals("INVALID_MODERATION_ACTION", ex.getCode());
        verify(offerRepository, never()).save(any());
    }

    @Test
    void un_statut_inconnu_est_refuse_dans_la_mise_a_jour_admin() {
        givenOffer("o1", "k1", OfferStatus.DRAFT);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.updateOfferAdmin("o1", Map.of("statut", "PUBLIEE")));

        assertEquals("INVALID_STATUS", ex.getCode());
    }

    @Test
    void dupliquer_cree_une_copie_en_brouillon_sans_partager_les_listes() {
        Offer source = givenOffer("o1", "k1", OfferStatus.ACTIVE);
        source.setCompetencesRequises(new ArrayList<>(List.of("Java")));
        source.setViewCount(42);
        ArgumentCaptor<Offer> copie = ArgumentCaptor.forClass(Offer.class);
        when(offerRepository.save(copie.capture())).thenAnswer(inv -> inv.getArgument(0));

        service.duplicateOffer("o1");

        assertEquals("[Copie] Développeur Java", copie.getValue().getTitle());
        assertEquals(OfferStatus.DRAFT, copie.getValue().getStatut());
        assertEquals(0, copie.getValue().getViewCount());
        assertEquals(List.of("Java"), copie.getValue().getCompetencesRequises());
        assertNotSame(source.getCompetencesRequises(), copie.getValue().getCompetencesRequises());
    }

    @Test
    void les_statistiques_admin_comptent_les_offres_par_statut() {
        when(offerRepository.findAll()).thenReturn(List.of(
                Offer.builder().statut(OfferStatus.ACTIVE).viewCount(10).build(),
                Offer.builder().statut(OfferStatus.ACTIVE).viewCount(5).build(),
                Offer.builder().statut(OfferStatus.PENDING_MODERATION).build()));
        when(applicationRepository.count()).thenReturn(7L);

        Map<String, Object> stats = service.getAdminStats();

        assertEquals(3L, stats.get("total"));
        assertEquals(2L, stats.get("active"));
        assertEquals(1L, stats.get("pending"));
        assertEquals(0L, stats.get("rejected"));
        assertEquals(15L, stats.get("totalViews"));
        assertEquals(7L, stats.get("totalApplications"));
    }

    // ─── Visibilité et recherche ────────────────────────────────────────────

    @Test
    void un_brouillon_est_invisible_pour_un_candidat_qui_n_a_pas_postule() {
        loginAs("u9", "CANDIDATE");
        givenOffer("o1", "k1", OfferStatus.DRAFT);
        when(candidateService.getCurrentCandidateProfile()).thenReturn(CandidateProfile.builder().id("c9").build());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.getOfferById("o1"));

        assertEquals("OFFER_NOT_FOUND", ex.getCode());
    }

    @Test
    void une_offre_fermee_reste_visible_pour_le_candidat_qui_y_a_postule() {
        loginAs("u1", "CANDIDATE");
        givenOffer("o1", "k1", OfferStatus.EXPIRED);
        CandidateProfile candidat = CandidateProfile.builder().id("c1").build();
        when(candidateService.getCurrentCandidateProfile()).thenReturn(candidat);
        when(applicationRepository.findByCandidateId("c1")).thenReturn(List.of(Application.builder().offerId("o1").build()));
        when(matchingService.calculate(eq(candidat), any(Offer.class))).thenReturn(80);

        OfferResponse response = service.getOfferById("o1");

        assertEquals("o1", response.getId());
        assertEquals(80, response.getMatchingScore());
    }

    @Test
    void la_recherche_ne_propose_que_les_offres_actives_et_echappe_le_mot_cle() {
        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        when(mongoTemplate.count(query.capture(), eq(Offer.class))).thenReturn(1L);
        when(mongoTemplate.find(any(Query.class), eq(Offer.class))).thenReturn(List.of(
                Offer.builder().id("o1").companyId("k1").title("Dev").statut(OfferStatus.ACTIVE).build()));
        when(companyProfileRepository.findAllById(any())).thenReturn(List.of(
                CompanyProfile.builder().id("k1").companyName("Acme").build()));

        Page<OfferResponse> page = service.searchOffers("c++", "java", null, null, "Tunis", PageRequest.of(0, 10));

        String filtre = query.getValue().getQueryObject().toString();
        assertTrue(filtre.contains("ACTIVE"));
        assertTrue(filtre.contains("\\Qc++\\E"), filtre);
        assertEquals(1, page.getTotalElements());
        assertEquals("Acme", page.getContent().get(0).getCompanyName());
    }
}
