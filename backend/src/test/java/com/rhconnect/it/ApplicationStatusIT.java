package com.rhconnect.it;

import com.rhconnect.model.Application;
import com.rhconnect.model.Offer;
import com.rhconnect.model.enums.ApplicationStatus;
import com.rhconnect.model.enums.OfferStatus;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.OfferRepository;
import com.rhconnect.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Point chaud OWASP A01 (Phase 2) : PUT /api/applications/{id} change le statut d'une
 * candidature. Seule l'entreprise propriétaire de l'offre (ou le staff) peut le faire.
 */
class ApplicationStatusIT extends AbstractIT {

    @Autowired private UserRepository users;
    @Autowired private CandidateProfileRepository candidates;
    @Autowired private CompanyProfileRepository companies;
    @Autowired private OfferRepository offers;
    @Autowired private ApplicationRepository applications;

    private String candidateToken;
    private String ownerToken;
    private String otherCompanyToken;
    private String applicationId;

    @BeforeEach
    void creerUneCandidatureTransmise() {
        candidateToken = register("candidat@test.tn", "CANDIDATE", Map.of("firstName", "Amel"));
        ownerToken = register("rh@acme.tn", "COMPANY", Map.of("companyName", "Acme"));
        otherCompanyToken = register("rh@autre.tn", "COMPANY", Map.of("companyName", "Autre"));

        String candidateId = candidates.findByUserId(userId("candidat@test.tn")).orElseThrow().getId();
        String companyId = companies.findByUserId(userId("rh@acme.tn")).orElseThrow().getId();
        Offer offer = offers.save(Offer.builder().companyId(companyId).title("Développeur Java")
                .statut(OfferStatus.ACTIVE).build());
        applicationId = applications.save(Application.builder().candidateId(candidateId)
                .offerId(offer.getId()).companyId(companyId).statut(ApplicationStatus.TRANSMIS).build()).getId();
    }

    @Test
    void un_candidat_ne_peut_pas_changer_le_statut() {
        ResponseEntity<Map> response = changerStatut(candidateToken, "ACCEPTE");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(ApplicationStatus.TRANSMIS, statutEnBase());
    }

    @Test
    void une_autre_entreprise_ne_peut_pas_changer_le_statut() {
        ResponseEntity<Map> response = changerStatut(otherCompanyToken, "ENTRETIEN");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(ApplicationStatus.TRANSMIS, statutEnBase());
    }

    @Test
    void l_entreprise_proprietaire_fait_avancer_la_candidature() {
        ResponseEntity<Map> response = changerStatut(ownerToken, "ENTRETIEN");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("ENTRETIEN", response.getBody().get("statut"));
        assertEquals(ApplicationStatus.ENTRETIEN, statutEnBase());
    }

    @Test
    void sans_token_la_requete_est_refusee_en_401() {
        ResponseEntity<Map> response = changerStatut(null, "ENTRETIEN");

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals(ApplicationStatus.TRANSMIS, statutEnBase());
    }

    private ResponseEntity<Map> changerStatut(String token, String statut) {
        return exchange(HttpMethod.PUT, "/api/applications/" + applicationId, token, Map.of("statut", statut), Map.class);
    }

    private ApplicationStatus statutEnBase() {
        return applications.findById(applicationId).orElseThrow().getStatut();
    }

    private String userId(String email) {
        return users.findByEmail(email).orElseThrow().getId();
    }
}
