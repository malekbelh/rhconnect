package com.rhconnect.service;

import com.rhconnect.audit.Audit;
import com.rhconnect.dto.response.VerificationResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.Verification;
import com.rhconnect.model.VerificationDoc;
import com.rhconnect.model.enums.Role;
import com.rhconnect.model.enums.VerificationStatus;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.VerificationRepository;
import com.rhconnect.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VerificationService {

    private final VerificationRepository verificationRepository;
    private final CandidateProfileRepository candidateProfileRepository;
    private final CompanyProfileRepository companyProfileRepository;
    private final FileStorageService fileStorageService;
    private final UserNotificationService userNotificationService;
    private final VerificationResponseMapper verificationResponseMapper;

    public VerificationResponse getCompanyVerification() {
        String userId = CurrentUserService.getCurrentUserId();
        CompanyProfile cp = companyProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException("Profil entreprise introuvable", "PROFILE_NOT_FOUND"));

        Verification verification = verificationRepository.findByCandidateId(cp.getId())
                .orElseGet(() -> createEmptyVerification(cp.getId()));
        return verificationResponseMapper.toCompanyResponse(verification, cp);
    }

    @Audit(action = "VERIFICATION_UPLOAD_COMPANY_PIECE", entityType = "Verification")
    public VerificationResponse uploadCompanyPiece(MultipartFile fichier, String nomFichier, String type) throws IOException {
        String userId = CurrentUserService.getCurrentUserId();
        CompanyProfile cp = companyProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException("Profil entreprise introuvable", "PROFILE_NOT_FOUND"));

        Verification verification = verificationRepository.findByCandidateId(cp.getId())
                .orElseGet(() -> createEmptyVerification(cp.getId()));

        String ext = "";
        String orig = fichier.getOriginalFilename();
        if (orig != null && orig.contains(".")) {
            ext = orig.substring(orig.lastIndexOf("."));
        }
        String fileStorageName = "verif-company-" + cp.getId() + "-" + System.currentTimeMillis() + ext;
        String fileId = fileStorageService.uploadFile(fileStorageName, fichier);

        VerificationDoc doc = VerificationDoc.builder()
                .id(UUID.randomUUID().toString())
                .nomFichier(nomFichier != null ? nomFichier : fichier.getOriginalFilename())
                .type(type)
                .taille(fichier.getSize())
                .fileId(fileId)
                .uploadedAt(LocalDateTime.now())
                .build();

        if (verification.getPieces() == null) {
            verification.setPieces(new ArrayList<>());
        }
        verification.getPieces().add(doc);

        if (verification.getStatut() != VerificationStatus.VALIDE) {
            verification.setStatut(VerificationStatus.EN_ATTENTE);
        }

        Verification saved = verificationRepository.save(verification);
        VerificationResponse response = verificationResponseMapper.toCompanyResponse(saved, cp);

        try {
            if (verification.getPieces().size() == 1) {
                String companyName = cp.getCompanyName() != null ? cp.getCompanyName() : "Entreprise";
                userNotificationService.createAdminNotification(
                        "COMPANY_VERIFICATION_SUBMITTED",
                        "Nouvelle vérification d'entreprise",
                        "L'entreprise " + companyName + " a soumis des documents légaux pour vérification.",
                        "/admin/verifications"
                );
            }
        } catch (Exception e) {
            // Ne pas bloquer le flux si la notification échoue
        }

        return response;
    }

    public VerificationResponse getMyVerification() {
        String userId = CurrentUserService.getCurrentUserId();
        CandidateProfile cp = candidateProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException("Profil candidat introuvable", "PROFILE_NOT_FOUND"));

        Verification verification = verificationRepository.findByCandidateId(cp.getId())
                .orElseGet(() -> createEmptyVerification(cp.getId()));
        return verificationResponseMapper.toResponse(verification);
    }

    @Audit(action = "VERIFICATION_UPLOAD_PIECE", entityType = "Verification")
    public VerificationResponse uploadPiece(MultipartFile fichier, String nomFichier, String type) throws IOException {
        String userId = CurrentUserService.getCurrentUserId();
        CandidateProfile cp = candidateProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException("Profil candidat introuvable", "PROFILE_NOT_FOUND"));

        Verification verification = verificationRepository.findByCandidateId(cp.getId())
                .orElseGet(() -> createEmptyVerification(cp.getId()));

        String ext = "";
        String orig = fichier.getOriginalFilename();
        if (orig != null && orig.contains(".")) {
            ext = orig.substring(orig.lastIndexOf("."));
        }
        String fileStorageName = "verif-" + cp.getId() + "-" + System.currentTimeMillis() + ext;
        String fileId = fileStorageService.uploadFile(fileStorageName, fichier);

        VerificationDoc doc = VerificationDoc.builder()
                .id(UUID.randomUUID().toString())
                .nomFichier(nomFichier != null ? nomFichier : fichier.getOriginalFilename())
                .type(type)
                .taille(fichier.getSize())
                .fileId(fileId)
                .uploadedAt(LocalDateTime.now())
                .build();

        if (verification.getPieces() == null) {
            verification.setPieces(new ArrayList<>());
        }
        verification.getPieces().add(doc);

        if (verification.getStatut() != VerificationStatus.VALIDE) {
            verification.setStatut(VerificationStatus.EN_ATTENTE);
        }

        VerificationResponse response = verificationResponseMapper.toResponse(verificationRepository.save(verification));
        
        // Notifier les admins quand une vérification est soumise
        try {
            if (verification.getPieces().size() == 1) {
                // First piece uploaded = new verification request
                String candidateName = (cp.getFirstName() != null ? cp.getFirstName() : "Candidat") + 
                                      " " + (cp.getLastName() != null ? cp.getLastName() : "");
                userNotificationService.createAdminNotification(
                        "VERIFICATION_SUBMITTED",
                        "Nouvelle demande de vérification",
                        candidateName + " a soumis des documents pour vérification.",
                        "/admin/verifications/" + verification.getId()
                );
            }
        } catch (Exception e) {
            // Ne pas bloquer le flux si la notification échoue
        }
        
        return response;
    }

    @Audit(action = "VERIFICATION_DOWNLOAD_PIECE", entityType = "Verification", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public Resource downloadPiece(String verificationId, String pieceId) {
        Verification v = verificationRepository.findById(verificationId)
                .orElseThrow(() -> new BusinessException("Vérification introuvable", "VERIFICATION_NOT_FOUND"));
        checkVerificationAccess(v);

        VerificationDoc doc = null;
        if (v.getPieces() != null) {
            for (VerificationDoc d : v.getPieces()) {
                if (d.getId() != null && d.getId().equals(pieceId)) {
                    doc = d;
                    break;
                }
            }
        }
        if (doc == null) {
            throw new BusinessException("Pièce introuvable", "PIECE_NOT_FOUND");
        }
        return fileStorageService.downloadFile(doc.getFileId());
    }

    public String getPieceFileName(String verificationId, String pieceId) {
        Verification v = verificationRepository.findById(verificationId)
                .orElseThrow(() -> new BusinessException("Vérification introuvable", "VERIFICATION_NOT_FOUND"));
        if (v.getPieces() != null) {
            for (VerificationDoc d : v.getPieces()) {
                if (d.getId() != null && d.getId().equals(pieceId)) {
                    return d.getNomFichier();
                }
            }
        }
        return "piece";
    }

    private void checkVerificationAccess(Verification v) {
        if (hasRole(Role.ADMIN) || hasRole(Role.RECRUITER)) return;
        if (hasRole(Role.CANDIDATE)) {
            String userId = CurrentUserService.getCurrentUserId();
            CandidateProfile cp = candidateProfileRepository.findByUserId(userId).orElse(null);
            if (cp != null && v.getCandidateId().equals(cp.getId())) return;
        }
        if (hasRole(Role.COMPANY)) {
            String userId = CurrentUserService.getCurrentUserId();
            CompanyProfile cp = companyProfileRepository.findByUserId(userId).orElse(null);
            if (cp != null && v.getCandidateId().equals(cp.getId())) return;
        }
        throw new BusinessException("Accès refusé", "FORBIDDEN");
    }

    private boolean hasRole(Role role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null) return false;
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + role.name()));
    }

    private Verification createEmptyVerification(String candidateId) {
        Verification v = Verification.builder()
                .candidateId(candidateId)
                .pieces(new ArrayList<>())
                .statut(VerificationStatus.EN_ATTENTE)
                .createdAt(LocalDateTime.now())
                .build();
        return verificationRepository.save(v);
    }

}
