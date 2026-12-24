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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Y2 : tests unitaires d'AdminOfferService (modération, mise à jour admin, duplication, statistiques), sortis d'OfferServiceTest. */
@ExtendWith(MockitoExtension.class)
class AdminOfferServiceTest {

    @Mock private OfferRepository offerRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @Mock private ApplicationRepository applicationRepository;
    @Mock private UserRepository userRepository;
    @Mock private MatchingService matchingService;
    @Mock private UserNotificationService userNotificationService;
    private AdminOfferService service;

    /** Le vrai mapper, sur les mêmes mocks : les réponses sont construites comme en production. */
    @BeforeEach
    void setUp() {
        OfferResponseMapper mapper = new OfferResponseMapper(companyProfileRepository, applicationRepository, userRepository, matchingService);
        service = new AdminOfferService(offerRepository, applicationRepository, userNotificationService, mapper);
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(String userId, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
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
}
