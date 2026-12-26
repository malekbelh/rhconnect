package com.rhconnect.security;

import com.rhconnect.dto.request.UpdateCandidateRequest;
import lombok.AllArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Nettoyage des formulaires : chaque champ est traité selon son nom. */
class XssSanitizationAspectTest {

    private final XssSanitizationAspect aspect = new XssSanitizationAspect();

    @AllArgsConstructor
    static class Formulaire {
        String website;
        String email;
        String newPassword;
    }

    private Formulaire nettoyer(String website, String email, String motDePasse) {
        Formulaire f = new Formulaire(website, email, motDePasse);
        aspect.sanitizeControllerInput(null, f);
        return f;
    }

    @ParameterizedTest
    @CsvSource({
            "www.acme.tn,https://www.acme.tn",
            "acme.tn/contact,https://acme.tn/contact",
            "https://acme.tn,https://acme.tn",
            "javascript:alert(1),''"})
    void une_adresse_de_site_est_completee_ou_videe_si_elle_est_dangereuse(String saisie, String attendu) {
        assertEquals(attendu, nettoyer(saisie, "a@test.tn", "x").website);
    }

    @Test
    void un_email_est_normalise_ou_vide_s_il_est_invalide() {
        assertEquals("ali@test.tn", nettoyer("", " Ali@Test.TN ", "x").email);
        assertEquals("", nettoyer("", "pas-un-email", "x").email);
    }

    @Test
    void un_mot_de_passe_n_est_jamais_modifie() {
        assertEquals("<b>Mdp!1</b> ", nettoyer("", "a@test.tn", "<b>Mdp!1</b> ").newPassword);
    }

    @Test
    void un_script_dans_un_champ_de_texte_est_neutralise() {
        UpdateCandidateRequest request = UpdateCandidateRequest.builder()
                .firstName("Amel<script>alert(1)</script>").bio("<script>alert(2)</script>Bonjour").build();

        aspect.sanitizeControllerInput(null, request);

        assertFalse(request.getFirstName().contains("<script"));
        assertFalse(request.getBio().contains("<script"));
    }

    @Test
    void un_argument_absent_ne_bloque_pas_la_requete() {
        assertDoesNotThrow(() -> aspect.sanitizeControllerInput(null, null));
    }
}
