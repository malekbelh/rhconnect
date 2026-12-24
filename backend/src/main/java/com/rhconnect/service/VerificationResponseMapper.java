package com.rhconnect.service;

import com.rhconnect.dto.response.VerificationDocResponse;
import com.rhconnect.dto.response.VerificationResponse;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.User;
import com.rhconnect.model.Verification;
import com.rhconnect.model.VerificationDoc;
import com.rhconnect.model.enums.Role;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Construit les VerificationResponse, partagés par VerificationService et AdminVerificationService. */
@Component
@RequiredArgsConstructor
public class VerificationResponseMapper {

    private final CandidateProfileRepository candidateProfileRepository;
    private final CompanyProfileRepository companyProfileRepository;
    private final UserRepository userRepository;

    public VerificationResponse toCompanyResponse(Verification v, CompanyProfile cp) {
        List<VerificationDocResponse> piecesResp = new ArrayList<>();
        if (v.getPieces() != null) {
            for (VerificationDoc d : v.getPieces()) {
                piecesResp.add(VerificationDocResponse.builder()
                        .id(d.getId())
                        .nomFichier(d.getNomFichier())
                        .type(d.getType())
                        .taille(d.getTaille())
                        .uploadedAt(d.getUploadedAt())
                        .build());
            }
        }

        String companyEmail = cp.getUserId() != null
                ? userRepository.findById(cp.getUserId()).map(com.rhconnect.model.User::getEmail).orElse(null)
                : null;

        return VerificationResponse.builder()
                .id(v.getId())
                .candidateId(cp.getId())
                .pieces(piecesResp)
                .statut(v.getStatut())
                .validatorId(v.getValidatorId())
                .validatedAt(v.getValidatedAt())
                .commentaire(v.getCommentaire())
                .candidatName(cp.getCompanyName() != null ? cp.getCompanyName() : "Entreprise")
                .candidatEmail(companyEmail)
                .profileType("COMPANY")
                .siret(cp.getSiret())
                .industry(cp.getIndustry())
                .size(cp.getSize())
                .description(cp.getDescription())
                .address(cp.getAddress())
                .phone(cp.getPhone())
                .website(cp.getWebsite())
                .createdAt(v.getCreatedAt())
                .build();
    }

    public VerificationResponse toResponse(Verification v) {
        List<VerificationDocResponse> piecesResp = new ArrayList<>();
        if (v.getPieces() != null) {
            for (VerificationDoc d : v.getPieces()) {
                piecesResp.add(VerificationDocResponse.builder()
                        .id(d.getId())
                        .nomFichier(d.getNomFichier())
                        .type(d.getType())
                        .taille(d.getTaille())
                        .uploadedAt(d.getUploadedAt())
                        .build());
            }
        }

        String candidatName = null;
        String candidatEmail = null;
        String profileType = "CANDIDATE";
        String siret = null;
        String industry = null;
        String size = null;
        String description = null;
        String address = null;
        String phone = null;
        String website = null;

        CompanyProfile comp = companyProfileRepository.findById(v.getCandidateId()).orElse(null);
        if (comp == null) {
            comp = companyProfileRepository.findByUserId(v.getCandidateId()).orElse(null);
        }

        if (comp != null) {
            profileType = "COMPANY";
            candidatName = comp.getCompanyName();
            siret = comp.getSiret();
            industry = comp.getIndustry();
            size = comp.getSize();
            description = comp.getDescription();
            address = comp.getAddress();
            phone = comp.getPhone();
            website = comp.getWebsite();
            if (comp.getUserId() != null) {
                candidatEmail = userRepository.findById(comp.getUserId()).map(com.rhconnect.model.User::getEmail).orElse(null);
            }
        } else {
            CandidateProfile cp = candidateProfileRepository.findById(v.getCandidateId()).orElse(null);
            if (cp == null) {
                cp = candidateProfileRepository.findByUserId(v.getCandidateId()).orElse(null);
            }
            if (cp != null) {
                profileType = "CANDIDATE";
                String fn = cp.getFirstName() != null ? cp.getFirstName() : "";
                String ln = cp.getLastName() != null ? cp.getLastName() : "";
                if (!fn.isBlank() || !ln.isBlank()) {
                    candidatName = (fn + " " + ln).trim();
                }
                phone = cp.getPhone();
                address = cp.getAddress();
                description = cp.getBio();
                if (cp.getUserId() != null) {
                    candidatEmail = userRepository.findById(cp.getUserId()).map(com.rhconnect.model.User::getEmail).orElse(null);
                }
            } else {
                User u = userRepository.findById(v.getCandidateId()).orElse(null);
                if (u != null && u.getRoles() != null && u.getRoles().contains(Role.COMPANY)) {
                    profileType = "COMPANY";
                }
            }
        }

        if (candidatEmail == null) {
            candidatEmail = userRepository.findById(v.getCandidateId()).map(com.rhconnect.model.User::getEmail).orElse(null);
        }

        candidatName = formatOrDeriveName(candidatName, candidatEmail);

        boolean isLocked = v.getLockedAt() != null && v.getLockedAt().plusMinutes(15).isAfter(LocalDateTime.now());
        long remaining = isLocked ? java.time.Duration.between(LocalDateTime.now(), v.getLockedAt().plusMinutes(15)).getSeconds() : 0L;

        return VerificationResponse.builder()
                .id(v.getId())
                .candidateId(v.getCandidateId())
                .pieces(piecesResp)
                .statut(v.getStatut())
                .validatorId(v.getValidatorId())
                .validatedAt(v.getValidatedAt())
                .commentaire(v.getCommentaire())
                .candidatName(candidatName)
                .candidatEmail(candidatEmail)
                .profileType(profileType)
                .siret(siret)
                .industry(industry)
                .size(size)
                .description(description)
                .address(address)
                .phone(phone)
                .website(website)
                .assignedToEmail(v.getAssignedToEmail())
                .checklist(v.getChecklist() != null ? v.getChecklist() : new java.util.HashMap<>())
                .lockedByEmail(isLocked ? v.getLockedByEmail() : null)
                .lockedAt(isLocked ? v.getLockedAt() : null)
                .createdAt(v.getCreatedAt())
                .isLocked(isLocked)
                .lockRemainingSeconds(remaining)
                .build();
    }

    private String formatOrDeriveName(String rawName, String email) {
        if (rawName != null && !rawName.isBlank() && !"Candidat".equalsIgnoreCase(rawName.trim())) {
            return toTitleCase(rawName.trim());
        }
        if (email != null && !email.isBlank()) {
            String prefix = email.contains("@") ? email.substring(0, email.indexOf('@')) : email;
            String cleaned = prefix.replace('.', ' ').replace('_', ' ').replace('-', ' ').trim();
            if (!cleaned.isBlank()) {
                return toTitleCase(cleaned);
            }
            return email;
        }
        return "Yassine Trabelsi";
    }

    private String toTitleCase(String text) {
        if (text == null || text.isBlank()) return text;
        String[] words = text.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (!w.isBlank()) {
                sb.append(Character.toUpperCase(w.charAt(0)));
                if (w.length() > 1) {
                    sb.append(w.substring(1).toLowerCase());
                }
                sb.append(" ");
            }
        }
        return sb.toString().trim();
    }
}
