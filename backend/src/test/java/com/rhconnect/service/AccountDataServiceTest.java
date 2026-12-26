package com.rhconnect.service;

import com.rhconnect.model.Application;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.Offer;
import com.rhconnect.model.RefreshToken;
import com.rhconnect.model.UserSettings;
import com.rhconnect.model.Verification;
import com.rhconnect.model.VerificationDoc;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.OfferRepository;
import com.rhconnect.repository.RefreshTokenRepository;
import com.rhconnect.repository.UserNotificationRepository;
import com.rhconnect.repository.UserSettingsRepository;
import com.rhconnect.repository.VerificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Suppression d'un compte : aucune donnée personnelle ni aucun fichier ne doit rester. */
@ExtendWith(MockitoExtension.class)
class AccountDataServiceTest {

    @Mock private CandidateProfileRepository candidateProfileRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @Mock private ApplicationRepository applicationRepository;
    @Mock private OfferRepository offerRepository;
    @Mock private VerificationRepository verificationRepository;
    @Mock private UserSettingsRepository userSettingsRepository;
    @Mock private UserNotificationRepository userNotificationRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private FileStorageService fileStorageService;
    @InjectMocks private AccountDataService service;

    @Test
    void supprimer_un_candidat_efface_profil_candidatures_dossier_et_fichiers() {
        CandidateProfile profil = CandidateProfile.builder().id("c1").userId("u1")
                .cvFileId("cv").photoFileId("photo").build();
        List<Application> candidatures = List.of(Application.builder().id("a1").build());
        Verification dossier = Verification.builder().id("v1").candidateId("c1").pieces(List.of(
                VerificationDoc.builder().fileId("cin").build(),
                VerificationDoc.builder().fileId("diplome").build())).build();
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(profil));
        when(applicationRepository.findByCandidateIdIn(List.of("c1", "u1"))).thenReturn(candidatures);
        when(verificationRepository.findByCandidateId("c1")).thenReturn(Optional.of(dossier));

        service.deleteAllDataOf("u1");

        verify(applicationRepository).deleteAll(candidatures);
        verify(verificationRepository).delete(dossier);
        verify(candidateProfileRepository).delete(profil);
        for (String fichier : List.of("cv", "photo", "cin", "diplome")) {
            verify(fileStorageService).deleteFile(fichier);
        }
    }

    @Test
    void supprimer_une_entreprise_efface_ses_offres_et_les_candidatures_recues() {
        CompanyProfile profil = CompanyProfile.builder().id("k1").userId("u2").logoFileId("logo").build();
        List<Offer> offres = List.of(Offer.builder().id("o1").build(), Offer.builder().id("o2").build());
        List<Application> recues1 = List.of(Application.builder().id("a1").build());
        List<Application> recues2 = List.of(Application.builder().id("a2").build());
        Verification dossierSansPiece = Verification.builder().id("v2").candidateId("k1").build();
        when(companyProfileRepository.findByUserId("u2")).thenReturn(Optional.of(profil));
        when(offerRepository.findByCompanyId("k1")).thenReturn(offres);
        when(applicationRepository.findByOfferId("o1")).thenReturn(recues1);
        when(applicationRepository.findByOfferId("o2")).thenReturn(recues2);
        when(verificationRepository.findByCandidateId("k1")).thenReturn(Optional.of(dossierSansPiece));

        service.deleteAllDataOf("u2");

        verify(applicationRepository).deleteAll(recues1);
        verify(applicationRepository).deleteAll(recues2);
        verify(offerRepository).deleteAll(offres);
        verify(verificationRepository).delete(dossierSansPiece);
        verify(fileStorageService).deleteFile("logo");
        verify(companyProfileRepository).delete(profil);
    }

    @Test
    void les_reglages_notifications_et_sessions_sont_effaces_meme_sans_profil() {
        UserSettings reglages = new UserSettings();
        List<RefreshToken> sessions = List.of(RefreshToken.builder().token("rt").build());
        when(userSettingsRepository.findByUserId("admin")).thenReturn(Optional.of(reglages));
        when(refreshTokenRepository.findByUserId("admin")).thenReturn(sessions);

        service.deleteAllDataOf("admin");

        verify(userSettingsRepository).delete(reglages);
        verify(userNotificationRepository).deleteByUserId("admin");
        verify(refreshTokenRepository).deleteAll(sessions);
        verify(candidateProfileRepository, never()).delete(any());
        verify(companyProfileRepository, never()).delete(any());
        verifyNoInteractions(fileStorageService, verificationRepository, applicationRepository, offerRepository);
    }
}
