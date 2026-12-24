package com.rhconnect.service;

import com.rhconnect.audit.Audit;
import com.rhconnect.dto.request.ValidateVerificationRequest;
import com.rhconnect.dto.response.VerificationResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.User;
import com.rhconnect.model.Verification;
import com.rhconnect.model.enums.Role;
import com.rhconnect.model.enums.VerificationStatus;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.UserRepository;
import com.rhconnect.repository.VerificationRepository;
import com.rhconnect.security.CurrentUserService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/** Modération des dossiers de vérification (ADMIN, RECRUITER) : listes, décision, verrou, assignation, checklist. */
@Service
@RequiredArgsConstructor
public class AdminVerificationService {

    private final VerificationRepository verificationRepository;
    private final CandidateProfileRepository candidateProfileRepository;
    private final CompanyProfileRepository companyProfileRepository;
    private final UserRepository userRepository;
    private final ApplicationService applicationService;
    private final UserNotificationService userNotificationService;
    private final EmailNotificationService emailNotificationService;
    private final VerificationResponseMapper verificationResponseMapper;

    public void syncCompanyVerifications() {
        try {
            List<CompanyProfile> companies = companyProfileRepository.findAll();
            for (CompanyProfile comp : companies) {
                if (comp.getId() == null) continue;
                Verification v = verificationRepository.findByCandidateId(comp.getId()).orElse(null);
                if (v == null && comp.getUserId() != null) {
                    v = verificationRepository.findByCandidateId(comp.getUserId()).orElse(null);
                }
                if (v == null) {
                    VerificationStatus st = comp.getVerifiedStatus() != null ? comp.getVerifiedStatus() : VerificationStatus.EN_ATTENTE;
                    v = Verification.builder()
                            .candidateId(comp.getId())
                            .pieces(new ArrayList<>())
                            .statut(st)
                            .createdAt(LocalDateTime.now())
                            .build();
                    verificationRepository.save(v);
                }
            }
        } catch (Exception e) {
            // Ignore
        }
    }

    @Audit(action = "VERIFICATION_LIST_PENDING", entityType = "Verification")
    public List<VerificationResponse> getPendingVerifications() {
        syncCompanyVerifications();
        List<Verification> list = verificationRepository.findByStatut(VerificationStatus.EN_ATTENTE);
        list.sort(Comparator.comparing(v -> {
            if (v.getPieces() == null || v.getPieces().isEmpty()) {
                return v.getCreatedAt() != null ? v.getCreatedAt() : LocalDateTime.MIN;
            }
            return v.getPieces().get(v.getPieces().size() - 1).getUploadedAt();
        }, Comparator.reverseOrder()));
        return list.stream().map(verificationResponseMapper::toResponse).toList();
    }

    @Audit(action = "VERIFICATION_LIST", entityType = "Verification")
    public List<VerificationResponse> getAllVerifications(String status) {
        syncCompanyVerifications();
        List<Verification> list;
        if (status != null && !status.isBlank() && !status.equalsIgnoreCase("ALL")) {
            try {
                VerificationStatus st = VerificationStatus.valueOf(status.toUpperCase());
                list = verificationRepository.findByStatut(st);
            } catch (IllegalArgumentException e) {
                list = verificationRepository.findAll();
            }
        } else {
            list = verificationRepository.findAll();
        }
        list.sort(Comparator.comparing(v -> {
            if (v.getPieces() == null || v.getPieces().isEmpty()) {
                return v.getCreatedAt() != null ? v.getCreatedAt() : LocalDateTime.MIN;
            }
            return v.getPieces().get(v.getPieces().size() - 1).getUploadedAt();
        }, Comparator.reverseOrder()));
        return list.stream().map(verificationResponseMapper::toResponse).toList();
    }

    @Audit(action = "VERIFICATION_VIEW", entityType = "Verification", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public VerificationResponse getVerificationById(String id) {
        Verification v = verificationRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Vérification introuvable", "VERIFICATION_NOT_FOUND"));
        return verificationResponseMapper.toResponse(v);
    }

    public VerificationResponse validateVerification(String id, ValidateVerificationRequest request) {
        Verification v = verificationRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Vérification introuvable", "VERIFICATION_NOT_FOUND"));

        if (request.getStatut() != VerificationStatus.VALIDE && request.getStatut() != VerificationStatus.REJETE) {
            throw new BusinessException("Statut invalide, doit être VALIDE ou REJETE", "INVALID_STATUS");
        }

        String validatorId = CurrentUserService.getCurrentUserId();
        v.setStatut(request.getStatut());
        v.setValidatorId(validatorId);
        v.setValidatedAt(LocalDateTime.now());
        v.setCommentaire(request.getCommentaire());

        Verification saved = verificationRepository.save(v);

        if (request.getStatut() == VerificationStatus.VALIDE) {
            applicationService.propagerStatutCandidaturesDuCandidat(v.getCandidateId());
            CandidateProfile cp = candidateProfileRepository.findById(v.getCandidateId()).orElse(null);
            if (cp != null && cp.getUserId() != null) {
                userNotificationService.createCandidateNotification(
                        cp.getUserId(),
                        "VERIFICATION_VALIDATED",
                        "Dossier certifié ✓",
                        "Toutes vos pièces justificatives ont été vérifiées. Votre badge Certifié est actif.",
                        "/candidate/verification"
                );
                
                // Envoyer email de confirmation
                User candidateUser = userRepository.findById(cp.getUserId()).orElse(null);
                if (candidateUser != null) {
                    String userName = cp.getFirstName() != null ? cp.getFirstName() : "Candidat";
                    emailNotificationService.sendVerificationApprovedAsync(candidateUser.getEmail(), userName);
                }
            } else {
                CompanyProfile comp = companyProfileRepository.findById(v.getCandidateId()).orElse(null);
                if (comp == null) {
                    comp = companyProfileRepository.findByUserId(v.getCandidateId()).orElse(null);
                }
                if (comp != null) {
                    comp.setVerifiedStatus(VerificationStatus.VALIDE);
                    companyProfileRepository.save(comp);
                    if (comp.getUserId() != null) {
                        userRepository.findById(comp.getUserId()).ifPresent(u -> {
                            u.setVerified(true);
                            userRepository.save(u);
                        });
                        userNotificationService.createCandidateNotification(
                                comp.getUserId(),
                                "COMPANY_VERIFIED",
                                "Entreprise validée ✓",
                                "Votre dossier RNE a été validé avec succès. Vous pouvez maintenant publier vos offres d'emploi !",
                                "/company/profile?tab=verification"
                        );
                    }
                }
            }
        } else if (request.getStatut() == VerificationStatus.REJETE) {
            CandidateProfile cp = candidateProfileRepository.findById(v.getCandidateId()).orElse(null);
            if (cp != null && cp.getUserId() != null) {
                userNotificationService.createCandidateNotification(
                        cp.getUserId(),
                        "VERIFICATION_REJECTED",
                        "Document rejeté — action requise",
                        request.getCommentaire() != null && !request.getCommentaire().isBlank()
                                ? "Une pièce justificative a été rejetée : " + request.getCommentaire()
                                : "Une pièce justificative a été rejetée. Veuillez déposer une version corrigée.",
                        "/candidate/verification"
                );
                
                // Envoyer email de rejet
                User candidateUser = userRepository.findById(cp.getUserId()).orElse(null);
                if (candidateUser != null) {
                    String userName = cp.getFirstName() != null ? cp.getFirstName() : "Candidat";
                    emailNotificationService.sendVerificationRejectedAsync(
                        candidateUser.getEmail(), 
                        userName, 
                        request.getCommentaire()
                    );
                }
            } else {
                CompanyProfile comp = companyProfileRepository.findById(v.getCandidateId()).orElse(null);
                if (comp == null) {
                    comp = companyProfileRepository.findByUserId(v.getCandidateId()).orElse(null);
                }
                if (comp != null) {
                    comp.setVerifiedStatus(VerificationStatus.REJETE);
                    companyProfileRepository.save(comp);
                    if (comp.getUserId() != null) {
                        userRepository.findById(comp.getUserId()).ifPresent(u -> {
                            u.setVerified(false);
                            userRepository.save(u);
                        });
                        userNotificationService.createCandidateNotification(
                                comp.getUserId(),
                                "COMPANY_VERIFICATION_REJECTED",
                                "Documents d'entreprise rejetés",
                                request.getCommentaire() != null && !request.getCommentaire().isBlank()
                                        ? "Votre dossier RNE a été rejeté : " + request.getCommentaire()
                                        : "Votre dossier RNE a été rejeté. Veuillez soumettre de nouvelles pièces justificatives.",
                                "/company/profile?tab=verification"
                        );
                    }
                }
            }
        }

        return verificationResponseMapper.toResponse(saved);
    }

    public VerificationResponse lockVerification(String id) {
        Verification v = verificationRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Vérification introuvable", "VERIFICATION_NOT_FOUND"));

        String currentUserId = CurrentUserService.getCurrentUserId();
        String currentUserEmail = userRepository.findById(currentUserId).map(com.rhconnect.model.User::getEmail).orElse("Modérateur");

        boolean currentlyLocked = v.getLockedAt() != null && v.getLockedAt().plusMinutes(15).isAfter(LocalDateTime.now());
        if (currentlyLocked && !currentUserEmail.equalsIgnoreCase(v.getLockedByEmail())) {
            throw new BusinessException("Ce dossier est actuellement verrouillé par " + v.getLockedByEmail(), "VERIFICATION_LOCKED");
        }

        v.setLockedByEmail(currentUserEmail);
        v.setLockedAt(LocalDateTime.now());
        return verificationResponseMapper.toResponse(verificationRepository.save(v));
    }

    public VerificationResponse unlockVerification(String id) {
        Verification v = verificationRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Vérification introuvable", "VERIFICATION_NOT_FOUND"));

        String currentUserId = CurrentUserService.getCurrentUserId();
        String currentUserEmail = userRepository.findById(currentUserId).map(com.rhconnect.model.User::getEmail).orElse("Modérateur");

        if (v.getLockedByEmail() != null) {
            boolean isAdmin = hasRole(Role.ADMIN);
            if (!isAdmin && !currentUserEmail.equalsIgnoreCase(v.getLockedByEmail())) {
                throw new BusinessException("Vous ne pouvez pas déverrouiller un dossier pris en charge par un autre modérateur", "FORBIDDEN");
            }
            v.setLockedByEmail(null);
            v.setLockedAt(null);
            v = verificationRepository.save(v);
        }
        return verificationResponseMapper.toResponse(v);
    }

    public VerificationResponse assignVerification(String id, String assignedToEmail) {
        Verification v = verificationRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Vérification introuvable", "VERIFICATION_NOT_FOUND"));

        v.setAssignedToEmail(assignedToEmail != null ? assignedToEmail.trim() : null);
        return verificationResponseMapper.toResponse(verificationRepository.save(v));
    }

    public VerificationResponse updateChecklist(String id, java.util.Map<String, Boolean> checklist) {
        Verification v = verificationRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Vérification introuvable", "VERIFICATION_NOT_FOUND"));

        if (v.getChecklist() == null) {
            v.setChecklist(new java.util.HashMap<>());
        }
        if (checklist != null) {
            v.getChecklist().putAll(checklist);
        }
        return verificationResponseMapper.toResponse(verificationRepository.save(v));
    }

    private boolean hasRole(Role role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null) return false;
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + role.name()));
    }
}
