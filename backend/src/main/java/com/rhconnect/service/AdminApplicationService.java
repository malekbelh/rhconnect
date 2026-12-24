package com.rhconnect.service;

import com.rhconnect.audit.Audit;
import com.rhconnect.dto.response.ApplicationResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.Application;
import com.rhconnect.model.ApplicationTimelineEntry;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.ApplicationStatus;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.UserRepository;
import com.rhconnect.security.CurrentUserService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/** Administration des candidatures (ADMIN, RECRUITER) : liste, suppression, statut forcé, notes, litiges, dossier incomplet. */
@Service
@RequiredArgsConstructor
public class AdminApplicationService {

    private final ApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final ApplicationResponseMapper applicationResponseMapper;

    @Audit(action = "APPLICATION_LIST_ADMIN", entityType = "Application")
    public List<ApplicationResponse> getAllApplicationsForAdmin() {
        List<Application> apps = applicationRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
        Map<String, String> offerTitles = new HashMap<>();
        Map<String, String> companyNames = new HashMap<>();

        List<ApplicationResponse> responses = apps.stream()
                .map(a -> applicationResponseMapper.toResponse(a, offerTitles, companyNames))
                .toList();

        // Deduplicate duplicate applications for the same candidate and offer
        // Keep the latest / most complete one
        Map<String, ApplicationResponse> uniqueMap = new LinkedHashMap<>();
        for (ApplicationResponse resp : responses) {
            String candKey = resp.getCandidateEmail() != null && !resp.getCandidateEmail().isBlank()
                    ? resp.getCandidateEmail().toLowerCase().trim()
                    : resp.getCandidateId();
            String offerKey = resp.getOfferId();
            if (candKey == null || offerKey == null) {
                uniqueMap.put(resp.getId(), resp);
                continue;
            }
            String dedupeKey = candKey + "###" + offerKey;
            if (!uniqueMap.containsKey(dedupeKey)) {
                uniqueMap.put(dedupeKey, resp);
            } else {
                ApplicationResponse existing = uniqueMap.get(dedupeKey);
                if ("REFUSE".equalsIgnoreCase(String.valueOf(existing.getStatut())) && !"REFUSE".equalsIgnoreCase(String.valueOf(resp.getStatut()))) {
                    uniqueMap.put(dedupeKey, resp);
                } else if (resp.getCreatedAt() != null && existing.getCreatedAt() != null
                        && resp.getCreatedAt().isAfter(existing.getCreatedAt())) {
                    uniqueMap.put(dedupeKey, resp);
                }
            }
        }

        return new ArrayList<>(uniqueMap.values());
    }

    @Audit(action = "APPLICATION_DELETE_ADMIN", entityType = "Application", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public void deleteApplicationAdmin(String id) {
        if (!applicationRepository.existsById(id)) {
            throw new BusinessException("Candidature introuvable", "APPLICATION_NOT_FOUND");
        }
        applicationRepository.deleteById(id);
    }

    public ApplicationResponse forceStatus(String applicationId, ApplicationStatus newStatut, String motif) {
        Application app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new BusinessException("Candidature introuvable", "APPLICATION_NOT_FOUND"));

        String currentUserId = CurrentUserService.getCurrentUserId();
        String actorEmail = userRepository.findById(currentUserId).map(User::getEmail).orElse("Admin");

        if (app.getTimeline() == null) {
            app.setTimeline(new ArrayList<>());
        }

        String comment = (motif != null && !motif.isBlank())
                ? "Statut forcé par admin (" + actorEmail + ") : " + motif
                : "Statut forcé par administrateur (" + actorEmail + ")";

        app.getTimeline().add(ApplicationTimelineEntry.builder()
                .statut(newStatut)
                .date(LocalDateTime.now())
                .acteurId(currentUserId)
                .commentaire(comment)
                .build());

        app.setStatut(newStatut);
        return applicationResponseMapper.toResponse(applicationRepository.save(app), new HashMap<>(), new HashMap<>());
    }

    public com.rhconnect.model.AdminNote addAdminNote(String applicationId, String content) {
        if (content == null || content.trim().isBlank()) {
            throw new BusinessException("Le contenu de la note ne peut pas être vide", "INVALID_ARGUMENT");
        }

        Application app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new BusinessException("Candidature introuvable", "APPLICATION_NOT_FOUND"));

        String currentUserId = CurrentUserService.getCurrentUserId();
        String authorEmail = userRepository.findById(currentUserId).map(User::getEmail).orElse("admin@rhconnect.tn");

        if (app.getAdminNotes() == null) {
            app.setAdminNotes(new ArrayList<>());
        }

        com.rhconnect.model.AdminNote note = com.rhconnect.model.AdminNote.builder()
                .id(java.util.UUID.randomUUID().toString())
                .content(content.trim())
                .authorEmail(authorEmail)
                .createdAt(LocalDateTime.now())
                .build();

        app.getAdminNotes().add(note);
        applicationRepository.save(app);
        return note;
    }

    public ApplicationResponse openDispute(String applicationId, String motif) {
        if (motif == null || motif.trim().isBlank()) {
            throw new BusinessException("Le motif du litige est obligatoire", "INVALID_ARGUMENT");
        }

        Application app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new BusinessException("Candidature introuvable", "APPLICATION_NOT_FOUND"));

        String currentUserId = CurrentUserService.getCurrentUserId();
        String authorEmail = userRepository.findById(currentUserId).map(User::getEmail).orElse("Admin");

        app.setDisputeOpen(true);
        app.setDisputeMotif(motif.trim());
        app.setDisputeOpenedAt(LocalDateTime.now());
        app.setDisputeOpenedBy(authorEmail);

        if (app.getTimeline() == null) {
            app.setTimeline(new ArrayList<>());
        }
        app.getTimeline().add(ApplicationTimelineEntry.builder()
                .statut(app.getStatut())
                .date(LocalDateTime.now())
                .acteurId(currentUserId)
                .commentaire("Ouverture d'un litige administratif : " + motif.trim())
                .build());

        return applicationResponseMapper.toResponse(applicationRepository.save(app), new HashMap<>(), new HashMap<>());
    }

    public ApplicationResponse resolveDispute(String applicationId, String resolutionComment) {
        Application app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new BusinessException("Candidature introuvable", "APPLICATION_NOT_FOUND"));

        String currentUserId = CurrentUserService.getCurrentUserId();
        String authorEmail = userRepository.findById(currentUserId).map(User::getEmail).orElse("Admin");

        app.setDisputeOpen(false);
        app.setDisputeResolvedAt(LocalDateTime.now());
        app.setDisputeResolvedBy(authorEmail);

        if (app.getTimeline() == null) {
            app.setTimeline(new ArrayList<>());
        }
        String comment = (resolutionComment != null && !resolutionComment.isBlank())
                ? "Résolution du litige : " + resolutionComment.trim()
                : "Litige résolu et clôturé";

        app.getTimeline().add(ApplicationTimelineEntry.builder()
                .statut(app.getStatut())
                .date(LocalDateTime.now())
                .acteurId(currentUserId)
                .commentaire(comment)
                .build());

        return applicationResponseMapper.toResponse(applicationRepository.save(app), new HashMap<>(), new HashMap<>());
    }

    public ApplicationResponse toggleDossierIncomplet(String applicationId, boolean incomplet, String motif) {
        Application app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new BusinessException("Candidature introuvable", "APPLICATION_NOT_FOUND"));

        String currentUserId = CurrentUserService.getCurrentUserId();

        app.setDossierIncomplet(incomplet);
        app.setDossierIncompletMotif(motif);

        if (app.getTimeline() == null) {
            app.setTimeline(new ArrayList<>());
        }
        String comment = incomplet
                ? "Dossier marqué incomplet" + (motif != null && !motif.isBlank() ? " : " + motif.trim() : "")
                : "Dossier marqué complet / régularisé";

        app.getTimeline().add(ApplicationTimelineEntry.builder()
                .statut(app.getStatut())
                .date(LocalDateTime.now())
                .acteurId(currentUserId)
                .commentaire(comment)
                .build());

        return applicationResponseMapper.toResponse(applicationRepository.save(app), new HashMap<>(), new HashMap<>());
    }
}
