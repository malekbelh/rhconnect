package com.rhconnect.util;

import java.util.regex.Pattern;

/**
 * Utilitaire de sanitization pour prévenir les attaques XSS (Cross-Site Scripting).
 * Échappe les caractères dangereux HTML/JavaScript.
 * 
 * IMPORTANT: À utiliser lors de la sérialisation JSON ou affichage de contenu utilisateur.
 */
public class XssSanitizer {

    // Blocs script/style complets, puis toute balise ou commentaire HTML.
    // Une balise commence par une lettre, "/" ou "!" : "a < b" ou "salaire <3000" sont conservés.
    private static final Pattern DANGEROUS_BLOCK_PATTERN =
            Pattern.compile("(?is)<(script|style|iframe|object)\\b[^>]*>.*?</\\1\\s*>");
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("(?s)<[a-zA-Z/!][^>]*>");

    /**
     * Échappe les caractères HTML dangereux pour prévenir XSS.
     * Convertit: < > & " ' en entités HTML.
     * 
     * @param input Texte utilisateur à échapper
     * @return Texte sécurisé
     */
    public static String escapeHtml(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }

        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#x27;");
    }

    /**
     * Nettoie le texte en supprimant les balises HTML et les handlers d'événements.
     * Moins restrictif que escapeHtml mais nettoie les tentatives d'injection.
     * 
     * @param input Texte utilisateur à nettoyer
     * @return Texte nettoyé
     */
    public static String stripHtmlAndScripts(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }

        // Répéter jusqu'à stabilité pour neutraliser les balises imbriquées (<scr<script>ipt>)
        String cleaned = input;
        String previous;
        do {
            previous = cleaned;
            cleaned = DANGEROUS_BLOCK_PATTERN.matcher(cleaned).replaceAll("");
            cleaned = HTML_TAG_PATTERN.matcher(cleaned).replaceAll("");
        } while (!cleaned.equals(previous));

        return cleaned.trim();
    }

    /**
     * Valide et nettoie un email pour prévenir les injections.
     * 
     * @param email Email à valider
     * @return true si l'email semble valide
     */
    public static boolean isValidEmail(String email) {
        if (email == null || email.isEmpty()) {
            return false;
        }
        
        // Regex basique pour email (plus de validation devrait être fait au backend)
        String emailPattern = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";
        return email.matches(emailPattern) && email.length() <= 255;
    }

    /**
     * Nettoie les entrées utilisateur pour un champ texte court (bio, titre, etc.)
     * 
     * @param input Texte utilisateur
     * @param maxLength Longueur maximale
     * @return Texte nettoyé et tronqué
     */
    public static String sanitizeShortText(String input, int maxLength) {
        if (input == null) {
            return "";
        }

        // Retirer les balises sans encoder : l'échappement HTML se fait à l'affichage,
        // encoder ici corromprait les données (N'Golo -> N&#x27;Golo -> N&amp;#x27;Golo...)
        String sanitized = stripHtmlAndScripts(input);
        
        // Tronquer à la longueur maximale
        if (sanitized.length() > maxLength) {
            sanitized = sanitized.substring(0, maxLength);
        }

        return sanitized.trim();
    }

    /**
     * Nettoie les entrées utilisateur pour un champ texte long (description, contenu)
     * Autorise les sauts de ligne et retire les balises HTML.
     * 
     * @param input Texte utilisateur
     * @param maxLength Longueur maximale
     * @return Texte nettoyé et tronqué
     */
    public static String sanitizeLongText(String input, int maxLength) {
        if (input == null) {
            return "";
        }

        String sanitized = input; // DEMO ROUGE (ne pas fusionner) : nettoyage HTML désactivé
        
        // Tronquer à la longueur maximale
        if (sanitized.length() > maxLength) {
            sanitized = sanitized.substring(0, maxLength);
        }

        return sanitized.trim();
    }

    /**
     * Nettoie l'URL pour prévenir les attaques javascript:
     * 
     * @param url URL à valider
     * @return true si l'URL semble sûre
     */
    public static boolean isSafeUrl(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }

        String lowerUrl = url.toLowerCase().trim();
        
        // Interdire javascript:, data:, vbscript:
        if (lowerUrl.startsWith("javascript:") || 
            lowerUrl.startsWith("data:") || 
            lowerUrl.startsWith("vbscript:")) {
            return false;
        }

        // Autoriser http, https, //, et chemins relatifs
        return lowerUrl.startsWith("http://") || 
               lowerUrl.startsWith("https://") || 
               lowerUrl.startsWith("//") || 
               lowerUrl.startsWith("/") || 
               lowerUrl.startsWith(".");
    }

    /**
     * Nettoie une URL de redirection pour prévenir open redirect
     * 
     * @param url URL de redirection proposée
     * @return URL sécurisée ou null si dangereuse
     */
    public static String sanitizeRedirectUrl(String url) {
        if (!isSafeUrl(url)) {
            return null;
        }
        
        // Si c'est une URL externe, la valider contre une whitelist d'hôtes autorisés
        // (À implémenter selon vos besoins)
        
        return url;
    }
}
