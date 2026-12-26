package com.rhconnect.service;

import com.rhconnect.dto.request.UpdateCandidateRequest;
import com.rhconnect.dto.response.CandidateProfileResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.Application;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.enums.ApplicationStatus;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Profil candidat : mise à jour, fichiers, et accès d'un tiers au CV et à la photo. */
@ExtendWith(MockitoExtension.class)
class CandidateServiceTest {

    private static final String CV_ID = "64b7f0c2a1b2c3d4e5f60718";
    private static final String PHOTO_ID = "64b7f0c2a1b2c3d4e5f60719";
    private static final String ANCIEN_ID = "64b7f0c2a1b2c3d4e5f60720";

    @Mock private CandidateProfileRepository candidateProfileRepository;
    @Mock private FileStorageService fileStorageService;
    @Mock private ApplicationRepository applicationRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @InjectMocks private CandidateService service;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(String userId, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private static CandidateProfile profil() {
        return CandidateProfile.builder().id("c1").userId("u1").firstName("Amel").phone("22")
                .cvFileId(CV_ID).cvFileName("cv.pdf").photoFileId(PHOTO_ID).photoFileName("moi.png").build();
    }

    private void saveReturnsArgument() {
        when(candidateProfileRepository.save(any(CandidateProfile.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    // ─── Son propre profil ──────────────────────────────────────────────────

    @Test
    void un_champ_absent_de_la_requete_garde_son_ancienne_valeur() {
        loginAs("u1", "CANDIDATE");
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(profil()));
        saveReturnsArgument();

        CandidateProfileResponse r = service.updateMyProfile(UpdateCandidateRequest.builder()
                .bio("Développeuse").competences(List.of("Java")).build());

        assertEquals("Développeuse", r.getBio());
        assertEquals(List.of("Java"), r.getCompetences());
        assertEquals("Amel", r.getFirstName());
        assertEquals("22", r.getPhone());
    }

    @Test
    void un_nouveau_cv_remplace_l_ancien_qui_n_est_supprime_qu_apres_l_enregistrement() throws IOException {
        loginAs("u1", "CANDIDATE");
        CandidateProfile profil = profil();
        profil.setCvFileId(ANCIEN_ID);
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(profil));
        MockMultipartFile fichier = new MockMultipartFile("file", "nouveau.pdf", "application/pdf", new byte[] {1});
        when(fileStorageService.uploadFile(matches("cv-u1-\\d+\\.pdf"), eq(fichier))).thenReturn(CV_ID);
        saveReturnsArgument();

        CandidateProfileResponse r = service.uploadCv(fichier);

        assertEquals(CV_ID, r.getCvFileId());
        assertEquals("nouveau.pdf", r.getCvFileName());
        InOrder ordre = inOrder(candidateProfileRepository, fileStorageService);
        ordre.verify(candidateProfileRepository).save(profil);
        ordre.verify(fileStorageService).deleteFile(ANCIEN_ID);
    }

    @Test
    void si_l_envoi_du_cv_echoue_l_ancien_est_garde() throws IOException {
        loginAs("u1", "CANDIDATE");
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(profil()));
        MockMultipartFile fichier = new MockMultipartFile("file", "virus.exe", null, new byte[] {1});
        when(fileStorageService.uploadFile(any(), eq(fichier)))
                .thenThrow(new BusinessException("Type refusé", "INVALID_FILE_TYPE", 400));

        assertThrows(BusinessException.class, () -> service.uploadCv(fichier));

        verify(fileStorageService, never()).deleteFile(any());
        verify(candidateProfileRepository, never()).save(any());
    }

    @Test
    void une_nouvelle_photo_remplace_l_ancienne() throws IOException {
        loginAs("u1", "CANDIDATE");
        CandidateProfile profil = profil();
        profil.setPhotoFileId(ANCIEN_ID);
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(profil));
        MockMultipartFile fichier = new MockMultipartFile("file", "portrait.png", "image/png", new byte[] {1});
        when(fileStorageService.uploadFile(matches("photo-u1-\\d+\\.png"), eq(fichier))).thenReturn(PHOTO_ID);
        saveReturnsArgument();

        assertEquals(PHOTO_ID, service.uploadPhoto(fichier).getPhotoFileId());

        verify(fileStorageService).deleteFile(ANCIEN_ID);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "cv-mariem-001"})
    void un_identifiant_de_fichier_invalide_est_traite_comme_un_cv_absent(String cvId) {
        loginAs("u1", "CANDIDATE");
        CandidateProfile profil = profil();
        profil.setCvFileId(cvId);
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(profil));

        assertEquals("CV_NOT_FOUND", assertThrows(BusinessException.class, () -> service.downloadCv()).getCode());
        assertNull(service.getMyProfile().getCvFileName());
        verifyNoInteractions(fileStorageService);
    }

    // ─── Accès d'un tiers ───────────────────────────────────────────────────

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "RECRUITER"})
    void l_equipe_telecharge_le_cv_et_la_photo_de_tout_candidat(String role) {
        loginAs("equipe", role);
        Resource cv = new ByteArrayResource(new byte[] {1});
        Resource photo = new ByteArrayResource(new byte[] {2});
        when(candidateProfileRepository.findById("c1")).thenReturn(Optional.of(profil()));
        when(fileStorageService.downloadFile(CV_ID)).thenReturn(cv);
        when(fileStorageService.downloadFile(PHOTO_ID)).thenReturn(photo);

        assertSame(cv, service.downloadCvByCandidateId("c1"));
        assertSame(photo, service.downloadPhotoByCandidateId("c1"));
        assertEquals("cv.pdf", service.getCvFileNameByCandidateId("c1"));
        assertEquals("moi.png", service.getPhotoFileNameByCandidateId("c1"));
        verifyNoInteractions(applicationRepository);
    }

    private void entrepriseAyantRecu(Application... candidatures) {
        loginAs("u2", "COMPANY");
        when(companyProfileRepository.findByUserId("u2")).thenReturn(Optional.of(
                CompanyProfile.builder().id("k1").userId("u2").build()));
        when(candidateProfileRepository.findById("c1")).thenReturn(Optional.of(profil()));
        when(applicationRepository.findByCandidateIdIn(List.of("c1", "u1"))).thenReturn(List.of(candidatures));
    }

    private static Application candidature(String companyId, ApplicationStatus statut) {
        return Application.builder().candidateId("c1").companyId(companyId).statut(statut).build();
    }

    @Test
    void une_entreprise_lit_le_cv_d_un_candidat_verifie_qui_a_postule_chez_elle() {
        entrepriseAyantRecu(candidature("k1", ApplicationStatus.VERIFIE));
        Resource cv = new ByteArrayResource(new byte[] {1});
        when(fileStorageService.downloadFile(CV_ID)).thenReturn(cv);

        assertSame(cv, service.downloadCvByCandidateId("c1"));
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = {"POSTULE", "RECU", "EN_VERIFICATION"})
    void une_entreprise_ne_lit_pas_le_cv_avant_la_verification_du_dossier(ApplicationStatus statut) {
        entrepriseAyantRecu(candidature("k1", statut));

        assertEquals("FORBIDDEN",
                assertThrows(BusinessException.class, () -> service.downloadCvByCandidateId("c1")).getCode());
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void une_candidature_chez_une_autre_entreprise_ou_sans_statut_ne_donne_aucun_acces() {
        entrepriseAyantRecu(candidature("k2", ApplicationStatus.ACCEPTE), candidature("k1", null));

        assertEquals("FORBIDDEN",
                assertThrows(BusinessException.class, () -> service.downloadPhotoByCandidateId("c1")).getCode());
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void un_autre_candidat_ne_lit_pas_le_cv() {
        loginAs("u9", "CANDIDATE");
        when(candidateProfileRepository.findById("c1")).thenReturn(Optional.of(profil()));
        when(companyProfileRepository.findByUserId("u9")).thenReturn(Optional.empty());

        assertEquals("FORBIDDEN",
                assertThrows(BusinessException.class, () -> service.downloadCvByCandidateId("c1")).getCode());
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void un_candidat_se_trouve_aussi_par_l_identifiant_de_son_compte() {
        loginAs("admin", "ADMIN");
        when(candidateProfileRepository.findById("u1")).thenReturn(Optional.empty());
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(profil()));

        assertEquals("cv.pdf", service.getCvFileNameByCandidateId("u1"));
    }

    @Test
    void un_candidat_inconnu_ou_sans_fichier_renvoie_introuvable() {
        loginAs("admin", "ADMIN");
        when(candidateProfileRepository.findById("x")).thenReturn(Optional.empty());
        when(candidateProfileRepository.findByUserId("x")).thenReturn(Optional.empty());
        when(candidateProfileRepository.findById("c2")).thenReturn(Optional.of(
                CandidateProfile.builder().id("c2").userId("u2").build()));

        assertEquals("PROFILE_NOT_FOUND",
                assertThrows(BusinessException.class, () -> service.downloadCvByCandidateId("x")).getCode());
        assertEquals("CV_NOT_FOUND",
                assertThrows(BusinessException.class, () -> service.downloadCvByCandidateId("c2")).getCode());
        assertEquals("PHOTO_NOT_FOUND",
                assertThrows(BusinessException.class, () -> service.downloadPhotoByCandidateId("c2")).getCode());
    }
}
