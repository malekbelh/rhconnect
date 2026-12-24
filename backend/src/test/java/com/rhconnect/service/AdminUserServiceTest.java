package com.rhconnect.service;

import com.rhconnect.dto.response.UserResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.Role;
import com.rhconnect.model.enums.VerificationStatus;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.RefreshTokenRepository;
import com.rhconnect.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Y2 : tests unitaires d'AdminUserService (actions d'administration des comptes, sorties d'AuthService). */
@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private AccountDataService accountDataService;
    @Mock private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    @Mock private UserResponseMapper userResponseMapper;
    @InjectMocks private AdminUserService service;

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
}
