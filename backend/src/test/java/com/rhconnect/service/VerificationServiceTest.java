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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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

/** Y2 : tests unitaires de VerificationService (accès aux pièces, dépôt) ; la modération est dans AdminVerificationServiceTest. */
@ExtendWith(MockitoExtension.class)
class VerificationServiceTest {

    @Mock private VerificationRepository verificationRepository;
    @Mock private CandidateProfileRepository candidateProfileRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private FileStorageService fileStorageService;
    @Mock private UserNotificationService userNotificationService;
    private VerificationService service;

    /** Le vrai mapper, sur les mêmes mocks : les réponses sont construites comme en production. */
    @BeforeEach
    void setUp() {
        VerificationResponseMapper mapper = new VerificationResponseMapper(candidateProfileRepository, companyProfileRepository, userRepository);
        service = new VerificationService(verificationRepository, candidateProfileRepository, companyProfileRepository,
                fileStorageService, userNotificationService, mapper);
    }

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
}
