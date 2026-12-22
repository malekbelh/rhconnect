package com.rhconnect.service;

import com.rhconnect.dto.request.ValidateVerificationRequest;
import com.rhconnect.dto.response.VerificationResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.User;
import com.rhconnect.model.Verification;
import com.rhconnect.model.VerificationDoc;
import com.rhconnect.model.enums.VerificationStatus;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.UserRepository;
import com.rhconnect.repository.VerificationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Y2 : tests unitaires de VerificationService (validation des dossiers, verrou de modération, accès aux pièces). */
@ExtendWith(MockitoExtension.class)
class VerificationServiceTest {

    @Mock private VerificationRepository verificationRepository;
    @Mock private CandidateProfileRepository candidateProfileRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private FileStorageService fileStorageService;
    @Mock private ApplicationService applicationService;
    @Mock private UserNotificationService userNotificationService;
    @Mock private EmailNotificationService emailNotificationService;
    @InjectMocks private VerificationService service;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(String userId, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private Verification givenVerification(String id, String ownerId) {
        Verification v = Verification.builder().id(id).candidateId(ownerId)
                .pieces(new ArrayList<>()).statut(VerificationStatus.EN_ATTENTE).build();
        when(verificationRepository.findById(id)).thenReturn(Optional.of(v));
        return v;
    }

    private void saveReturnsArgument() {
        when(verificationRepository.save(any(Verification.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static ValidateVerificationRequest decision(VerificationStatus statut, String commentaire) {
        return ValidateVerificationRequest.builder().statut(statut).commentaire(commentaire).build();
    }

    // ─── Validation d'un dossier ────────────────────────────────────────────

    @Test
    void validation_refuse_un_statut_autre_que_valide_ou_rejete() {
        loginAs("admin1", "ADMIN");
        givenVerification("v1", "c1");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.validateVerification("v1", decision(VerificationStatus.EN_ATTENTE, null)));

        assertEquals("INVALID_STATUS", ex.getCode());
        verify(verificationRepository, never()).save(any());
    }

    @Test
    void valider_un_dossier_candidat_transmet_ses_candidatures_et_le_previent() {
        loginAs("admin1", "ADMIN");
        Verification v = givenVerification("v1", "c1");
        saveReturnsArgument();
        when(candidateProfileRepository.findById("c1")).thenReturn(Optional.of(
                CandidateProfile.builder().id("c1").userId("u1").firstName("amira").lastName("ben ali").build()));
        when(userRepository.findById("u1")).thenReturn(Optional.of(User.builder().id("u1").email("amira@test.tn").build()));

        VerificationResponse response = service.validateVerification("v1", decision(VerificationStatus.VALIDE, "ok"));

        assertEquals(VerificationStatus.VALIDE, v.getStatut());
        assertEquals("admin1", v.getValidatorId());
        assertEquals("Amira Ben Ali", response.getCandidatName());
        verify(applicationService).propagerStatutCandidaturesDuCandidat("c1");
        verify(userNotificationService).createCandidateNotification(
                eq("u1"), eq("VERIFICATION_VALIDATED"), anyString(), anyString(), anyString());
        verify(emailNotificationService).sendVerificationApprovedAsync("amira@test.tn", "amira");
    }

    @Test
    void rejeter_un_dossier_candidat_transmet_le_motif_par_email() {
        loginAs("admin1", "ADMIN");
        givenVerification("v1", "c1");
        saveReturnsArgument();
        when(candidateProfileRepository.findById("c1")).thenReturn(Optional.of(
                CandidateProfile.builder().id("c1").userId("u1").firstName("Amira").build()));
        when(userRepository.findById("u1")).thenReturn(Optional.of(User.builder().id("u1").email("amira@test.tn").build()));

        service.validateVerification("v1", decision(VerificationStatus.REJETE, "CIN illisible"));

        verify(applicationService, never()).propagerStatutCandidaturesDuCandidat(anyString());
        verify(userNotificationService).createCandidateNotification(
                eq("u1"), eq("VERIFICATION_REJECTED"), anyString(), contains("CIN illisible"), anyString());
        verify(emailNotificationService).sendVerificationRejectedAsync("amira@test.tn", "Amira", "CIN illisible");
    }

    @Test
    void valider_un_dossier_entreprise_rend_l_entreprise_et_son_compte_verifies() {
        loginAs("admin1", "ADMIN");
        givenVerification("v1", "k1");
        saveReturnsArgument();
        CompanyProfile company = CompanyProfile.builder().id("k1").userId("u2").companyName("Acme")
                .verifiedStatus(VerificationStatus.EN_ATTENTE).build();
        User companyUser = User.builder().id("u2").email("rh@acme.tn").verified(false).build();
        when(companyProfileRepository.findById("k1")).thenReturn(Optional.of(company));
        when(userRepository.findById("u2")).thenReturn(Optional.of(companyUser));

        VerificationResponse response = service.validateVerification("v1", decision(VerificationStatus.VALIDE, null));

        assertEquals(VerificationStatus.VALIDE, company.getVerifiedStatus());
        assertTrue(companyUser.isVerified());
        verify(companyProfileRepository).save(company);
        verify(userRepository).save(companyUser);
        verify(userNotificationService).createCandidateNotification(
                eq("u2"), eq("COMPANY_VERIFIED"), anyString(), anyString(), anyString());
        assertEquals("COMPANY", response.getProfileType());
        assertEquals("rh@acme.tn", response.getCandidatEmail());
    }

    @Test
    void rejeter_un_dossier_entreprise_retire_la_verification_du_compte() {
        loginAs("admin1", "ADMIN");
        givenVerification("v1", "k1");
        saveReturnsArgument();
        CompanyProfile company = CompanyProfile.builder().id("k1").userId("u2")
                .verifiedStatus(VerificationStatus.VALIDE).build();
        User companyUser = User.builder().id("u2").email("rh@acme.tn").verified(true).build();
        when(companyProfileRepository.findById("k1")).thenReturn(Optional.of(company));
        when(userRepository.findById("u2")).thenReturn(Optional.of(companyUser));

        service.validateVerification("v1", decision(VerificationStatus.REJETE, ""));

        assertEquals(VerificationStatus.REJETE, company.getVerifiedStatus());
        assertFalse(companyUser.isVerified());
        verify(userNotificationService).createCandidateNotification(
                eq("u2"), eq("COMPANY_VERIFICATION_REJECTED"), anyString(),
                contains("Veuillez soumettre de nouvelles pièces"), anyString());
    }

    // ─── Verrou de modération (15 minutes) ──────────────────────────────────

    @Test
    void un_dossier_verrouille_par_un_autre_moderateur_ne_peut_pas_etre_pris() {
        loginAs("mod1", "RECRUITER");
        Verification v = givenVerification("v1", "c1");
        v.setLockedByEmail("autre@rhconnect.tn");
        v.setLockedAt(LocalDateTime.now().minusMinutes(5));
        when(userRepository.findById("mod1")).thenReturn(Optional.of(User.builder().id("mod1").email("moi@rhconnect.tn").build()));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.lockVerification("v1"));

        assertEquals("VERIFICATION_LOCKED", ex.getCode());
        verify(verificationRepository, never()).save(any());
    }

    @Test
    void un_verrou_de_plus_de_15_minutes_peut_etre_repris() {
        loginAs("mod1", "RECRUITER");
        Verification v = givenVerification("v1", "c1");
        v.setLockedByEmail("autre@rhconnect.tn");
        v.setLockedAt(LocalDateTime.now().minusMinutes(20));
        saveReturnsArgument();
        when(userRepository.findById("mod1")).thenReturn(Optional.of(User.builder().id("mod1").email("moi@rhconnect.tn").build()));

        VerificationResponse response = service.lockVerification("v1");

        assertEquals("moi@rhconnect.tn", v.getLockedByEmail());
        assertTrue(response.getIsLocked());
        assertEquals("moi@rhconnect.tn", response.getLockedByEmail());
    }

    @Test
    void un_moderateur_ne_deverrouille_pas_le_dossier_d_un_autre() {
        loginAs("mod1", "RECRUITER");
        Verification v = givenVerification("v1", "c1");
        v.setLockedByEmail("autre@rhconnect.tn");
        v.setLockedAt(LocalDateTime.now());
        when(userRepository.findById("mod1")).thenReturn(Optional.of(User.builder().id("mod1").email("moi@rhconnect.tn").build()));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.unlockVerification("v1"));

        assertEquals(403, ex.getHttpStatus());
        assertEquals("autre@rhconnect.tn", v.getLockedByEmail());
    }

    @Test
    void un_admin_peut_deverrouiller_le_dossier_d_un_autre() {
        loginAs("admin1", "ADMIN");
        Verification v = givenVerification("v1", "c1");
        v.setLockedByEmail("autre@rhconnect.tn");
        v.setLockedAt(LocalDateTime.now());
        saveReturnsArgument();

        VerificationResponse response = service.unlockVerification("v1");

        assertNull(v.getLockedByEmail());
        assertNull(v.getLockedAt());
        assertFalse(response.getIsLocked());
    }

    // ─── Accès aux pièces justificatives ────────────────────────────────────

    @Test
    void un_candidat_ne_telecharge_pas_les_pieces_d_un_autre_candidat() {
        loginAs("u9", "CANDIDATE");
        Verification v = givenVerification("v1", "c1");
        v.getPieces().add(VerificationDoc.builder().id("p1").fileId("f1").build());
        when(candidateProfileRepository.findByUserId("u9")).thenReturn(Optional.of(CandidateProfile.builder().id("c9").build()));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.downloadPiece("v1", "p1"));

        assertEquals(403, ex.getHttpStatus());
        verify(fileStorageService, never()).downloadFile(anyString());
    }

    @Test
    void le_candidat_proprietaire_telecharge_sa_piece() {
        loginAs("u1", "CANDIDATE");
        Verification v = givenVerification("v1", "c1");
        v.getPieces().add(VerificationDoc.builder().id("p1").fileId("f1").build());
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(CandidateProfile.builder().id("c1").build()));
        Resource file = new ByteArrayResource(new byte[]{1, 2, 3});
        when(fileStorageService.downloadFile("f1")).thenReturn(file);

        assertSame(file, service.downloadPiece("v1", "p1"));
    }

    @Test
    void une_piece_inconnue_renvoie_piece_introuvable() {
        loginAs("admin1", "ADMIN");
        givenVerification("v1", "c1");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.downloadPiece("v1", "inconnue"));

        assertEquals("PIECE_NOT_FOUND", ex.getCode());
    }

    // ─── Dépôt d'une pièce ──────────────────────────────────────────────────

    @Test
    void le_premier_depot_met_le_dossier_en_attente_et_previent_les_admins() throws Exception {
        loginAs("u1", "CANDIDATE");
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(
                CandidateProfile.builder().id("c1").userId("u1").firstName("Amira").lastName("Ben Ali").build()));
        Verification v = Verification.builder().id("v1").candidateId("c1").statut(VerificationStatus.REJETE).build();
        when(verificationRepository.findByCandidateId("c1")).thenReturn(Optional.of(v));
        saveReturnsArgument();
        MockMultipartFile fichier = new MockMultipartFile("fichier", "diplome.pdf", "application/pdf", new byte[]{1, 2});
        ArgumentCaptor<String> nomStockage = ArgumentCaptor.forClass(String.class);
        when(fileStorageService.uploadFile(nomStockage.capture(), eq(fichier))).thenReturn("f1");

        VerificationResponse response = service.uploadPiece(fichier, null, "DIPLOME");

        assertEquals(VerificationStatus.EN_ATTENTE, v.getStatut());
        assertTrue(nomStockage.getValue().startsWith("verif-c1-"));
        assertTrue(nomStockage.getValue().endsWith(".pdf"));
        assertEquals(1, response.getPieces().size());
        assertEquals("diplome.pdf", response.getPieces().get(0).getNomFichier());
        verify(userNotificationService).createAdminNotification(
                eq("VERIFICATION_SUBMITTED"), anyString(), contains("Amira Ben Ali"), eq("/admin/verifications/v1"));
    }

    @Test
    void un_depot_sur_un_dossier_deja_valide_ne_le_remet_pas_en_attente() throws Exception {
        loginAs("u1", "CANDIDATE");
        when(candidateProfileRepository.findByUserId("u1")).thenReturn(Optional.of(CandidateProfile.builder().id("c1").userId("u1").build()));
        List<VerificationDoc> pieces = new ArrayList<>(List.of(VerificationDoc.builder().id("p0").build()));
        Verification v = Verification.builder().id("v1").candidateId("c1").pieces(pieces).statut(VerificationStatus.VALIDE).build();
        when(verificationRepository.findByCandidateId("c1")).thenReturn(Optional.of(v));
        saveReturnsArgument();
        MockMultipartFile fichier = new MockMultipartFile("fichier", "cin", "image/png", new byte[]{1});
        when(fileStorageService.uploadFile(anyString(), eq(fichier))).thenReturn("f2");

        service.uploadPiece(fichier, "CIN recto", "CIN");

        assertEquals(VerificationStatus.VALIDE, v.getStatut());
        assertEquals("CIN recto", v.getPieces().get(1).getNomFichier());
        verify(userNotificationService, never()).createAdminNotification(anyString(), anyString(), anyString(), anyString());
    }

    // ─── Listes pour la modération ──────────────────────────────────────────

    @Test
    void un_filtre_de_statut_inconnu_renvoie_tous_les_dossiers_du_plus_recent_au_plus_ancien() {
        Verification ancien = Verification.builder().id("v-ancien").candidateId("c1")
                .createdAt(LocalDateTime.now().minusDays(3)).build();
        Verification recent = Verification.builder().id("v-recent").candidateId("c2")
                .pieces(new ArrayList<>(List.of(VerificationDoc.builder().uploadedAt(LocalDateTime.now()).build()))).build();
        when(verificationRepository.findAll()).thenReturn(new ArrayList<>(List.of(ancien, recent)));

        List<VerificationResponse> result = service.getAllVerifications("pas-un-statut");

        assertEquals(List.of("v-recent", "v-ancien"), result.stream().map(VerificationResponse::getId).toList());
        verify(verificationRepository, never()).findByStatut(any());
    }

    @Test
    void sans_nom_le_dossier_affiche_un_nom_deduit_de_l_email() {
        givenVerification("v1", "c1");
        when(candidateProfileRepository.findById("c1")).thenReturn(Optional.of(CandidateProfile.builder().id("c1").userId("u1").build()));
        when(userRepository.findById("u1")).thenReturn(Optional.of(User.builder().id("u1").email("jean.dupont@test.tn").build()));

        VerificationResponse response = service.getVerificationById("v1");

        assertEquals("Jean Dupont", response.getCandidatName());
        assertEquals("CANDIDATE", response.getProfileType());
    }
}
