package com.rhconnect.service;

import com.rhconnect.ai.AIProvider;
import com.rhconnect.dto.response.AIRResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.Application;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.Offer;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.OfferRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Analyses IA d'une offre : réservées à l'entreprise propriétaire et à l'équipe. */
@ExtendWith(MockitoExtension.class)
class AIServiceTest {

    @Mock private AIProvider aiProvider;
    @Mock private OfferRepository offerRepository;
    @Mock private CandidateProfileRepository candidateProfileRepository;
    @Mock private ApplicationRepository applicationRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @InjectMocks private AIService service;

    @BeforeEach
    void uneOffre() {
        when(offerRepository.findById("o1")).thenReturn(Optional.of(
                Offer.builder().id("o1").companyId("k1").title("Dev").description("Court").build()));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(String userId, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private void loginAsCompany(String userId, String companyId) {
        loginAs(userId, "COMPANY");
        when(companyProfileRepository.findByUserId(userId)).thenReturn(Optional.of(
                CompanyProfile.builder().id(companyId).userId(userId).build()));
    }

    @Test
    void une_entreprise_n_analyse_pas_les_candidatures_d_une_autre() {
        loginAsCompany("u2", "k2");

        assertEquals("FORBIDDEN",
                assertThrows(BusinessException.class, () -> service.analyserCandidatures("o1")).getCode());
        assertEquals("FORBIDDEN",
                assertThrows(BusinessException.class, () -> service.conseilsOffre("o1")).getCode());
        verifyNoInteractions(applicationRepository);
    }

    @Test
    void l_entreprise_proprietaire_recoit_les_conseils_de_son_offre() {
        loginAsCompany("u1", "k1");
        when(applicationRepository.findByOfferId("o1")).thenReturn(List.of(
                Application.builder().matchingScore(20).build(), Application.builder().matchingScore(40).build()));

        AIRResponse r = service.conseilsOffre("o1");

        assertEquals("available", r.getStatus());
        Map<?, ?> data = (Map<?, ?>) r.getData();
        assertEquals(30L, data.get("scoreMatchingMoyen"));
        assertEquals(2, data.get("nbCandidatures"));
        assertEquals(3, ((List<?>) data.get("conseils")).size(), "compétences, score faible, description courte");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "RECRUITER"})
    void l_equipe_accede_aux_analyses_de_toutes_les_offres(String role) {
        loginAs("equipe", role);
        when(applicationRepository.findByOfferId("o1")).thenReturn(List.of());

        assertEquals("available", service.conseilsOffre("o1").getStatus());
        verifyNoInteractions(companyProfileRepository);
    }
}
