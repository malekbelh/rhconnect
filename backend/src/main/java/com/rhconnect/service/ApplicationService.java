package com.rhconnect.service;

import com.rhconnect.audit.Audit;
import com.rhconnect.dto.request.SubmitApplicationRequest;
import com.rhconnect.dto.request.UpdateApplicationStatusRequest;
import com.rhconnect.dto.response.ApplicationResponse;
import com.rhconnect.dto.response.TimelineEntryResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.Application;
import com.rhconnect.model.ApplicationTimelineEntry;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.Offer;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.ApplicationStatus;
import com.rhconnect.model.enums.OfferStatus;
import com.rhconnect.model.enums.Role;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.OfferRepository;
import com.rhconnect.repository.UserRepository;
import com.rhconnect.security.CurrentUserService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;



@Service
@RequiredArgsConstructor
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final CandidateProfileRepository candidateProfileRepository;
    private final OfferRepository offerRepository;
    private final CompanyProfileRepository companyProfileRepository;
    private final UserRepository userRepository;
    private final MatchingService matchingService;
    private final UserNotificationService userNotificationService;
    private final EmailNotificationService emailNotificationService;
    private final ApplicationResponseMapper applicationResponseMapper;

    public List<ApplicationResponse> getMyApplications() {
        String userId = CurrentUserService.getCurrentUserId();
        CandidateProfile profile = candidateProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException("Profil candidat introuvable", "PROFILE_NOT_FOUND"));
        List<Application> apps = applicationRepository.findByCandidateId(profile.getId());
        Map<String, String> offerTitles = new HashMap<>();
        Map<String, String> companyNames = new HashMap<>();
        return apps.stream().map(a -> applicationResponseMapper.toResponse(a, offerTitles, companyNames)).toList();
    }

    @Audit(action = "APPLICATION_SUBMIT", entityType = "Application")
    public ApplicationResponse submitApplication(SubmitApplicationRequest request) {
        String userId = CurrentUserService.getCurrentUserId();
        CandidateProfile candidate = candidateProfileRepository.findByUserId(userId)
                .orElseGet(() -> candidateProfileRepository.save(CandidateProfile.builder().userId(userId).build()));

        if (!matchingService.isDossierComplet(candidate)) {
            throw new BusinessException("Dossier incomplet: veuillez remplir nom, prénom, téléphone, compétences et CV", "INCOMPLETE_PROFILE");
        }

        Offer offer = offerRepository.findById(request.getOfferId())
                .orElseThrow(() -> new BusinessException("Offre introuvable", "OFFER_NOT_FOUND"));

        if (offer.getStatut() != OfferStatus.ACTIVE) {
            throw new BusinessException("Cette offre n'est pas ouverte aux candidatures", "OFFER_NOT_ACTIVE");
        }

        if (!offer.isOpen()) {
            throw new BusinessException("Cette offre a expiré et n'accepte plus de candidatures", "OFFER_EXPIRED");
        }

        int score = matchingService.calculate(candidate, offer);
        if (score < 50) {
            throw new BusinessException("Matching score " + score + " < 50", "MATCHING_REQUIREMENTS_NOT_MET");
        }

        List<Application> existing = applicationRepository.findByCandidateId(candidate.getId());
        boolean alreadyApplied = existing.stream().anyMatch(a -> a.getOfferId().equals(offer.getId()));
        if (alreadyApplied) {
            throw new BusinessException("Vous avez déjà candidaté sur cette offre", "DUPLICATE_APPLICATION");
        }

        String acteurId = userId;
        List<ApplicationTimelineEntry> timeline = new ArrayList<>();
        timeline.add(ApplicationTimelineEntry.builder()
                .statut(ApplicationStatus.POSTULE)
                .date(LocalDateTime.now())
                .acteurId(acteurId)
                .commentaire("Candidature soumise")
                .build());
        timeline.add(ApplicationTimelineEntry.builder()
                .statut(ApplicationStatus.RECU)
                .date(LocalDateTime.now())
                .acteurId(acteurId)
                .commentaire("Candidature reçue par le système")
                .build());

        Application app = Application.builder()
                .candidateId(candidate.getId())
                .offerId(offer.getId())
                .companyId(offer.getCompanyId())
                .statut(ApplicationStatus.VERIFIE)  // Auto-verify for immediate company visibility
                .timeline(timeline)
                .matchingScore(score)
                .lettreMotivation(request.getLettreMotivation())
                .build();

        // Add auto-verification timeline entry
        app.getTimeline().add(ApplicationTimelineEntry.builder()
                .statut(ApplicationStatus.VERIFIE)
                .date(LocalDateTime.now())
                .acteurId("SYSTEM")
                .commentaire("Candidature automatiquement vérifiée et transmise à l'entreprise")
                .build());

        Application saved = applicationRepository.save(app);
        
        // Notifier l'entreprise d'une nouvelle candidature
        try {
            String candidateName = (candidate.getFirstName() != null ? candidate.getFirstName() : "Candidat") + 
                                  " " + (candidate.getLastName() != null ? candidate.getLastName() : "");
            
            User companyUser = findCompanyUser(offer.getCompanyId());
            if (companyUser != null) {
                emailNotificationService.sendNewApplicationNotificationAsync(
                    companyUser.getEmail(), 
                    candidateName, 
                    offer.getTitle()
                );
            }
        } catch (Exception e) {
            // Ne pas bloquer le flux si l'email échoue
        }

        // Notifier les admins d'une nouvelle candidature
        try {
            String candidateName = (candidate.getFirstName() != null ? candidate.getFirstName() : "Candidat") + 
                                  " " + (candidate.getLastName() != null ? candidate.getLastName() : "");
            userNotificationService.createAdminNotification(
                    "NEW_APPLICATION",
                    "Nouvelle candidature reçue",
                    candidateName + " a candidaté pour l'offre \"" + offer.getTitle() + "\".",
                    "/admin/applications/" + saved.getId()
            );
        } catch (Exception e) {
            // Ne pas bloquer le flux si la notification échoue
        }

        // Notifier l'entreprise d'une nouvelle candidature
        try {
            String candidateName = (candidate.getFirstName() != null ? candidate.getFirstName() : "Candidat") + 
                                  " " + (candidate.getLastName() != null ? candidate.getLastName() : "");
            User companyUser = findCompanyUser(offer.getCompanyId());
            if (companyUser != null) {
                userNotificationService.createCompanyNotification(
                        companyUser.getId(),
                        "APPLICATION_STATUS",
                        "Nouvelle candidature reçue",
                        candidateName + " a candidaté pour \"" + offer.getTitle() + "\".",
                        "/company/applications"
                );
            }
        } catch (Exception e) {
            // Ne pas bloquer le flux si la notification échoue
        }

        return applicationResponseMapper.toResponse(saved, new HashMap<>(), new HashMap<>());
    }

    /** offer.companyId référence le profil entreprise (parfois, historiquement, le compte utilisateur). */
    private User findCompanyUser(String companyId) {
        if (companyId == null) return null;
        return companyProfileRepository.findById(companyId)
                .map(CompanyProfile::getUserId)
                .flatMap(userRepository::findById)
                .or(() -> userRepository.findById(companyId))
                .orElse(null);
    }

    @Audit(action = "APPLICATION_VIEW", entityType = "Application", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public ApplicationResponse getApplicationById(String id) {
        Application app = applicationRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Candidature introuvable", "APPLICATION_NOT_FOUND"));
        checkApplicationAccess(app);
        return applicationResponseMapper.toResponse(app, new HashMap<>(), new HashMap<>());
    }

    @Audit(action = "APPLICATION_DELETE", entityType = "Application", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public void deleteMyApplication(String id) {
        Application app = applicationRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Candidature introuvable", "APPLICATION_NOT_FOUND"));

        String currentUserId = CurrentUserService.getCurrentUserId();
        CandidateProfile candidate = candidateProfileRepository.findByUserId(currentUserId)
                .orElseThrow(() -> new BusinessException("Profil candidat introuvable", "PROFILE_NOT_FOUND"));

        if (!candidate.getId().equals(app.getCandidateId())) {
            throw new BusinessException("Accès refusé", "FORBIDDEN");
        }

        applicationRepository.delete(app);
    }

    @Audit(action = "APPLICATION_VIEW_TIMELINE", entityType = "Application", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public List<TimelineEntryResponse> getApplicationTimeline(String id) {
        Application app = applicationRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Candidature introuvable", "APPLICATION_NOT_FOUND"));
        checkApplicationAccess(app);

        Map<String, String> userEmailCache = new HashMap<>();
        List<TimelineEntryResponse> result = new ArrayList<>();
        if (app.getTimeline() != null) {
            for (ApplicationTimelineEntry entry : app.getTimeline()) {
                String acteurName = userEmailCache.computeIfAbsent(entry.getActeurId(), uid ->
                        userRepository.findById(uid).map(User::getEmail).orElse("Système"));
                result.add(TimelineEntryResponse.builder()
                        .statut(entry.getStatut())
                        .date(entry.getDate())
                        .acteurId(entry.getActeurId())
                        .acteurName(acteurName)
                        .commentaire(entry.getCommentaire())
                        .build());
            }
        }
        return result;
    }

    @Audit(action = "APPLICATION_LIST_BY_OFFER", entityType = "Offer", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public List<ApplicationResponse> getApplicationsByOffer(String offerId) {
        offerRepository.findById(offerId)
                .orElseThrow(() -> new BusinessException("Offre introuvable", "OFFER_NOT_FOUND"));

        List<Application> apps = applicationRepository.findByOfferId(offerId);

        if (hasRole(Role.COMPANY) && !hasRole(Role.ADMIN) && !hasRole(Role.RECRUITER)) {
            String currentUserId = CurrentUserService.getCurrentUserId();
            CompanyProfile cp = companyProfileRepository.findByUserId(currentUserId)
                    .orElseThrow(() -> new BusinessException("Profil entreprise introuvable", "COMPANY_PROFILE_NOT_FOUND"));
            apps = apps.stream().filter(a -> cp.getId().equals(a.getCompanyId())).toList();
            apps = apps.stream()
                    .filter(a -> a.getStatut().ordinal() >= ApplicationStatus.VERIFIE.ordinal())
                    .toList();
        }

        Map<String, String> offerTitles = new HashMap<>();
        Map<String, String> companyNames = new HashMap<>();
        return apps.stream().map(a -> applicationResponseMapper.toResponse(a, offerTitles, companyNames)).toList();
    }

    public List<ApplicationResponse> getApplicationsByCompany() {
        String currentUserId = CurrentUserService.getCurrentUserId();

        if (hasRole(Role.ADMIN) || hasRole(Role.RECRUITER)) {
            // Admin/Recruiter: retourner TOUTES les candidatures avec agrégation
            return toResponses(applicationRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")));
        }

        if (hasRole(Role.COMPANY)) {
            // Company: retourner SEULEMENT ses candidatures (pour ses offres)
            CompanyProfile cp = companyProfileRepository.findByUserId(currentUserId)
                    .orElseThrow(() -> new BusinessException("Profil entreprise introuvable", "PROFILE_NOT_FOUND"));

            // Filtrer par statut (>= VERIFIE)
            return toResponses(applicationRepository.findByCompanyId(cp.getId()).stream()
                    .filter(a -> a.getStatut() != null && a.getStatut().ordinal() >= ApplicationStatus.VERIFIE.ordinal())
                    .toList());
        }

        throw new BusinessException("Accès refusé", "FORBIDDEN");
    }

    private List<ApplicationResponse> toResponses(List<Application> apps) {
        Map<String, String> offerTitles = new HashMap<>();
        Map<String, String> companyNames = new HashMap<>();
        return apps.stream().map(a -> applicationResponseMapper.toResponse(a, offerTitles, companyNames)).toList();
    }

    @Audit(action = "APPLICATION_UPDATE_STATUS", entityType = "Application", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public ApplicationResponse updateApplicationStatus(String id, UpdateApplicationStatusRequest request) {
        Application app = applicationRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Candidature introuvable", "APPLICATION_NOT_FOUND"));

        boolean isStaff = hasRole(Role.ADMIN) || hasRole(Role.RECRUITER);
        if (!isStaff && !hasRole(Role.COMPANY)) {
            throw new BusinessException("Accès refusé", "FORBIDDEN");
        }
        if (!isStaff) {
            String currentUserId = CurrentUserService.getCurrentUserId();
            CompanyProfile cp = companyProfileRepository.findByUserId(currentUserId)
                    .orElseThrow(() -> new BusinessException("Profil entreprise introuvable", "COMPANY_PROFILE_NOT_FOUND"));
            if (!app.getCompanyId().equals(cp.getId())) {
                throw new BusinessException("Accès refusé: pas votre offre", "FORBIDDEN");
            }
            validateCompanyStatusTransition(app.getStatut(), request.getStatut());
        }

        String acteurId = CurrentUserService.getCurrentUserId();
        String commentaire = request.getCommentaire() != null ? request.getCommentaire() : "Statut mis à jour: " + request.getStatut();

        if (app.getTimeline() == null) {
            app.setTimeline(new ArrayList<>());
        }
        app.getTimeline().add(ApplicationTimelineEntry.builder()
                .statut(request.getStatut())
                .date(LocalDateTime.now())
                .acteurId(acteurId)
                .commentaire(commentaire)
                .build());

        app.setStatut(request.getStatut());

        Application saved = applicationRepository.save(app);
        notifyCandidateAboutStatus(saved, request.getStatut());

        return applicationResponseMapper.toResponse(saved, new HashMap<>(), new HashMap<>());
    }

    public void propagerStatutCandidaturesDuCandidat(String candidateId) {
        List<Application> apps = applicationRepository.findByCandidateId(candidateId);
        String acteurId = CurrentUserService.getCurrentUserId();

        for (Application app : apps) {
            if (app.getStatut() == ApplicationStatus.EN_VERIFICATION) {
                if (app.getTimeline() == null) app.setTimeline(new ArrayList<>());

                app.getTimeline().add(ApplicationTimelineEntry.builder()
                        .statut(ApplicationStatus.VERIFIE)
                        .date(LocalDateTime.now())
                        .acteurId(acteurId)
                        .commentaire("Vérification administrative validée")
                        .build());

                app.getTimeline().add(ApplicationTimelineEntry.builder()
                        .statut(ApplicationStatus.TRANSMIS)
                        .date(LocalDateTime.now())
                        .acteurId(acteurId)
                        .commentaire("Candidature transmise au recruteur")
                        .build());

                app.setStatut(ApplicationStatus.TRANSMIS);
                applicationRepository.save(app);
            }
        }
    }

    private void notifyCandidateAboutStatus(Application app, ApplicationStatus status) {
        CandidateProfile cp = candidateProfileRepository.findById(app.getCandidateId()).orElse(null);
        if (cp == null || cp.getUserId() == null) {
            return;
        }

        String offerTitle = offerRepository.findById(app.getOfferId()).map(Offer::getTitle).orElse("votre candidature");
        String companyName = companyProfileRepository.findById(app.getCompanyId()).map(CompanyProfile::getCompanyName).orElse("l'entreprise");

        // Récupérer l'email du candidat
        User candidateUser = userRepository.findById(cp.getUserId()).orElse(null);
        String candidateEmail = candidateUser != null ? candidateUser.getEmail() : null;

        switch (status) {
            case ENTRETIEN -> {
                userNotificationService.createCandidateNotification(
                        cp.getUserId(),
                        "INTERVIEW_SCHEDULED",
                        "Entretien planifié",
                        String.format("%s vous invite à un entretien pour le poste \"%s\".", companyName, offerTitle),
                        "/candidate/applications"
                );
                if (candidateEmail != null) {
                    emailNotificationService.sendApplicationStatusUpdateAsync(candidateEmail, offerTitle, "ENTRETIEN", "Entretien planifié");
                }
            }
            case ACCEPTE -> {
                userNotificationService.createCandidateNotification(
                        cp.getUserId(),
                        "APPLICATION_ACCEPTED",
                        "Candidature acceptée 🎉",
                        String.format("Votre candidature pour \"%s\" chez %s a été acceptée.", offerTitle, companyName),
                        "/candidate/applications"
                );
                if (candidateEmail != null) {
                    emailNotificationService.sendApplicationStatusUpdateAsync(candidateEmail, offerTitle, "ACCEPTE", "Candidature acceptée");
                }
            }
            case REFUSE -> {
                userNotificationService.createCandidateNotification(
                        cp.getUserId(),
                        "APPLICATION_REFUSED",
                        "Candidature non retenue",
                        String.format("Votre candidature pour \"%s\" chez %s n'a pas été retenue.", offerTitle, companyName),
                        "/candidate/applications"
                );
                if (candidateEmail != null) {
                    emailNotificationService.sendApplicationStatusUpdateAsync(candidateEmail, offerTitle, "REFUSE", "Candidature non retenue");
                }
            }
            case TRANSMIS -> {
                userNotificationService.createCandidateNotification(
                        cp.getUserId(),
                        "APPLICATION_STATUS",
                        "Dossier transmis au recruteur",
                        String.format("Votre dossier pour \"%s\" chez %s a été transmis à l'entreprise.", offerTitle, companyName),
                        "/candidate/applications"
                );
                if (candidateEmail != null) {
                    emailNotificationService.sendApplicationStatusUpdateAsync(candidateEmail, offerTitle, "TRANSMIS", "Dossier transmis");
                }
            }
            default -> { }
        }
    }

    private void validateCompanyStatusTransition(ApplicationStatus from, ApplicationStatus to) {
        List<ApplicationStatus> allowedFromCompany = List.of(
                ApplicationStatus.TRANSMIS, ApplicationStatus.ENTRETIEN, ApplicationStatus.ACCEPTE, ApplicationStatus.REFUSE
        );
        if (!allowedFromCompany.contains(to)) {
            throw new BusinessException("Transition de statut non autorisée pour une entreprise", "INVALID_STATUS_TRANSITION");
        }
        if (from.ordinal() > to.ordinal() && to != ApplicationStatus.REFUSE) {
            throw new BusinessException("Impossible de revenir sur un statut antérieur (sauf REFUSE)", "INVALID_STATUS_TRANSITION");
        }
    }

    private void checkApplicationAccess(Application app) {
        if (hasRole(Role.ADMIN) || hasRole(Role.RECRUITER)) return;

        String userId = CurrentUserService.getCurrentUserId();
        if (hasRole(Role.CANDIDATE)) {
            CandidateProfile cp = candidateProfileRepository.findByUserId(userId).orElse(null);
            if (cp != null && app.getCandidateId().equals(cp.getId())) return;
        }
        if (hasRole(Role.COMPANY)) {
            CompanyProfile cp = companyProfileRepository.findByUserId(userId).orElse(null);
            if (cp != null && app.getCompanyId().equals(cp.getId())) return;
        }
        throw new BusinessException("Accès refusé", "FORBIDDEN");
    }

    private boolean hasRole(Role role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null) return false;
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + role.name()));
    }
}
