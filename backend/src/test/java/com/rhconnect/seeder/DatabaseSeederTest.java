package com.rhconnect.seeder;

import com.rhconnect.model.User;
import com.rhconnect.model.enums.Role;
import com.rhconnect.repository.*;
import com.rhconnect.service.MatchingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DatabaseSeederTest {

    @Mock private UserRepository userRepository;
    @Mock private CandidateProfileRepository candidateProfileRepository;
    @Mock private CompanyProfileRepository companyProfileRepository;
    @Mock private OfferRepository offerRepository;
    @Mock private ApplicationRepository applicationRepository;
    @Mock private VerificationRepository verificationRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private UserNotificationRepository userNotificationRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private MatchingService matchingService;
    @InjectMocks private DatabaseSeeder seeder;

    /** Sans SEED_PASSWORD : aucun compte créé, et aucune donnée effacée même si SEED_FORCE=true. */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void nothing_is_created_or_deleted_without_a_seed_password(String password) {
        ReflectionTestUtils.setField(seeder, "seedPassword", password);
        ReflectionTestUtils.setField(seeder, "forceSeed", true);

        seeder.run();

        verifyNoInteractions(userRepository, offerRepository, applicationRepository, passwordEncoder);
    }

    @Test
    void missing_admin_is_created_with_the_configured_password() {
        ReflectionTestUtils.setField(seeder, "seedPassword", "valeur-de-test");
        when(userRepository.count()).thenReturn(3L);
        when(userRepository.findByRolesContaining(Role.ADMIN)).thenReturn(List.of());
        when(passwordEncoder.encode("valeur-de-test")).thenReturn("hash");

        seeder.run();

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("hash", saved.getValue().getPassword());
        assertEquals(List.of(Role.ADMIN), saved.getValue().getRoles());
    }
}
