package com.rhconnect.service;

import com.rhconnect.dto.request.SubmitApplicationRequest;
import com.rhconnect.dto.request.UpdateApplicationStatusRequest;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.Application;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.Offer;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.ApplicationStatus;
import com.rhconnect.model.enums.OfferStatus;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.OfferRepository;
import com.rhconnect.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock private ApplicationRepository applicationRepository;
    @Mock private CandidateProfileRepository candidateProfileRepository;
    @Mock private OfferRepository offerRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private MatchingService matchingService;
    @Mock private UserNotificationService userNotificationService;
    @Mock private EmailNotificationService emailNotificationService;
    private ApplicationService service;

    /** Le vrai mapper, sur les mêmes mocks : les réponses sont construites comme en production. */
    @BeforeEach
    void setUp() {
        ApplicationResponseMapper mapper = new ApplicationResponseMapper(applicationRepository, candidateProfileRepository,
                offerRepository, companyProfileRepository, userRepository, matchingService);
        service = new ApplicationService(applicationRepository, candidateProfileRepository, offerRepository,
                companyProfileRepository, userRepository, matchingService, userNotificationService, emailNotificationService, mapper);
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(String userId, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    @Test
    void candidate_cannot_change_an_application_status() {
        loginAs("u1", "CANDIDATE");
        when(applicationRepository.findById("a1")).thenReturn(Optional.of(
                Application.builder().id("a1").candidateId("c1").companyId("k1").statut(ApplicationStatus.VERIFIE).build()));
        UpdateApplicationStatusRequest request = new UpdateApplicationStatusRequest();
        request.setStatut(ApplicationStatus.ACCEPTE);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.updateApplicationStatus("a1", request));

        assertEquals(403, ex.getHttpStatus());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void company_cannot_change_an_application_to_another_companys_offer() {
        loginAsCompany("k1");
        givenApplication("k2", ApplicationStatus.TRANSMIS);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.updateApplicationStatus("a1", statusRequest(ApplicationStatus.ACCEPTE)));

        assertEquals(403, ex.getHttpStatus());
        verify(applicationRepository, never()).save(any());
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "TRANSMIS, VERIFIE",   // statut réservé à l'administration
            "ENTRETIEN, TRANSMIS", // retour en arrière
            "REFUSE, ACCEPTE"      // décision finale
    })
    void company_cannot_make_an_invalid_transition(ApplicationStatus from, ApplicationStatus to) {
        loginAsCompany("k1");
        givenApplication("k1", from);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.updateApplicationStatus("a1", statusRequest(to)));

        assertEquals("INVALID_STATUS_TRANSITION", ex.getCode());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void company_moves_its_own_application_forward_and_the_change_is_traced() {
        loginAsCompany("k1");
        givenApplication("k1", ApplicationStatus.TRANSMIS);
        when(applicationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.updateApplicationStatus("a1", statusRequest(ApplicationStatus.ENTRETIEN));

        ArgumentCaptor<Application> saved = ArgumentCaptor.forClass(Application.class);
        // toResponse() enregistre aussi le score de matching manquant
        verify(applicationRepository, atLeastOnce()).save(saved.capture());
        assertEquals(ApplicationStatus.ENTRETIEN, saved.getValue().getStatut());
        assertEquals("u-company", saved.getValue().getTimeline().get(0).getActeurId());
    }

    @Test
    void cannot_apply_to_an_unpublished_offer() {
        loginAs("u1", "CANDIDATE");
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(CandidateProfile.builder().id("c1").build()));
        when(matchingService.isDossierComplet(any())).thenReturn(true);
        when(offerRepository.findById("o1")).thenReturn(Optional.of(Offer.builder().id("o1").statut(OfferStatus.DRAFT).build()));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.submitApplication(submit("o1")));

        assertEquals("OFFER_NOT_ACTIVE", ex.getCode());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void cannot_apply_to_an_expired_offer() {
        loginAs("u1", "CANDIDATE");
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(CandidateProfile.builder().id("c1").build()));
        when(matchingService.isDossierComplet(any())).thenReturn(true);
        when(offerRepository.findById("o1")).thenReturn(Optional.of(Offer.builder().id("o1")
                .statut(OfferStatus.ACTIVE).dateExpiration(LocalDate.now().minusDays(1)).build()));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.submitApplication(submit("o1")));

        assertEquals("OFFER_EXPIRED", ex.getCode());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void offer_is_open_until_the_end_of_its_expiration_day() {
        Offer.OfferBuilder offer = Offer.builder().statut(OfferStatus.ACTIVE);
        assertTrue(offer.dateExpiration(null).build().isOpen());
        assertTrue(offer.dateExpiration(LocalDate.now()).build().isOpen());
        assertFalse(offer.dateExpiration(LocalDate.now().minusDays(1)).build().isOpen());
    }

    @Test
    void company_owner_is_notified_of_a_new_application() {
        loginAs("u1", "CANDIDATE");
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(CandidateProfile.builder().id("c1").userId("u1").build()));
        when(matchingService.isDossierComplet(any())).thenReturn(true);
        when(matchingService.calculate(any(), any())).thenReturn(80);
        when(offerRepository.findById("o1")).thenReturn(Optional.of(
                Offer.builder().id("o1").companyId("k1").title("Dev").statut(OfferStatus.ACTIVE).build()));
        when(applicationRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(companyProfileRepository.findById("k1")).thenReturn(Optional.of(CompanyProfile.builder().id("k1").userId("owner").companyName("K").build()));
        when(userRepository.findById(anyString())).thenReturn(Optional.empty());
        when(userRepository.findById("owner")).thenReturn(Optional.of(User.builder().id("owner").email("k@k.tn").build()));

        service.submitApplication(submit("o1"));

        verify(userNotificationService).createCompanyNotification(eq("owner"), any(), any(), any(), any());
    }

    private void loginAsCompany(String companyId) {
        loginAs("u-company", "COMPANY");
        when(companyProfileRepository.findByUserId("u-company"))
                .thenReturn(Optional.of(CompanyProfile.builder().id(companyId).userId("u-company").build()));
    }

    private void givenApplication(String companyId, ApplicationStatus statut) {
        when(applicationRepository.findById("a1")).thenReturn(Optional.of(
                Application.builder().id("a1").candidateId("c1").offerId("o1").companyId(companyId).statut(statut).build()));
    }

    private UpdateApplicationStatusRequest statusRequest(ApplicationStatus statut) {
        return UpdateApplicationStatusRequest.builder().statut(statut).build();
    }

    private SubmitApplicationRequest submit(String offerId) {
        SubmitApplicationRequest request = new SubmitApplicationRequest();
        request.setOfferId(offerId);
        return request;
    }
}
