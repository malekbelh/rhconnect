package com.rhconnect.service;

import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.ModerationHistoryEntry;
import com.rhconnect.model.ModerationHistoryEntry.ModerationAction;
import com.rhconnect.model.Offer;
import com.rhconnect.model.enums.OfferStatus;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.OfferRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Modération des offres : qui peut soumettre, depuis quel statut, et ce que l'historique garde. */
@ExtendWith(MockitoExtension.class)
class OfferModerationServiceTest {

    @Mock private OfferRepository offerRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @Mock private OfferService offerService;
    @Mock private UserNotificationService userNotificationService;
    @InjectMocks private OfferModerationService service;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(String userId, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private void loginAsCompany(String userId, String companyId) {
        loginAs(userId, "COMPANY");
        when(companyProfileRepository.findByUserId(userId)).thenReturn(Optional.of(
                CompanyProfile.builder().id(companyId).userId(userId).build()));
    }

    private Offer givenOffer(OfferStatus statut) {
        Offer offer = Offer.builder().id("o1").companyId("k1").title("Développeur Java").statut(statut).build();
        when(offerRepository.findById("o1")).thenReturn(Optional.of(offer));
        return offer;
    }

    // ─── Soumission ─────────────────────────────────────────────────────────

    @ParameterizedTest
    @EnumSource(value = OfferStatus.class, names = {"DRAFT", "REJECTED", "UNPUBLISHED"})
    void soumettre_met_l_offre_en_attente_trace_l_action_et_previent_les_admins(OfferStatus depart) {
        loginAsCompany("u1", "k1");
        Offer offer = givenOffer(depart);
        when(offerRepository.save(any(Offer.class))).thenAnswer(inv -> inv.getArgument(0));

        Offer saved = service.submitForModeration("o1");

        assertEquals(OfferStatus.PENDING_MODERATION, saved.getStatut());
        assertEquals(1, offer.getModerationHistory().size());
        ModerationHistoryEntry trace = offer.getModerationHistory().get(0);
        assertEquals(ModerationAction.SUBMIT, trace.getAction());
        assertEquals("u1", trace.getActorId());
        verify(userNotificationService).createAdminNotification(
                eq("OFFER_SUBMITTED"), anyString(), contains("Développeur Java"), eq("/admin/offers"));
    }

    @Test
    void une_ancienne_offre_sans_historique_peut_etre_soumise() {
        loginAs("admin", "ADMIN");
        Offer offer = givenOffer(OfferStatus.DRAFT);
        offer.setModerationHistory(null);
        when(offerRepository.save(any(Offer.class))).thenAnswer(inv -> inv.getArgument(0));

        assertEquals(1, service.submitForModeration("o1").getModerationHistory().size());
    }

    @ParameterizedTest
    @EnumSource(value = OfferStatus.class, names = {"PENDING_MODERATION", "ACTIVE", "EXPIRED"})
    void une_offre_deja_soumise_publiee_ou_expiree_n_est_pas_resoumise(OfferStatus statut) {
        loginAsCompany("u1", "k1");
        givenOffer(statut);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.submitForModeration("o1"));

        assertEquals("INVALID_STATUS", ex.getCode());
        verify(offerRepository, never()).save(any());
        verifyNoInteractions(userNotificationService);
    }

    @Test
    void une_entreprise_ne_soumet_pas_l_offre_d_une_autre() {
        loginAsCompany("u2", "k2");
        Offer offer = givenOffer(OfferStatus.DRAFT);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.submitForModeration("o1"));

        assertEquals("FORBIDDEN", ex.getCode());
        assertEquals(OfferStatus.DRAFT, offer.getStatut());
        verify(offerRepository, never()).save(any());
    }

    @Test
    void un_compte_sans_profil_entreprise_ne_soumet_rien() {
        loginAs("u3", "COMPANY");
        when(companyProfileRepository.findByUserId("u3")).thenReturn(Optional.empty());
        givenOffer(OfferStatus.DRAFT);

        assertEquals("FORBIDDEN",
                assertThrows(BusinessException.class, () -> service.submitForModeration("o1")).getCode());
    }

    @Test
    void soumettre_une_offre_inconnue_renvoie_introuvable() {
        when(offerRepository.findById("x")).thenReturn(Optional.empty());

        assertEquals("OFFER_NOT_FOUND",
                assertThrows(BusinessException.class, () -> service.submitForModeration("x")).getCode());
    }

    // ─── Décision ───────────────────────────────────────────────────────────

    @Test
    void approuver_transmet_le_commentaire_ou_un_texte_par_defaut() {
        Offer offer = givenOffer(OfferStatus.PENDING_MODERATION);

        assertSame(offer, service.approveOffer("o1", "Très bien"));
        service.approveOffer("o1", null);

        verify(offerService).moderateOffer("o1", "APPROVE", "Très bien");
        verify(offerService).moderateOffer("o1", "APPROVE", "Offre approuvée");
    }

    @Test
    void seule_une_offre_en_attente_peut_etre_approuvee() {
        givenOffer(OfferStatus.DRAFT);

        assertEquals("INVALID_STATUS",
                assertThrows(BusinessException.class, () -> service.approveOffer("o1", "ok")).getCode());
        verifyNoInteractions(offerService);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void un_rejet_exige_une_raison(String raison) {
        assertEquals("MISSING_REJECTION_REASON",
                assertThrows(BusinessException.class, () -> service.rejectOffer("o1", raison)).getCode());
        verifyNoInteractions(offerService);
    }

    @ParameterizedTest
    @EnumSource(value = OfferStatus.class, names = {"PENDING_MODERATION", "ACTIVE"})
    void une_offre_en_attente_ou_publiee_peut_etre_rejetee(OfferStatus statut) {
        Offer offer = givenOffer(statut);

        assertSame(offer, service.rejectOffer("o1", "Salaire manquant"));

        verify(offerService).moderateOffer("o1", "REJECT", "Salaire manquant");
    }

    @Test
    void un_brouillon_ne_peut_pas_etre_rejete() {
        givenOffer(OfferStatus.DRAFT);

        assertEquals("INVALID_STATUS",
                assertThrows(BusinessException.class, () -> service.rejectOffer("o1", "raison")).getCode());
        verifyNoInteractions(offerService);
    }

    // ─── Consultation ───────────────────────────────────────────────────────

    @Test
    void la_file_de_moderation_ne_contient_que_les_offres_en_attente() {
        PageRequest page = PageRequest.of(0, 10);
        Page<Offer> attendu = new PageImpl<>(List.of(Offer.builder().id("o1").build()));
        when(offerRepository.findByStatut(OfferStatus.PENDING_MODERATION, page)).thenReturn(attendu);

        assertSame(attendu, service.getPendingModerations(page));
    }

    @Test
    void l_historique_est_lisible_par_un_recruteur_et_par_l_entreprise_proprietaire() {
        Offer offer = givenOffer(OfferStatus.REJECTED);
        offer.setModerationHistory(new ArrayList<>(List.of(
                ModerationHistoryEntry.builder().action(ModerationAction.SUBMIT).build())));

        loginAs("r1", "RECRUITER");
        assertEquals(1, service.getModerationHistory("o1").size());
        loginAsCompany("u1", "k1");
        assertEquals(1, service.getModerationHistory("o1").size());
    }

    @Test
    void l_historique_est_cache_aux_autres_entreprises() {
        givenOffer(OfferStatus.REJECTED);
        loginAsCompany("u2", "k2");

        assertEquals("FORBIDDEN",
                assertThrows(BusinessException.class, () -> service.getModerationHistory("o1")).getCode());
    }

    @Test
    void une_offre_sans_historique_renvoie_une_liste_vide() {
        givenOffer(OfferStatus.DRAFT).setModerationHistory(null);
        loginAs("admin", "ADMIN");

        assertTrue(service.getModerationHistory("o1").isEmpty());
    }
}
