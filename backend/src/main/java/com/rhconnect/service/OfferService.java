package com.rhconnect.service;

import com.rhconnect.audit.Audit;
import com.rhconnect.dto.request.CreateOfferRequest;
import com.rhconnect.dto.request.UpdateOfferRequest;
import com.rhconnect.dto.response.OfferResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.Offer;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.NiveauExperience;
import com.rhconnect.model.enums.OfferStatus;
import com.rhconnect.model.enums.Role;
import com.rhconnect.model.enums.TypeContrat;
import com.rhconnect.model.enums.VerificationStatus;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.OfferRepository;
import com.rhconnect.repository.UserRepository;
import com.rhconnect.security.CurrentUserService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;



@Service
@RequiredArgsConstructor
public class OfferService {

    private final OfferRepository offerRepository;
    private final CompanyProfileRepository companyProfileRepository;
    private final ApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final MongoTemplate mongoTemplate;
    private final CandidateService candidateService;
    private final OfferResponseMapper offerResponseMapper;

    @Cacheable(value = "offers_search", key = "#keyword + '-' + #competence + '-' + #niveauExperience + '-' + #typeContrat + '-' + #localisation + '-' + #pageable.pageNumber", unless = "#result.isEmpty()")
    public Page<OfferResponse> searchOffers(String keyword, String competence, NiveauExperience niveauExperience,
                                            TypeContrat typeContrat, String localisation, Pageable pageable) {
        Query query = new Query();
        List<Criteria> criteriaList = new ArrayList<>();

        criteriaList.add(Criteria.where("statut").is(OfferStatus.ACTIVE));
        // Même règle que Offer.isOpen() : les offres expirées ne sont plus proposées
        criteriaList.add(new Criteria().orOperator(
                Criteria.where("dateExpiration").is(null),
                Criteria.where("dateExpiration").gte(LocalDate.now())
        ));

        if (keyword != null && !keyword.isBlank()) {
            criteriaList.add(new Criteria().orOperator(
                    Criteria.where("title").regex(Pattern.quote(keyword), "i"),
                    Criteria.where("description").regex(Pattern.quote(keyword), "i")
            ));
        }

        if (competence != null && !competence.isBlank()) {
            criteriaList.add(Criteria.where("competencesRequises").regex(Pattern.quote(competence), "i"));
        }

        if (niveauExperience != null) {
            criteriaList.add(Criteria.where("niveauExperience").is(niveauExperience));
        }

        if (typeContrat != null) {
            criteriaList.add(Criteria.where("typeContrat").is(typeContrat));
        }

        if (localisation != null && !localisation.isBlank()) {
            criteriaList.add(Criteria.where("localisation").regex(Pattern.quote(localisation), "i"));
        }

        if (!criteriaList.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(criteriaList));
        }

        long total = mongoTemplate.count(query, Offer.class);
        query.with(pageable);

        List<Offer> offers = mongoTemplate.find(query, Offer.class);
        
        // Batch fetch all companies to avoid N+1 queries
        Map<String, CompanyProfile> companies = offerResponseMapper.fetchCompaniesForOffers(offers);
        
        boolean isCandidate = isCurrentUserCandidate();
        CandidateProfile candidateProfile = isCandidate ? candidateService.getCurrentCandidateProfile() : null;

        List<OfferResponse> responses = offers.stream()
                .map(o -> offerResponseMapper.toResponseWithCompany(o, companies.get(o.getCompanyId()), isCandidate, candidateProfile))
                .toList();

        return new PageImpl<>(responses, pageable, total);
    }

    // Pas de cache : la réponse dépend de l'utilisateur (visibilité, score de matching)
    public OfferResponse getOfferById(String id) {
        Offer offer = offerRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Offre introuvable", "OFFER_NOT_FOUND"));
        checkVisibility(offer);

        // Fetch company details
        CompanyProfile company = offer.getCompanyId() != null 
                ? offerResponseMapper.resolveCompany(offer.getCompanyId())
                : null;
        
        boolean isCandidate = isCurrentUserCandidate();
        CandidateProfile candidateProfile = isCandidate ? candidateService.getCurrentCandidateProfile() : null;
        return offerResponseMapper.toResponseWithCompany(offer, company, isCandidate, candidateProfile);
    }

    @CacheEvict(value = {"offers_search", "my_offers", "admin_offers"}, allEntries = true)
    @Audit(action = "OFFER_CREATE", entityType = "Offer")
    public OfferResponse createOffer(CreateOfferRequest request, String companyIdFromAdmin) {
        validateSalary(request.getSalaireMin(), request.getSalaireMax());
        validateExpiration(request.getDateExpiration());

        String currentUserId = CurrentUserService.getCurrentUserId();
        boolean isAdmin = isCurrentUserAdmin();

        String companyId;
        if (isAdmin) {
            companyId = companyIdFromAdmin;
            if (companyId == null || companyId.isBlank()) {
                throw new BusinessException("companyId requis pour ADMIN", "COMPANY_ID_REQUIRED");
            }
        } else {
            CompanyProfile companyProfile = companyProfileRepository.findByUserId(currentUserId)
                    .orElseThrow(() -> new BusinessException("Profil entreprise introuvable", "COMPANY_PROFILE_NOT_FOUND"));

            boolean isVerified = companyProfile.getVerifiedStatus() == VerificationStatus.VALIDE;
            if (!isVerified) {
                isVerified = userRepository.findById(currentUserId).map(User::isVerified).orElse(false);
            }
            if (!isVerified) {
                throw new BusinessException(
                    "Votre entreprise est actuellement en cours de vérification. Vous ne pouvez publier d'offres d'emploi qu'une fois votre compte validé par un administrateur.",
                    "COMPANY_NOT_VERIFIED",
                    403
                );
            }

            companyId = companyProfile.getId();
        }

        OfferStatus statut;
        LocalDate datePublication;

        if (isAdmin) {
            statut = request.getStatut() != null ? request.getStatut() : OfferStatus.DRAFT;
            datePublication = (statut == OfferStatus.ACTIVE) ? LocalDate.now() : null;
        } else {
            // Les entreprises créent les offres en DRAFT, puis les soumettent pour modération
            statut = OfferStatus.DRAFT;
            datePublication = null;
        }

        Instant now = Instant.now();
        Offer offer = Offer.builder()
                .companyId(companyId)
                .title(request.getTitle())
                .description(request.getDescription())
                .competencesRequises(request.getCompetencesRequises())
                .niveauExperience(request.getNiveauExperience())
                .typeContrat(request.getTypeContrat())
                .localisation(request.getLocalisation())
                .salaireMin(request.getSalaireMin())
                .salaireMax(request.getSalaireMax())
                .datePublication(datePublication)
                .dateExpiration(request.getDateExpiration())
                .statut(statut)
                .matchingTags(request.getMatchingTags())
                .viewCount(0)
                .createdAt(now)
                .updatedAt(now)
                .build();

        return offerResponseMapper.toResponse(offerRepository.save(offer), false, null);
    }

    // Pas de cache : la réponse dépend de l'utilisateur
    public List<OfferResponse> getMyOffers() {
        String currentUserId = CurrentUserService.getCurrentUserId();
        CompanyProfile companyProfile = companyProfileRepository.findByUserId(currentUserId)
                .orElseThrow(() -> new BusinessException("Profil entreprise introuvable", "COMPANY_PROFILE_NOT_FOUND"));
        List<Offer> offers = offerRepository.findByCompanyId(companyProfile.getId());
        
        // Company data is always the same for "my offers", so we can pass it directly
        return offers.stream()
                .map(o -> offerResponseMapper.toResponseWithCompany(o, companyProfile, false, null))
                .toList();
    }

    @CacheEvict(value = {"offers_search", "my_offers", "offer_by_id", "admin_offers"}, allEntries = true)
    @Audit(action = "OFFER_UPDATE", entityType = "Offer", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public OfferResponse updateOffer(String id, UpdateOfferRequest request) {
        Offer offer = offerRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Offre introuvable", "OFFER_NOT_FOUND"));

        checkOwnership(offer);

        validateSalary(
                request.getSalaireMin() != null ? request.getSalaireMin() : offer.getSalaireMin(),
                request.getSalaireMax() != null ? request.getSalaireMax() : offer.getSalaireMax());
        // Une date déjà passée et inchangée n'empêche pas de modifier le reste de l'offre
        if (request.getDateExpiration() != null && !request.getDateExpiration().equals(offer.getDateExpiration())
                && !request.getDateExpiration().equals(offerResponseMapper.resolveDateExpiration(offer, offer.getDatePublication()))) {
            validateExpiration(request.getDateExpiration());
        }
        applyCompanyStatus(offer, request.getStatut());

        if (request.getTitle() != null) offer.setTitle(request.getTitle());
        if (request.getDescription() != null) offer.setDescription(request.getDescription());
        if (request.getCompetencesRequises() != null) offer.setCompetencesRequises(request.getCompetencesRequises());
        if (request.getNiveauExperience() != null) offer.setNiveauExperience(request.getNiveauExperience());
        if (request.getTypeContrat() != null) offer.setTypeContrat(request.getTypeContrat());
        if (request.getLocalisation() != null) offer.setLocalisation(request.getLocalisation());
        if (request.getSalaireMin() != null) offer.setSalaireMin(request.getSalaireMin());
        if (request.getSalaireMax() != null) offer.setSalaireMax(request.getSalaireMax());
        if (request.getDateExpiration() != null) offer.setDateExpiration(request.getDateExpiration());
        if (request.getMatchingTags() != null) offer.setMatchingTags(request.getMatchingTags());
        offer.setUpdatedAt(Instant.now());

        return offerResponseMapper.toResponse(offerRepository.save(offer), false, null);
    }

    @CacheEvict(value = {"offers_search", "my_offers", "offer_by_id", "admin_offers"}, allEntries = true)
    @Audit(action = "OFFER_DELETE", entityType = "Offer", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public void deleteOffer(String id) {
        Offer offer = offerRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Offre introuvable", "OFFER_NOT_FOUND"));
        checkOwnership(offer);
        offerRepository.delete(offer);
    }


    // ─── Private helpers ───────────────────────────────────────────────────────

    private void checkOwnership(Offer offer) {
        if (isCurrentUserAdmin()) return;
        String currentUserId = CurrentUserService.getCurrentUserId();
        CompanyProfile companyProfile = companyProfileRepository.findByUserId(currentUserId)
                .orElseThrow(() -> new BusinessException("Profil entreprise introuvable", "COMPANY_PROFILE_NOT_FOUND"));
        if (!offer.getCompanyId().equals(companyProfile.getId())) {
            throw new BusinessException("Accès refusé: vous n'êtes pas propriétaire de cette offre", "FORBIDDEN");
        }
    }

    /** Une offre non publiée ou expirée n'est visible que de l'équipe, de son entreprise et des candidats y ayant postulé. */
    private void checkVisibility(Offer offer) {
        if (offer.isOpen() || isCurrentUserAdmin() || hasRole(Role.RECRUITER)) return;

        String userId = CurrentUserService.getCurrentUserId();
        if (hasRole(Role.COMPANY) && companyProfileRepository.findByUserId(userId)
                .map(cp -> cp.getId().equals(offer.getCompanyId())).orElse(false)) {
            return;
        }
        if (isCurrentUserCandidate()) {
            String profileId = candidateService.getCurrentCandidateProfile().getId();
            if (applicationRepository.findByCandidateId(profileId).stream()
                    .anyMatch(a -> offer.getId().equals(a.getOfferId()))) {
                return;
            }
        }
        throw new BusinessException("Offre introuvable", "OFFER_NOT_FOUND");
    }

    private void validateSalary(Integer min, Integer max) {
        if ((min != null && min < 0) || (max != null && max < 0)) {
            throw new BusinessException("Le salaire ne peut pas être négatif", "INVALID_SALARY", 400);
        }
        if (min != null && max != null && min > max) {
            throw new BusinessException("Le salaire minimum doit être inférieur ou égal au salaire maximum", "INVALID_SALARY", 400);
        }
    }

    private void validateExpiration(LocalDate dateExpiration) {
        if (dateExpiration != null && dateExpiration.isBefore(LocalDate.now())) {
            throw new BusinessException("La date d'expiration ne peut pas être dans le passé", "INVALID_EXPIRATION_DATE", 400);
        }
    }

    /** Changements de statut permis à l'entreprise ; la publication (ACTIVE) reste réservée à la modération. */
    private void applyCompanyStatus(Offer offer, OfferStatus target) {
        OfferStatus current = offer.getStatut();
        if (target == null || target == current) return;
        boolean allowed = isCurrentUserAdmin() || switch (target) {
            case DRAFT -> true;
            case UNPUBLISHED -> current == OfferStatus.ACTIVE;
            default -> false; // la soumission passe par /submit-for-moderation
        };
        if (!allowed) {
            throw new BusinessException("Changement de statut non autorisé", "INVALID_STATUS_TRANSITION");
        }
        offer.setStatut(target);
    }

    private boolean isCurrentUserCandidate() {
        return hasRole(Role.CANDIDATE);
    }

    private boolean isCurrentUserAdmin() {
        return hasRole(Role.ADMIN);
    }

    private boolean hasRole(Role role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null) return false;
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + role.name()));
    }
}
