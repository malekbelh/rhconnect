package com.rhconnect.controller;

import com.rhconnect.dto.request.LoginRequest;
import com.rhconnect.dto.request.RefreshTokenRequest;
import com.rhconnect.dto.request.RegisterRequest;
import com.rhconnect.dto.response.ApiResponse;
import com.rhconnect.dto.response.AuthResponse;
import com.rhconnect.dto.response.UserResponse;
import com.rhconnect.service.AuthService;
import com.rhconnect.security.CurrentUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Endpoints d'authentification (inscription, connexion, refresh, logout, profil)")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @Operation(summary = "Inscription d'un nouvel utilisateur", description = "Crée un compte CANDIDATE ou COMPANY avec son profil associé vide.")
    public ResponseEntity<AuthResponse> register(@RequestBody @Valid RegisterRequest request) {
        AuthResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    @Operation(summary = "Connexion utilisateur", description = "Vérifie les identifiants et retourne les tokens JWT (access + refresh).")
    public ResponseEntity<AuthResponse> login(@RequestBody @Valid LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh-token")
    @Operation(summary = "Rafraîchir l'access token", description = "Utilise le refresh token pour obtenir une nouvelle paire access+refresh (rotation).")
    public ResponseEntity<AuthResponse> refreshToken(@RequestBody @Valid RefreshTokenRequest request) {
        AuthResponse response = authService.refreshToken(request.getRefreshToken());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    @Operation(summary = "Déconnexion", description = "Révoque le refresh token fourni.")
    public ResponseEntity<ApiResponse<Void>> logout(@RequestBody @Valid RefreshTokenRequest request) {
        authService.logout(request.getRefreshToken());
        return ResponseEntity.ok(ApiResponse.success("Logged out"));
    }

    @GetMapping("/password-policy")
    @Operation(summary = "Politique de mot de passe", description = "Retourne les exigences pour les mots de passe.")
    public ResponseEntity<java.util.Map<String, Object>> getPasswordPolicy() {
        java.util.Map<String, Object> policy = new java.util.HashMap<>();
        policy.put("description", com.rhconnect.util.PasswordPolicyValidator.getPolicyDescription());
        policy.put("minLength", com.rhconnect.util.PasswordPolicyValidator.MIN_LENGTH);
        policy.put("maxLength", com.rhconnect.util.PasswordPolicyValidator.MAX_LENGTH);
        policy.put("requirements", new String[]{
            "Au moins 1 majuscule (A-Z)",
            "Au moins 1 minuscule (a-z)",
            "Au moins 1 chiffre (0-9)",
            "Au moins 1 caractère spécial (!@#$%^&*()_+-=[]{};\\'\"<>?,./\\\\|`~)",
            "Pas d'espaces",
            "Pas de mots courants"
        });
        return ResponseEntity.ok(policy);
    }

    @PostMapping("/validate-password")
    @Operation(summary = "Valider un mot de passe", description = "Vérifie si un mot de passe respecte la politique et retourne sa force.")
    public ResponseEntity<java.util.Map<String, Object>> validatePassword(@RequestBody java.util.Map<String, String> body) {
        String password = body.get("password");
        java.util.List<String> violations = com.rhconnect.util.PasswordPolicyValidator.getViolations(password);
        int strength = com.rhconnect.util.PasswordPolicyValidator.calculatePasswordStrength(password);
        String strengthLabel = com.rhconnect.util.PasswordPolicyValidator.getStrengthLabel(strength);
        
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        result.put("valid", violations.isEmpty());
        result.put("violations", violations);
        result.put("strength", strength);
        result.put("strengthLabel", strengthLabel);
        
        return ResponseEntity.ok(result);
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Profil utilisateur courant", description = "Retourne l'utilisateur connecté avec son profil détaillé (candidate ou company).")
    public ResponseEntity<UserResponse> me() {
        String userId = CurrentUserService.getCurrentUserId();
        UserResponse response = authService.me(userId);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/me/email")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Modifier mon email", description = "Met à jour l'email du compte courant après vérification du mot de passe.")
    public ResponseEntity<ApiResponse<Void>> changeMyEmail(@RequestBody java.util.Map<String, String> body) {
        String newEmail = body.get("newEmail");
        String password = body.get("password");
        authService.changeMyEmail(newEmail, password);
        return ResponseEntity.ok(ApiResponse.success("Email mis à jour"));
    }

    @PutMapping("/me/password")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Modifier mon mot de passe", description = "Met à jour le mot de passe du compte courant après vérification du mot de passe actuel.")
    public ResponseEntity<ApiResponse<Void>> changeMyPassword(@RequestBody java.util.Map<String, String> body) {
        String currentPassword = body.get("currentPassword");
        String newPassword = body.get("newPassword");
        authService.changeMyPassword(currentPassword, newPassword);
        return ResponseEntity.ok(ApiResponse.success("Mot de passe mis à jour"));
    }

    @DeleteMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Supprimer mon compte", description = "Supprime le compte courant après vérification du mot de passe.")
    public ResponseEntity<ApiResponse<Void>> deleteMyAccount(@RequestBody java.util.Map<String, String> body) {
        String password = body.get("password");
        authService.deleteMyAccount(password);
        return ResponseEntity.ok(ApiResponse.success("Compte supprimé"));
    }


    // ========== PASSWORD RESET (Mot de passe oublié) ==========

    @PostMapping("/forgot-password")
    @Operation(summary = "Demande de réinitialisation de mot de passe", description = "Étape 1: Envoie un email avec un lien de réinitialisation. Ne révèle pas si l'email existe.")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@RequestBody java.util.Map<String, String> body) {
        String email = body.get("email");
        authService.requestPasswordReset(email);
        return ResponseEntity.ok(ApiResponse.success(
                "Si un compte correspond à cet email, un lien de réinitialisation a été envoyé. Validez pendant 30 min."
        ));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Confirmer la réinitialisation de mot de passe", description = "Étape 2: Valide le token et remplace le mot de passe. Tous les tokens de connexion actifs sont révoqués.")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@RequestBody java.util.Map<String, String> body) {
        String token = body.get("token");
        String newPassword = body.get("newPassword");
        authService.confirmPasswordReset(token, newPassword);
        return ResponseEntity.ok(ApiResponse.success("Mot de passe réinitialisé avec succès. Vous pouvez vous reconnecter."));
    }

}
