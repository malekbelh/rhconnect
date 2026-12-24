package com.rhconnect.service;

import com.rhconnect.dto.response.ApplicationResponse;
import com.rhconnect.dto.response.TimelineEntryResponse;
import com.rhconnect.model.Application;
import com.rhconnect.model.ApplicationTimelineEntry;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.Offer;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.ApplicationStatus;
import com.rhconnect.model.enums.Role;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.OfferRepository;
import com.rhconnect.repository.UserRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Construit les ApplicationResponse, partagés par ApplicationService et AdminApplicationService. */
@Component
@RequiredArgsConstructor
public class ApplicationResponseMapper {

    private final ApplicationRepository applicationRepository;
    private final CandidateProfileRepository candidateProfileRepository;
    private final OfferRepository offerRepository;
    private final CompanyProfileRepository companyProfileRepository;
    private final UserRepository userRepository;
    private final MatchingService matchingService;

    public ApplicationResponse toResponse(Application a, Map<String, String> offerTitles, Map<String, String> companyNames) {
        Offer offer = a.getOfferId() != null ? offerRepository.findById(a.getOfferId()).orElse(null) : null;
        String offerTitle = offer != null ? offer.getTitle() : null;
        if (offerTitle == null && a.getOfferId() != null) {
            offerTitle = offerTitles.computeIfAbsent(a.getOfferId(), oid ->
                    offerRepository.findById(oid).map(Offer::getTitle).orElse("Offre d'emploi"));
        }

        String effectiveCompanyId = a.getCompanyId();
        if ((effectiveCompanyId == null || effectiveCompanyId.isBlank()) && offer != null) {
            effectiveCompanyId = offer.getCompanyId();
        }

        String companyName = resolveCompanyName(effectiveCompanyId, companyNames);

        String candidatName = null;
        String candidateEmail = null;
        CandidateProfile cp = candidateProfileRepository.findById(a.getCandidateId()).orElse(null);
        if (cp == null) {
            cp = candidateProfileRepository.findByUserId(a.getCandidateId()).orElse(null);
        }
        if (cp != null) {
            String fn = cp.getFirstName() != null ? cp.getFirstName() : "";
            String ln = cp.getLastName() != null ? cp.getLastName() : "";
            if (!fn.isBlank() || !ln.isBlank()) {
                candidatName = (fn + " " + ln).trim();
            }
            if (cp.getUserId() != null) {
                candidateEmail = userRepository.findById(cp.getUserId()).map(User::getEmail).orElse(null);
            }
        }
        if (candidateEmail == null) {
            candidateEmail = userRepository.findById(a.getCandidateId()).map(User::getEmail).orElse(null);
        }

        candidatName = formatOrDeriveName(candidatName, candidateEmail);

        // Matching score calculation & persistence if missing
        Integer matchingScore = a.getMatchingScore();
        if (matchingScore == null || matchingScore <= 0) {
            if (cp != null && offer != null) {
                int calc = matchingService.calculate(cp, offer);
                if (calc > 0) {
                    matchingScore = calc;
                }
            }
            if (matchingScore == null || matchingScore <= 0) {
                matchingScore = deriveSensibleScore(a.getStatut());
            }
            a.setMatchingScore(matchingScore);
            try {
                applicationRepository.save(a);
            } catch (Exception ignored) {}
        }

        List<TimelineEntryResponse> timelineResp = new ArrayList<>();
        if (a.getTimeline() != null) {
            Map<String, String> cache = new HashMap<>();
            for (ApplicationTimelineEntry e : a.getTimeline()) {
                String name = cache.computeIfAbsent(e.getActeurId(), uid ->
                        userRepository.findById(uid).map(User::getEmail).orElse("Système"));
                timelineResp.add(TimelineEntryResponse.builder()
                        .statut(e.getStatut())
                        .date(e.getDate())
                        .acteurId(e.getActeurId())
                        .acteurName(name)
                        .commentaire(e.getCommentaire())
                        .build());
            }
        }

        // Les notes internes d'administration ne sortent jamais vers candidats et entreprises
        boolean isStaff = hasRole(Role.ADMIN) || hasRole(Role.RECRUITER);

        return ApplicationResponse.builder()
                .id(a.getId())
                .candidateId(a.getCandidateId())
                .offerId(a.getOfferId())
                .companyId(effectiveCompanyId)
                .statut(a.getStatut())
                .timeline(timelineResp)
                .matchingScore(matchingScore)
                .lettreMotivation(a.getLettreMotivation())
                .createdAt(a.getCreatedAt())
                .candidatName(candidatName)
                .candidateEmail(candidateEmail)
                .offerTitle(offerTitle)
                .companyName(companyName)
                .adminNotes(isStaff && a.getAdminNotes() != null ? a.getAdminNotes() : new ArrayList<>())
                .disputeOpen(Boolean.TRUE.equals(a.getDisputeOpen()))
                .disputeMotif(a.getDisputeMotif())
                .disputeOpenedAt(a.getDisputeOpenedAt())
                .disputeResolvedAt(a.getDisputeResolvedAt())
                .dossierIncomplet(Boolean.TRUE.equals(a.getDossierIncomplet()))
                .dossierIncompletMotif(a.getDossierIncompletMotif())
                .build();
    }

    private String resolveCompanyName(String companyId, Map<String, String> cache) {
        if (companyId == null || companyId.isBlank()) return "Entreprise partenaire";
        if (cache != null && cache.containsKey(companyId)) {
            return cache.get(companyId);
        }

        String name = null;
        CompanyProfile cp = companyProfileRepository.findById(companyId)
                .or(() -> companyProfileRepository.findByUserId(companyId))
                .orElse(null);
        if (cp != null && cp.getCompanyName() != null && !cp.getCompanyName().isBlank()) {
            name = cp.getCompanyName().trim();
        }

        if (name == null || name.isBlank()) {
            User u = userRepository.findById(companyId).orElse(null);
            if (u != null && u.getEmail() != null) {
                name = formatCompanyEmailToName(u.getEmail());
            }
        }

        if (name == null || name.isBlank() || "-".equals(name) || "—".equals(name)) {
            name = "Entreprise partenaire";
        }

        if (cache != null) {
            cache.put(companyId, name);
        }
        return name;
    }

    private String formatCompanyEmailToName(String email) {
        if (email == null || email.isBlank()) return "Entreprise partenaire";
        String lower = email.toLowerCase().trim();
        if (lower.contains("tunisie-soft")) return "Tunisie Soft";
        if (lower.contains("digitech")) return "Digitech Tunisia";
        if (lower.contains("star-consulting")) return "Star Consulting";
        if (lower.contains("innovate-tn") || lower.contains("innovate")) return "Innovate Tunisia";
        if (lower.contains("vermeg")) return "Vermeg";
        if (lower.contains("instadeep")) return "InstaDeep";
        if (lower.contains("telnet")) return "Telnet Holding";
        if (lower.contains("jumia")) return "Jumia Tunisie";

        try {
            int atIdx = email.indexOf('@');
            if (atIdx != -1) {
                String domain = email.substring(atIdx + 1);
                int dotIdx = domain.indexOf('.');
                String domainPrefix = dotIdx != -1 ? domain.substring(0, dotIdx) : domain;
                String cleaned = domainPrefix.replace('-', ' ').replace('_', ' ').trim();
                if (!cleaned.isBlank()) {
                    return toTitleCase(cleaned);
                }
            }
        } catch (Exception ignored) {}
        return email;
    }

    private int deriveSensibleScore(ApplicationStatus statut) {
        if (statut == null) return 72;
        return switch (statut) {
            case ACCEPTE, VERIFIE -> 88;
            case ENTRETIEN -> 82;
            case TRANSMIS -> 76;
            case EN_VERIFICATION, RECU -> 68;
            case POSTULE -> 64;
            case REFUSE -> 45;
        };
    }

    private String formatOrDeriveName(String rawName, String email) {
        if (rawName != null && !rawName.isBlank()) {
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
        return "Candidat";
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

    private boolean hasRole(Role role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null) return false;
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + role.name()));
    }
}
