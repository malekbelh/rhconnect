package com.rhconnect.service;

import com.rhconnect.dto.response.OfferResponse;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.Offer;
import com.rhconnect.model.User;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Construit les OfferResponse, partagés par OfferService (entreprises, candidats) et AdminOfferService. */
@Component
@RequiredArgsConstructor
public class OfferResponseMapper {

    private final CompanyProfileRepository companyProfileRepository;
    private final ApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final MatchingService matchingService;

    private Instant resolveCreatedAt(Offer o) {
        if (o.getCreatedAt() != null) {
            return o.getCreatedAt();
        }
        if (o.getDatePublication() != null) {
            return o.getDatePublication().atStartOfDay(ZoneId.systemDefault()).toInstant();
        }
        return Instant.now();
    }

    public LocalDate resolveDateExpiration(Offer o, LocalDate datePublication) {
        if (o.getDateExpiration() == null) {
            return null;
        }
        if (datePublication != null && !o.getDateExpiration().isAfter(datePublication)) {
            return datePublication.plusDays(30);
        }
        return o.getDateExpiration();
    }

    public CompanyProfile resolveCompany(String companyId) {
        if (companyId == null || companyId.isBlank()) return null;
        return companyProfileRepository.findById(companyId)
                .or(() -> companyProfileRepository.findByUserId(companyId))
                .orElse(null);
    }

    private String resolveCompanyName(String companyId) {
        if (companyId == null || companyId.isBlank()) return null;
        CompanyProfile cp = resolveCompany(companyId);
        if (cp != null && cp.getCompanyName() != null && !cp.getCompanyName().isBlank()) {
            return cp.getCompanyName();
        }
        try {
            return userRepository.findById(companyId)
                    .map(u -> u.getEmail() != null ? u.getEmail() : null)
                    .orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    private int countApplications(String offerId) {
        return offerId != null ? applicationRepository.findByOfferId(offerId).size() : 0;
    }

    /**
     * Batch fetch all companies for a list of offers to avoid N+1 queries
     */
    public Map<String, CompanyProfile> fetchCompaniesForOffers(List<Offer> offers) {
        if (offers == null || offers.isEmpty()) {
            return new HashMap<>();
        }
        
        Set<String> companyIds = offers.stream()
                .map(Offer::getCompanyId)
                .filter(id -> id != null && !id.isBlank())
                .collect(Collectors.toSet());
        
        if (companyIds.isEmpty()) {
            return new HashMap<>();
        }

        Map<String, CompanyProfile> result = new HashMap<>();

        // 1. By CompanyProfile ID
        List<CompanyProfile> byId = companyProfileRepository.findAllById(companyIds);
        for (CompanyProfile cp : byId) {
            if (cp.getId() != null) result.put(cp.getId(), cp);
            if (cp.getUserId() != null) result.put(cp.getUserId(), cp);
        }

        // 2. By CompanyProfile userId for any remaining IDs
        Set<String> remainingIds = companyIds.stream()
                .filter(id -> !result.containsKey(id))
                .collect(Collectors.toSet());

        if (!remainingIds.isEmpty()) {
            List<CompanyProfile> byUserId = companyProfileRepository.findByUserIdIn(remainingIds);
            for (CompanyProfile cp : byUserId) {
                if (cp.getId() != null) result.put(cp.getId(), cp);
                if (cp.getUserId() != null) result.put(cp.getUserId(), cp);
            }
        }

        return result;
    }

    /**
     * Map Offer to OfferResponse with full company details enrichment
     */
    public OfferResponse toResponseWithCompany(Offer o, CompanyProfile company, boolean addMatching, CandidateProfile candidateProfile) {
        if (company == null && o.getCompanyId() != null) {
            company = resolveCompany(o.getCompanyId());
        }
        String compName = company != null && company.getCompanyName() != null && !company.getCompanyName().isBlank()
                ? company.getCompanyName()
                : resolveCompanyName(o.getCompanyId());

        Integer score = null;
        if (addMatching && candidateProfile != null) {
            score = matchingService.calculate(candidateProfile, o);
        }
        
        return OfferResponse.builder()
                .id(o.getId())
                .companyId(o.getCompanyId())
                .companyName(compName)
                .companySector(company != null ? company.getIndustry() : null)
                .companyDescription(company != null ? company.getDescription() : null)
                .companyAddress(company != null ? company.getAddress() : null)
                .companyLogoFileId(company != null ? company.getLogoFileId() : null)
                .companyWebsite(company != null ? company.getWebsite() : null)
                .title(o.getTitle())
                .description(o.getDescription())
                .competencesRequises(o.getCompetencesRequises())
                .niveauExperience(o.getNiveauExperience())
                .typeContrat(o.getTypeContrat())
                .localisation(o.getLocalisation())
                .salaireMin(o.getSalaireMin())
                .salaireMax(o.getSalaireMax())
                .datePublication(o.getDatePublication())
                .dateExpiration(resolveDateExpiration(o, o.getDatePublication()))
                .createdAt(resolveCreatedAt(o))
                .updatedAt(o.getUpdatedAt() != null ? o.getUpdatedAt() : resolveCreatedAt(o))
                .statut(o.getStatut())
                .moderatorId(o.getModeratorId())
                .moderatorEmail(o.getModeratorId() != null ? resolveModeratorEmail(o.getModeratorId()) : null)
                .moderatorName(o.getModeratorId() != null ? resolveModeratorName(o.getModeratorId()) : null)
                .moderationComment(o.getModerationComment())
                .moderatedAt(o.getModeratedAt())
                .moderationHistory(o.getModerationHistory() != null ? o.getModerationHistory() : new ArrayList<>())
                .matchingTags(o.getMatchingTags())
                .matchingScore(score)
                .viewCount(o.getViewCount())
                .applyCount(countApplications(o.getId()))
                .candidatureCount(countApplications(o.getId()))
                .build();
    }

    public OfferResponse toResponse(Offer o, boolean addMatching, CandidateProfile candidateProfile) {
        Integer score = null;
        if (addMatching && candidateProfile != null) {
            score = matchingService.calculate(candidateProfile, o);
        }
        return OfferResponse.builder()
                .id(o.getId())
                .companyId(o.getCompanyId())
                .companyName(resolveCompanyName(o.getCompanyId()))
                .title(o.getTitle())
                .description(o.getDescription())
                .competencesRequises(o.getCompetencesRequises())
                .niveauExperience(o.getNiveauExperience())
                .typeContrat(o.getTypeContrat())
                .localisation(o.getLocalisation())
                .salaireMin(o.getSalaireMin())
                .salaireMax(o.getSalaireMax())
                .datePublication(o.getDatePublication())
                .dateExpiration(resolveDateExpiration(o, o.getDatePublication()))
                .createdAt(resolveCreatedAt(o))
                .updatedAt(o.getUpdatedAt() != null ? o.getUpdatedAt() : resolveCreatedAt(o))
                .statut(o.getStatut())
                .matchingTags(o.getMatchingTags())
                .matchingScore(score)
                .viewCount(o.getViewCount())
                .build();
    }

    public OfferResponse toResponseWithStats(Offer o) {
        CompanyProfile company = resolveCompany(o.getCompanyId());
        String compName = company != null && company.getCompanyName() != null && !company.getCompanyName().isBlank()
                ? company.getCompanyName()
                : resolveCompanyName(o.getCompanyId());

        return OfferResponse.builder()
                .id(o.getId())
                .companyId(o.getCompanyId())
                .companyName(compName)
                .companySector(company != null ? company.getIndustry() : null)
                .companyDescription(company != null ? company.getDescription() : null)
                .companyAddress(company != null ? company.getAddress() : null)
                .companyLogoFileId(company != null ? company.getLogoFileId() : null)
                .companyWebsite(company != null ? company.getWebsite() : null)
                .title(o.getTitle())
                .description(o.getDescription())
                .competencesRequises(o.getCompetencesRequises())
                .niveauExperience(o.getNiveauExperience())
                .typeContrat(o.getTypeContrat())
                .localisation(o.getLocalisation())
                .salaireMin(o.getSalaireMin())
                .salaireMax(o.getSalaireMax())
                .datePublication(o.getDatePublication())
                .dateExpiration(resolveDateExpiration(o, o.getDatePublication()))
                .createdAt(resolveCreatedAt(o))
                .updatedAt(o.getUpdatedAt() != null ? o.getUpdatedAt() : resolveCreatedAt(o))
                .statut(o.getStatut())
                .matchingTags(o.getMatchingTags())
                .moderatorId(o.getModeratorId())
                .moderatorEmail(resolveModeratorEmail(o.getModeratorId()))
                .moderatorName(resolveModeratorName(o.getModeratorId()))
                .moderationComment(o.getModerationComment())
                .moderatedAt(o.getModeratedAt())
                .moderationHistory(o.getModerationHistory())
                .viewCount(o.getViewCount())
                .candidatureCount(countApplications(o.getId()))
                .build();
    }

    /**
     * Map Offer to OfferResponse with full company details and stats (for admin endpoints)
     */
    public OfferResponse toResponseWithStatsAndCompany(Offer o, CompanyProfile company) {
        if (company == null && o.getCompanyId() != null) {
            company = resolveCompany(o.getCompanyId());
        }
        String compName = company != null && company.getCompanyName() != null && !company.getCompanyName().isBlank()
                ? company.getCompanyName()
                : resolveCompanyName(o.getCompanyId());

        return OfferResponse.builder()
                .id(o.getId())
                .companyId(o.getCompanyId())
                .companyName(compName)
                .companySector(company != null ? company.getIndustry() : null)
                .companyDescription(company != null ? company.getDescription() : null)
                .companyAddress(company != null ? company.getAddress() : null)
                .companyLogoFileId(company != null ? company.getLogoFileId() : null)
                .companyWebsite(company != null ? company.getWebsite() : null)
                .title(o.getTitle())
                .description(o.getDescription())
                .competencesRequises(o.getCompetencesRequises())
                .niveauExperience(o.getNiveauExperience())
                .typeContrat(o.getTypeContrat())
                .localisation(o.getLocalisation())
                .salaireMin(o.getSalaireMin())
                .salaireMax(o.getSalaireMax())
                .datePublication(o.getDatePublication())
                .dateExpiration(resolveDateExpiration(o, o.getDatePublication()))
                .createdAt(resolveCreatedAt(o))
                .updatedAt(o.getUpdatedAt() != null ? o.getUpdatedAt() : resolveCreatedAt(o))
                .statut(o.getStatut())
                .matchingTags(o.getMatchingTags())
                .moderatorId(o.getModeratorId())
                .moderatorEmail(resolveModeratorEmail(o.getModeratorId()))
                .moderatorName(resolveModeratorName(o.getModeratorId()))
                .moderationComment(o.getModerationComment())
                .moderatedAt(o.getModeratedAt())
                .moderationHistory(o.getModerationHistory())
                .viewCount(o.getViewCount())
                .candidatureCount(countApplications(o.getId()))
                .build();
    }

    private String resolveModeratorEmail(String moderatorId) {
        if (moderatorId == null || moderatorId.isBlank()) {
            return null;
        }
        try {
            User moderator = userRepository.findById(moderatorId).orElse(null);
            return moderator != null ? moderator.getEmail() : null;
        } catch (Exception e) {
            System.err.println("Erreur lors de la résolution de l'email du modérateur: " + e.getMessage());
            return null;
        }
    }

    private String resolveModeratorName(String moderatorId) {
        if (moderatorId == null || moderatorId.isBlank()) {
            return null;
        }
        try {
            User moderator = userRepository.findById(moderatorId).orElse(null);
            if (moderator != null) {
                // For now, use email as name since User model doesn't have firstName/lastName
                // Admin's name is stored in email
                return moderator.getEmail() != null ? moderator.getEmail().split("@")[0] : "Admin";
            }
            return null;
        } catch (Exception e) {
            System.err.println("Erreur lors de la résolution du nom du modérateur: " + e.getMessage());
            return null;
        }
    }
}
