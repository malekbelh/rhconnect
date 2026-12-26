package com.rhconnect.security;

import com.rhconnect.model.User;
import com.rhconnect.model.enums.Role;
import com.rhconnect.repository.UserRepository;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

/** Filtre JWT : un compte désactivé, supprimé ou rétrogradé perd l'accès sans attendre la fin du jeton. */
@ExtendWith(MockitoExtension.class)
class JwtAuthFilterTest {

    @Mock private UserRepository userRepository;
    private JwtAuthFilter filter;
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final MockFilterChain chain = new MockFilterChain();

    /** Clé tirée au hasard : aucune clé, même de test, n'est écrite dans le dépôt. */
    @BeforeAll
    static void cleAleatoire() {
        byte[] key = new byte[48];
        new SecureRandom().nextBytes(key);
        JwtService jwt = new JwtService();
        jwt.setSecretKey(Base64.getEncoder().encodeToString(key));
        jwt.setAccessTtl(900);
        jwt.setRefreshTtl(3600);
    }

    @BeforeEach
    void setUp() {
        filter = new JwtAuthFilter(userRepository);
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static User user(String id, Role role, boolean enabled) {
        return User.builder().id(id).roles(role == null ? null : List.of(role)).enabled(enabled).build();
    }

    private Authentication filtrer(String path, String jeton) throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        if (jeton != null) request.addHeader("Authorization", jeton);
        filter.doFilter(request, response, chain);
        return SecurityContextHolder.getContext().getAuthentication();
    }

    private void assertRefuse(Authentication auth) {
        assertNull(auth);
        assertEquals(401, response.getStatus());
        assertNull(chain.getRequest(), "la requête ne doit pas atteindre l'application");
    }

    private static String acces(String id, String role) {
        return "Bearer " + JwtService.generateAccessToken(id, List.of(role), id + "@test.tn");
    }

    private static String impersonation() {
        return "Bearer " + JwtService.generateImpersonationToken("u1", List.of("CANDIDATE"), "u1@test.tn", "admin", "admin@test.tn");
    }

    @Test
    void un_jeton_valide_donne_les_roles_lus_en_base_et_non_ceux_du_jeton() throws ServletException, IOException {
        when(userRepository.findById("u1")).thenReturn(Optional.of(user("u1", Role.CANDIDATE, true)));

        Authentication auth = filtrer("/api/offers", acces("u1", "ADMIN"));

        assertEquals("u1", auth.getPrincipal());
        assertEquals("[ROLE_CANDIDATE]", auth.getAuthorities().toString());
        assertNotNull(chain.getRequest());
    }

    @ParameterizedTest
    @CsvSource(value = {"NULL", "Basic abc"}, nullValues = "NULL")
    void sans_jeton_la_requete_continue_en_anonyme(String entete) throws ServletException, IOException {
        assertNull(filtrer("/api/offers", entete));
        assertNotNull(chain.getRequest());
    }

    @Test
    void un_compte_desactive_est_refuse() throws ServletException, IOException {
        when(userRepository.findById("u1")).thenReturn(Optional.of(user("u1", Role.CANDIDATE, false)));

        assertRefuse(filtrer("/api/offers", acces("u1", "CANDIDATE")));
    }

    @Test
    void un_compte_supprime_est_refuse() throws ServletException, IOException {
        when(userRepository.findById("u1")).thenReturn(Optional.empty());

        assertRefuse(filtrer("/api/auth/me", acces("u1", "CANDIDATE")));
    }

    @Test
    void un_compte_sans_role_est_refuse() throws ServletException, IOException {
        when(userRepository.findById("u1")).thenReturn(Optional.of(user("u1", null, true)));

        assertRefuse(filtrer("/api/auth/admin/users", acces("u1", "CANDIDATE")));
    }

    @Test
    void un_jeton_illisible_ou_de_rafraichissement_est_refuse() throws ServletException, IOException {
        assertRefuse(filtrer("/api/offers", "Bearer n-importe-quoi"));
        assertRefuse(filtrer("/api/offers", "Bearer " + JwtService.generateRefreshToken("u1")));
    }

    @ParameterizedTest
    @CsvSource({"/api/auth/login", "/api/auth/refresh-token", "/api/public/health"})
    void la_connexion_reste_possible_avec_un_jeton_perime(String path) throws ServletException, IOException {
        assertNull(filtrer(path, "Bearer perime"));
        assertNotNull(chain.getRequest());
    }

    // ─── Impersonation ──────────────────────────────────────────────────────

    @Test
    void l_impersonation_fonctionne_tant_que_l_admin_reel_est_actif() throws ServletException, IOException {
        when(userRepository.findById("u1")).thenReturn(Optional.of(user("u1", Role.CANDIDATE, true)));
        when(userRepository.findById("admin")).thenReturn(Optional.of(user("admin", Role.ADMIN, true)));

        assertEquals("u1", filtrer("/api/offers", impersonation()).getPrincipal());
    }

    @ParameterizedTest
    @CsvSource(value = {"ADMIN,false", "RECRUITER,true", "NULL,true"}, nullValues = "NULL")
    void l_impersonation_s_arrete_si_l_admin_est_desactive_ou_n_est_plus_admin(Role role, boolean actif)
            throws ServletException, IOException {
        when(userRepository.findById("u1")).thenReturn(Optional.of(user("u1", Role.CANDIDATE, true)));
        when(userRepository.findById("admin")).thenReturn(Optional.of(user("admin", role, actif)));

        assertRefuse(filtrer("/api/offers", impersonation()));
    }
}
