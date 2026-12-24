package com.rhconnect.service;

import com.rhconnect.audit.Audit;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.ModerationHistoryEntry;
import com.rhconnect.model.Offer;
import com.rhconnect.model.enums.OfferStatus;
import com.rhconnect.model.enums.Role;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.OfferRepository;
import com.rhconnect.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Service pour modérer les offres d'emploi avant publication.
 * Workflow: DRAFT → PENDING_MODERATION → ACTIVE ou REJECTED
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OfferModerationService {

    private final OfferRepository offerRepository;
    private final CompanyProfileRepository companyProfileRepository;
    private final AdminOfferService adminOfferService;
    private final UserNotificationService userNotificationService;

    /**
     * Soumet une offre pour modération (DRAFT, REJECTED ou UNPUBLISHED → PENDING_MODERATION).
     * Seule l'entreprise propriétaire (ou un ADMIN) peut soumettre.
     */
    @Audit(action = "OFFER_SUBMIT_MODERATION", entityType = "Offer", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public Offer submitForModeration(String offerId) {
        Offer offer = findOffer(offerId);
        checkOwnership(offer);

        if (offer.getStatut() != OfferStatus.DRAFT
                && offer.getStatut() != OfferStatus.REJECTED
                && offer.getStatut() != OfferStatus.UNPUBLISHED) {
            throw new BusinessException("Seules les offres en brouillon, rejetées ou dépubliées peuvent être soumises", "INVALID_STATUS");
        }

        offer.setStatut(OfferStatus.PENDING_MODERATION);
        offer.setUpdatedAt(Instant.now());
        if (offer.getModerationHistory() == null) {
            offer.setModerationHistory(new ArrayList<>());
        }
        offer.getModerationHistory().add(ModerationHistoryEntry.builder()
                .actorId(CurrentUserService.getCurrentUserId())
                .action(ModerationHistoryEntry.ModerationAction.SUBMIT)
                .comment("Offre soumise pour modération")
                .timestamp(Instant.now())
                .build());
        Offer saved = offerRepository.save(offer);

        userNotificationService.createAdminNotification(
                "OFFER_SUBMITTED",
                "Offre à modérer",
                "L'offre \"" + offer.getTitle() + "\" attend votre validation.",
                "/admin/offers");
        log.info("Offre {} soumise pour modération", offerId);
        return saved;
    }

    /** Approuve une offre en attente (PENDING_MODERATION → ACTIVE). */
    @Audit(action = "OFFER_APPROVE", entityType = "Offer", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public Offer approveOffer(String offerId, String approvalComment) {
        if (findOffer(offerId).getStatut() != OfferStatus.PENDING_MODERATION) {
            throw new BusinessException("Seules les offres en attente de modération peuvent être approuvées", "INVALID_STATUS");
        }
        adminOfferService.moderateOffer(offerId, "APPROVE", approvalComment != null ? approvalComment : "Offre approuvée");
        return findOffer(offerId);
    }

    /** Rejette une offre en attente ou publiée (→ REJECTED). L'entreprise peut la corriger et la resoumettre. */
    @Audit(action = "OFFER_REJECT", entityType = "Offer", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public Offer rejectOffer(String offerId, String rejectionReason) {
        if (rejectionReason == null || rejectionReason.isBlank()) {
            throw new BusinessException("La raison du rejet est obligatoire", "MISSING_REJECTION_REASON");
        }
        OfferStatus statut = findOffer(offerId).getStatut();
        if (statut != OfferStatus.PENDING_MODERATION && statut != OfferStatus.ACTIVE) {
            throw new BusinessException("Seules les offres en modération ou publiées peuvent être rejetées", "INVALID_STATUS");
        }
        adminOfferService.moderateOffer(offerId, "REJECT", rejectionReason);
        return findOffer(offerId);
    }

    /**
     * Récupère les offres en attente de modération (pour les admins/modérateurs)
     */
    public Page<Offer> getPendingModerations(Pageable pageable) {
        return offerRepository.findByStatut(OfferStatus.PENDING_MODERATION, pageable);
    }

    /**
     * Récupère l'historique de modération d'une offre (équipe ou entreprise propriétaire)
     */
    public List<ModerationHistoryEntry> getModerationHistory(String offerId) {
        Offer offer = findOffer(offerId);
        if (!CurrentUserService.hasRole(Role.RECRUITER)) {
            checkOwnership(offer);
        }
        return offer.getModerationHistory() != null ? offer.getModerationHistory() : List.of();
    }

    private Offer findOffer(String offerId) {
        return offerRepository.findById(offerId)
                .orElseThrow(() -> new BusinessException("Offre introuvable", "OFFER_NOT_FOUND"));
    }

    private void checkOwnership(Offer offer) {
        if (CurrentUserService.hasRole(Role.ADMIN)) return;
        boolean owner = companyProfileRepository.findByUserId(CurrentUserService.getCurrentUserId())
                .map(cp -> cp.getId().equals(offer.getCompanyId()))
                .orElse(false);
        if (!owner) {
            throw new BusinessException("Accès refusé : vous n'êtes pas propriétaire de cette offre", "FORBIDDEN");
        }
    }
}
