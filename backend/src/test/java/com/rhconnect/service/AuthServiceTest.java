package com.rhconnect.service;

import com.rhconnect.audit.AuditService;
import com.rhconnect.dto.request.LoginRequest;
import com.rhconnect.dto.request.RegisterRequest;
import com.rhconnect.dto.response.AuthResponse;
import com.rhconnect.dto.response.UserResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.PasswordResetToken;
import com.rhconnect.model.RefreshToken;
import com.rhconnect.model.User;
import com.rhconnect.model.Verification;
import com.rhconnect.model.enums.Role;
import com.rhconnect.model.enums.VerificationStatus;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.PasswordResetTokenRepository;
import com.rhconnect.repository.RefreshTokenRepository;
import com.rhconnect.repository.UserRepository;
import com.rhconnect.repository.VerificationRepository;
import com.rhconnect.security.JwtService;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Y2 : tests unitaires d'AuthService (inscription, connexion, compte, actions d'administration, mot de passe oublié). */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String BON_MOT_DE_PASSE = "Rhc0nnect!Test";

    @Mock private UserRepository userRepository;
    @Mock private CandidateProfileRepository candidateProfileRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuditService auditService;
    @Mock private EmailNotificationService emailNotificationService;
    @Mock private UserNotificationService userNotificationService;
    @Mock private AccountDataService accountDataService;
    @Mock private VerificationRepository verificationRepository;
    @InjectMocks private AuthService service;

    /** JwtService garde sa clé en statique : on lui donne une clé aléatoire, jamais une clé écrite dans le dépôt. */
    @BeforeAll
    static void cleJwtAleatoire() {
        byte[] cle = new byte[48];
        new SecureRandom().nextBytes(cle);
        JwtService jwt = new JwtService();
        jwt.setSecretKey(Base64.getEncoder().encodeToString(cle));
        jwt.setAccessTtl(3600);
        jwt.setRefreshTtl(86400);
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    /** Connecte un utilisateur, avec les rôles aussi dans les claims du jeton, comme le fait JwtAuthFilter. */
    private void loginAs(String userId, String role) {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        auth.setDetails(Jwts.claims().add("roles", List.of(role)).build());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private User givenUser(String id, String email, Role role, boolean enabled) {
        User user = User.builder().id(id).email(email).password("hash").roles(List.of(role)).enabled(enabled).build();
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        return user;
    }

    private void refreshTokenCree() {
        when(refreshTokenService.createRefreshToken(anyString())).thenReturn(RefreshToken.builder().token("rt").build());
    }

    private static RegisterRequest inscription(Role role, String email, String password) {
        return RegisterRequest.builder().email(email).password(password).role(role)
                .companyName("Acme").siret("123").build();
    }

    // ─── Inscription ────────────────────────────────────────────────────────

    @Test
    void on_ne_peut_pas_s_inscrire_comme_recruteur() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.register(inscription(Role.RECRUITER, "r@test.tn", BON_MOT_DE_PASSE)));

        assertEquals("ROLE_NOT_ALLOWED", ex.getCode());
        verify(userRepository, never()).save(any());
    }

    @Test
    void l_email_est_normalise_avant_de_verifier_s_il_est_deja_pris() {
        when(userRepository.existsByEmail("ali@test.tn")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.register(inscription(Role.CANDIDATE, "  Ali@Test.TN ", BON_MOT_DE_PASSE)));

        assertEquals(409, ex.getHttpStatus());
        verify(userRepository, never()).save(any());
    }

    @Test
    void un_mot_de_passe_trop_faible_est_refuse_a_l_inscription() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.register(inscription(Role.CANDIDATE, "ali@test.tn", "court")));

        assertEquals("PASSWORD_POLICY_VIOLATION", ex.getCode());
        verify(userRepository, never()).save(any());
    }

    @Test
    void une_entreprise_inscrite_attend_la_verification_avec_un_dossier_ouvert() {
        when(passwordEncoder.encode(BON_MOT_DE_PASSE)).thenReturn("hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId("u1");
            return u;
        });
        when(companyProfileRepository.save(any(CompanyProfile.class))).thenAnswer(inv -> {
            CompanyProfile cp = inv.getArgument(0);
            cp.setId("k1");
            return cp;
        });
        refreshTokenCree();

        AuthResponse response = service.register(inscription(Role.COMPANY, "RH@Acme.tn", BON_MOT_DE_PASSE));

        ArgumentCaptor<User> user = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(user.capture());
        assertEquals("rh@acme.tn", user.getValue().getEmail());
        assertEquals("hash", user.getValue().getPassword());
        assertFalse(user.getValue().isVerified());

        ArgumentCaptor<CompanyProfile> profil = ArgumentCaptor.forClass(CompanyProfile.class);
        verify(companyProfileRepository).save(profil.capture());
        assertEquals(VerificationStatus.EN_ATTENTE, profil.getValue().getVerifiedStatus());

        ArgumentCaptor<Verification> dossier = ArgumentCaptor.forClass(Verification.class);
        verify(verificationRepository).save(dossier.capture());
        assertEquals("k1", dossier.getValue().getCandidateId());

        verify(userNotificationService).createAdminNotification(eq("NEW_COMPANY"), anyString(), anyString(), anyString());
        assertEquals("u1", JwtService.extractUserId(response.getAccessToken()));
        assertEquals("rt", response.getRefreshToken());
    }

    // ─── Connexion ──────────────────────────────────────────────────────────

    @Test
    void un_email_inconnu_donne_401_et_un_echec_est_journalise() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.login(new LoginRequest("inconnu@test.tn", BON_MOT_DE_PASSE)));

        assertEquals(401, ex.getHttpStatus());
        verify(auditService).logAsUser(isNull(), eq("inconnu@test.tn"), isNull(), eq("LOGIN_FAILURE"),
                eq("Auth"), isNull(), any(), any());
    }

    @Test
    void un_compte_desactive_n_est_revele_qu_avec_le_bon_mot_de_passe() {
        User user = User.builder().id("u1").email("ali@test.tn").password("hash")
                .roles(List.of(Role.CANDIDATE)).enabled(false).build();
        when(userRepository.findByEmail("ali@test.tn")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("mauvais", "hash")).thenReturn(false);
        when(passwordEncoder.matches(BON_MOT_DE_PASSE, "hash")).thenReturn(true);

        BusinessException mauvais = assertThrows(BusinessException.class,
                () -> service.login(new LoginRequest("ali@test.tn", "mauvais")));
        BusinessException bon = assertThrows(BusinessException.class,
                () -> service.login(new LoginRequest("ali@test.tn", BON_MOT_DE_PASSE)));

        assertEquals("INVALID_CREDENTIALS", mauvais.getCode());
        assertEquals("ACCOUNT_DISABLED", bon.getCode());
        verify(refreshTokenService, never()).createRefreshToken(anyString());
    }

    @Test
    void une_connexion_reussie_met_a_jour_la_derniere_connexion() {
        User user = User.builder().id("u1").email("ali@test.tn").password("hash")
                .roles(List.of(Role.CANDIDATE)).enabled(true).build();
        when(userRepository.findByEmail("ali@test.tn")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(BON_MOT_DE_PASSE, "hash")).thenReturn(true);
        refreshTokenCree();

        AuthResponse response = service.login(new LoginRequest(" ALI@test.tn", BON_MOT_DE_PASSE));

        assertNotNull(user.getLastLogin());
        assertEquals("ali@test.tn", response.getUser().getEmail());
        verify(auditService).logAsUser(eq("u1"), eq("ali@test.tn"), any(), eq("LOGIN_SUCCESS"),
                eq("Auth"), eq("u1"), any(), any());
    }

    // ─── Mon compte ─────────────────────────────────────────────────────────

    @Test
    void changer_d_email_exige_le_mot_de_passe_actuel() {
        loginAs("u1", "CANDIDATE");
        givenUser("u1", "ali@test.tn", Role.CANDIDATE, true);
        when(passwordEncoder.matches("faux", "hash")).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.changeMyEmail("new@test.tn", "faux"));

        assertEquals("INVALID_CURRENT_PASSWORD", ex.getCode());
        verify(userRepository, never()).save(any());
    }

    @Test
    void on_ne_prend_pas_l_email_d_un_autre_compte() {
        loginAs("u1", "CANDIDATE");
        givenUser("u1", "ali@test.tn", Role.CANDIDATE, true);
        when(passwordEncoder.matches(BON_MOT_DE_PASSE, "hash")).thenReturn(true);
        when(userRepository.findByEmail("pris@test.tn")).thenReturn(Optional.of(User.builder().id("u2").build()));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.changeMyEmail("Pris@Test.tn", BON_MOT_DE_PASSE));

        assertEquals(409, ex.getHttpStatus());
        verify(userRepository, never()).save(any());
    }

    @Test
    void changer_son_mot_de_passe_enregistre_le_nouveau_hash() {
        loginAs("u1", "CANDIDATE");
        User user = givenUser("u1", "ali@test.tn", Role.CANDIDATE, true);
        when(passwordEncoder.matches(BON_MOT_DE_PASSE, "hash")).thenReturn(true);
        when(passwordEncoder.encode("N0uveau!Secret")).thenReturn("nouveau-hash");

        service.changeMyPassword(BON_MOT_DE_PASSE, "N0uveau!Secret");

        assertEquals("nouveau-hash", user.getPassword());
        verify(userRepository).save(user);
    }

    @Test
    void supprimer_son_compte_efface_aussi_ses_donnees() {
        loginAs("u1", "CANDIDATE");
        User user = givenUser("u1", "ali@test.tn", Role.CANDIDATE, true);
        when(passwordEncoder.matches(BON_MOT_DE_PASSE, "hash")).thenReturn(true);

        service.deleteMyAccount(BON_MOT_DE_PASSE);

        verify(accountDataService).deleteAllDataOf("u1");
        verify(userRepository).delete(user);
    }

    // ─── Administration des comptes ─────────────────────────────────────────

    @Test
    void seul_un_admin_peut_donner_le_role_admin() {
        loginAs("rec1", "RECRUITER");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.updateUserRole("u1", "admin"));

        assertEquals("INSUFFICIENT_PRIVILEGE", ex.getCode());
        verify(userRepository, never()).save(any());
    }

    @Test
    void un_admin_ne_peut_pas_se_desactiver_lui_meme() {
        loginAs("admin1", "ADMIN");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.toggleUserStatus("admin1"));

        assertEquals("SELF_ACTION_FORBIDDEN", ex.getCode());
    }

    @Test
    void desactiver_un_compte_ferme_toutes_ses_sessions() {
        loginAs("admin1", "ADMIN");
        User user = givenUser("u1", "ali@test.tn", Role.CANDIDATE, true);
        when(userRepository.save(user)).thenReturn(user);

        UserResponse response = service.toggleUserStatus("u1");

        assertFalse(response.isEnabled());
        verify(refreshTokenService).revokeAllUserRefreshTokens("u1");
    }

    @Test
    void seul_un_admin_supprime_un_utilisateur() {
        loginAs("rec1", "RECRUITER");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.deleteUser("u1"));

        assertEquals(403, ex.getHttpStatus());
        verify(accountDataService, never()).deleteAllDataOf(anyString());
    }

    @Test
    void retirer_la_verification_d_une_entreprise_validee_la_remet_en_attente() {
        User user = givenUser("u1", "rh@acme.tn", Role.COMPANY, true);
        CompanyProfile profil = CompanyProfile.builder().id("k1").userId("u1").verifiedStatus(VerificationStatus.VALIDE).build();
        when(companyProfileRepository.findByUserId("u1")).thenReturn(Optional.of(profil));
        when(userRepository.save(user)).thenReturn(user);

        service.toggleUserVerification("u1");

        assertFalse(user.isVerified());
        assertEquals(VerificationStatus.EN_ATTENTE, profil.getVerifiedStatus());
        verify(companyProfileRepository).save(profil);
    }

    // ─── Mot de passe oublié ────────────────────────────────────────────────

    @Test
    void un_email_inconnu_ne_revele_rien_et_n_envoie_rien() {
        service.requestPasswordReset("inconnu@test.tn");

        verify(passwordResetTokenRepository, never()).save(any());
        verify(emailNotificationService, never()).sendPasswordResetEmailAsync(anyString(), anyString());
    }

    @Test
    void une_demande_de_reinitialisation_envoie_un_lien_avec_le_jeton() {
        ReflectionTestUtils.setField(service, "appBaseUrl", "http://localhost:5173");
        ReflectionTestUtils.setField(service, "passwordResetTokenTtlMinutes", 30L);
        User user = User.builder().id("u1").email("ali@test.tn").roles(List.of(Role.CANDIDATE)).build();
        when(userRepository.findByEmail("ali@test.tn")).thenReturn(Optional.of(user));

        service.requestPasswordReset(" Ali@Test.tn ");

        ArgumentCaptor<PasswordResetToken> jeton = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(passwordResetTokenRepository).save(jeton.capture());
        assertEquals("u1", jeton.getValue().getUserId());
        assertFalse(jeton.getValue().isUsed());
        verify(emailNotificationService).sendPasswordResetEmailAsync(eq("ali@test.tn"),
                eq("http://localhost:5173/auth/reset-password?token=" + jeton.getValue().getToken()));
    }

    @Test
    void un_jeton_de_reinitialisation_invalide_est_refuse() {
        when(passwordResetTokenRepository.findValidToken(eq("expire"), any())).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.confirmPasswordReset("expire", "N0uveau!Secret"));

        assertEquals("INVALID_RESET_TOKEN", ex.getCode());
        verify(userRepository, never()).save(any());
    }

    @Test
    void une_reinitialisation_valide_change_le_mot_de_passe_et_ferme_les_sessions() {
        PasswordResetToken jeton = PasswordResetToken.builder().token("ok").userId("u1").used(false).build();
        when(passwordResetTokenRepository.findValidToken(eq("ok"), any())).thenReturn(Optional.of(jeton));
        User user = givenUser("u1", "ali@test.tn", Role.CANDIDATE, true);
        when(passwordEncoder.encode("N0uveau!Secret")).thenReturn("nouveau-hash");

        service.confirmPasswordReset("ok", "N0uveau!Secret");

        assertEquals("nouveau-hash", user.getPassword());
        assertTrue(jeton.isUsed());
        verify(refreshTokenService).revokeAllUserRefreshTokens("u1");
        verify(auditService).logAsUser(eq("u1"), eq("ali@test.tn"), any(), startsWith("PASSWORD_RESET"),
                anyString(), any(), any(), any());
    }
}
