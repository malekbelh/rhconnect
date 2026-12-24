package com.rhconnect.service;

import com.rhconnect.dto.response.OfferResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.ModerationHistoryEntry;
import com.rhconnect.model.ModerationHistoryEntry.ModerationAction;
import com.rhconnect.model.Offer;
import com.rhconnect.model.enums.OfferStatus;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.OfferRepository;
import com.rhconnect.security.CurrentUserService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/** Administration des offres (ADMIN) : liste, modération, mise à jour, duplication, statistiques. */
@Service
@RequiredArgsConstructor
public class AdminOfferService {

    private final OfferRepository offerRepository;
    private final ApplicationRepository applicationRepository;
    private final UserNotificationService userNotificationService;
    private final OfferResponseMapper offerResponseMapper;

    @Cacheable(value = "admin_offers", unless = "#result.isEmpty()")
    public List<OfferResponse> getAllOffersForAdmin() {
        List<Offer> offers = offerRepository.findAll(Sort.by(Sort.Direction.DESC, "datePublication"));
        
        // Batch fetch all companies to avoid N+1 queries
        Map<String, CompanyProfile> companies = offerResponseMapper.fetchCompaniesForOffers(offers);
        
        return offers.stream()
                .map(o -> offerResponseMapper.toResponseWithStatsAndCompany(o, companies.get(o.getCompanyId())))
                .collect(Collectors.toList());
    }

    /**
     * Modérer une offre : APPROVE → ACTIVE, REJECT → REJECTED, REQUEST_EDIT → DRAFT
     */
    @CacheEvict(value = {"offers_search", "admin_offers", "my_offers", "offer_by_id"}, allEntries = true)
    public OfferResponse moderateOffer(String offerId, String action, String comment) {
        Offer offer = offerRepository.findById(offerId)
                .orElseThrow(() -> new BusinessException("Offre introuvable", "OFFER_NOT_FOUND"));

        String actorId = CurrentUserService.getCurrentUserId();
        Instant now = Instant.now();

        ModerationAction modAction;
        OfferStatus newStatus;

        switch (action == null ? "" : action.toUpperCase()) {
            case "APPROVE" -> {
                modAction = ModerationAction.APPROVE;
                newStatus = OfferStatus.ACTIVE;
                LocalDate today = LocalDate.now();
                offer.setDatePublication(today);
                if (offer.getDateExpiration() == null || !offer.getDateExpiration().isAfter(today)) {
                    offer.setDateExpiration(today.plusDays(30));
                }
            }
            case "REJECT" -> {
                modAction = ModerationAction.REJECT;
                newStatus = OfferStatus.REJECTED;
            }
            case "REQUEST_EDIT" -> {
                modAction = ModerationAction.REQUEST_EDIT;
                newStatus = OfferStatus.DRAFT;
            }
            default -> throw new BusinessException("Action de modération invalide. Valeurs: APPROVE, REJECT, REQUEST_EDIT", "INVALID_MODERATION_ACTION");
        }

        offer.setStatut(newStatus);
        offer.setModeratorId(actorId);
        offer.setModerationComment(comment);
        offer.setModeratedAt(now);
        offer.setUpdatedAt(now);

        if (offer.getModerationHistory() == null) {
            offer.setModerationHistory(new ArrayList<>());
        }
        offer.getModerationHistory().add(ModerationHistoryEntry.builder()
                .actorId(actorId)
                .action(modAction)
                .comment(comment)
                .timestamp(now)
                .build());

        Offer saved = offerRepository.save(offer);

        // Send notifications based on moderation action
        try {
            CompanyProfile company = offerResponseMapper.resolveCompany(offer.getCompanyId());
            if (company != null && company.getUserId() != null) {
                switch (action.toUpperCase()) {
                    case "APPROVE" ->
                            userNotificationService.createCandidateNotification(
                                    company.getUserId(),
                                    "OFFER_APPROVED",
                                    "Votre offre a été approuvée",
                                    "L'offre \"" + offer.getTitle() + "\" est maintenant publiée et visible aux candidats.",
                                    "/company/offers"
                            );
                    case "REJECT" ->
                            userNotificationService.createCandidateNotification(
                                    company.getUserId(),
                                    "OFFER_REJECTED",
                                    "Votre offre a été rejetée",
                                    "L'offre \"" + offer.getTitle() + "\" a été rejetée. Raison : " + comment,
                                    "/company/offers"
                            );
                    case "REQUEST_EDIT" ->
                            userNotificationService.createCandidateNotification(
                                    company.getUserId(),
                                    "OFFER_MODIFICATIONS_REQUESTED",
                                    "Modifications demandées sur votre offre",
                                    "L'offre \"" + offer.getTitle() + "\" nécessite des corrections. Consultez le détail pour les corrections demandées.",
                                    "/company/offers"
                            );
                }
            }
        } catch (Exception e) {
            // Log but don't fail the operation
            System.err.println("Erreur lors de la création de la notification de modération: " + e.getMessage());
        }

        return offerResponseMapper.toResponseWithStats(saved);
    }

    /**
     * Mise à jour admin : statut, titre, description, etc.
     */
    @CacheEvict(value = {"offers_search", "admin_offers", "my_offers", "offer_by_id"}, allEntries = true)
    public OfferResponse updateOfferAdmin(String offerId, Map<String, Object> body) {
        Offer offer = offerRepository.findById(offerId)
                .orElseThrow(() -> new BusinessException("Offre introuvable", "OFFER_NOT_FOUND"));

        if (body.containsKey("statut")) {
            try {
                offer.setStatut(OfferStatus.valueOf((String) body.get("statut")));
            } catch (IllegalArgumentException e) {
                throw new BusinessException("Statut invalide", "INVALID_STATUS");
            }
        }
        if (body.containsKey("title")) offer.setTitle((String) body.get("title"));
        if (body.containsKey("description")) offer.setDescription((String) body.get("description"));
        if (body.containsKey("moderationComment")) offer.setModerationComment((String) body.get("moderationComment"));
        offer.setUpdatedAt(Instant.now());

        return offerResponseMapper.toResponseWithStats(offerRepository.save(offer));
    }

    /**
     * Dupliquer une offre (clone en DRAFT)
     */
    @CacheEvict(value = {"offers_search", "admin_offers", "my_offers"}, allEntries = true)
    public OfferResponse duplicateOffer(String offerId) {
        Offer source = offerRepository.findById(offerId)
                .orElseThrow(() -> new BusinessException("Offre introuvable", "OFFER_NOT_FOUND"));

        Offer copy = Offer.builder()
                .companyId(source.getCompanyId())
                .title("[Copie] " + source.getTitle())
                .description(source.getDescription())
                .competencesRequises(source.getCompetencesRequises() != null ? new ArrayList<>(source.getCompetencesRequises()) : null)
                .niveauExperience(source.getNiveauExperience())
                .typeContrat(source.getTypeContrat())
                .localisation(source.getLocalisation())
                .salaireMin(source.getSalaireMin())
                .salaireMax(source.getSalaireMax())
                .dateExpiration(source.getDateExpiration())
                .statut(OfferStatus.DRAFT)
                .matchingTags(source.getMatchingTags() != null ? new ArrayList<>(source.getMatchingTags()) : null)
                .viewCount(0)
                .build();

        return offerResponseMapper.toResponseWithStats(offerRepository.save(copy));
    }

    /**
     * Statistiques globales des offres pour le dashboard admin
     */
    @Cacheable(value = "admin_stats", unless = "#result.isEmpty()")
    public Map<String, Object> getAdminStats() {
        List<Offer> allOffers = offerRepository.findAll();
        Map<String, Long> byStatus = allOffers.stream()
                .collect(Collectors.groupingBy(
                        o -> o.getStatut() != null ? o.getStatut().name() : "UNKNOWN",
                        Collectors.counting()));

        long total = allOffers.size();
        long pending = byStatus.getOrDefault(OfferStatus.PENDING_MODERATION.name(), 0L);
        long active = byStatus.getOrDefault(OfferStatus.ACTIVE.name(), 0L);
        long rejected = byStatus.getOrDefault(OfferStatus.REJECTED.name(), 0L);
        long expired = byStatus.getOrDefault(OfferStatus.EXPIRED.name(), 0L);
        long draft = byStatus.getOrDefault(OfferStatus.DRAFT.name(), 0L);
        long unpublished = byStatus.getOrDefault(OfferStatus.UNPUBLISHED.name(), 0L);

        long totalViews = allOffers.stream()
                .mapToLong(o -> o.getViewCount() != null ? o.getViewCount() : 0)
                .sum();
        long totalApplications = applicationRepository.count();

        Map<String, Object> stats = new HashMap<>();
        stats.put("total", total);
        stats.put("pending", pending);
        stats.put("active", active);
        stats.put("rejected", rejected);
        stats.put("expired", expired);
        stats.put("draft", draft);
        stats.put("unpublished", unpublished);
        stats.put("totalViews", totalViews);
        stats.put("totalApplications", totalApplications);
        return stats;
    }
}
