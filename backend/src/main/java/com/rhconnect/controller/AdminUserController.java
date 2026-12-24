package com.rhconnect.controller;

import com.rhconnect.dto.response.ApiResponse;
import com.rhconnect.dto.response.UserResponse;
import com.rhconnect.service.AdminUserService;
import com.rhconnect.service.TokenCleanupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Administration des comptes : mêmes routes qu'avant (/api/auth/admin/...), sorties d'AuthController. */
@RestController
@RequestMapping("/api/auth/admin")
@RequiredArgsConstructor
@Tag(name = "Admin - Utilisateurs", description = "Administration des comptes (ADMIN uniquement)")
public class AdminUserController {

    private final AdminUserService adminUserService;
    private final TokenCleanupService tokenCleanupService;

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Liste tous les utilisateurs", description = "ADMIN uniquement - Retourne la liste paginée des utilisateurs.")
    public ResponseEntity<Page<UserResponse>> getAllUsers(@PageableDefault(size = 20) Pageable pageable) {
        Page<UserResponse> response = adminUserService.getAllUsers(pageable);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/users/{id}/toggle-status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Activer / Désactiver un utilisateur", description = "ADMIN uniquement - Inverse le statut actif d'un compte.")
    public ResponseEntity<UserResponse> toggleUserStatus(@PathVariable String id) {
        return ResponseEntity.ok(adminUserService.toggleUserStatus(id));
    }

    @PatchMapping("/users/{id}/toggle-verification")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Certifier / Révoquer certification utilisateur", description = "ADMIN uniquement - Inverse le statut vérifié/certifié d'un compte.")
    public ResponseEntity<UserResponse> toggleUserVerification(@PathVariable String id) {
        return ResponseEntity.ok(adminUserService.toggleUserVerification(id));
    }

    @PatchMapping("/users/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Modifier le rôle d'un utilisateur", description = "ADMIN uniquement - Change le rôle d'un utilisateur.")
    public ResponseEntity<UserResponse> updateUserRole(@PathVariable String id, @RequestBody java.util.Map<String, String> body) {
        String role = body.get("role");
        return ResponseEntity.ok(adminUserService.updateUserRole(id, role));
    }

    @GetMapping("/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Détail utilisateur enrichi", description = "ADMIN uniquement - Retourne un utilisateur avec son profil candidat/entreprise et ses informations détaillées.")
    public ResponseEntity<UserResponse> getUserDetail(@PathVariable String id) {
        return ResponseEntity.ok(adminUserService.getUserDetail(id));
    }

    @DeleteMapping("/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Supprimer un utilisateur", description = "ADMIN uniquement - Supprime un compte utilisateur et révoque tous ses tokens. Interdit sur son propre compte.")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable String id) {
        adminUserService.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.success("Utilisateur supprimé"));
    }

    @PatchMapping("/users/{id}/reset-password")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Réinitialiser le mot de passe", description = "ADMIN uniquement - Force un nouveau mot de passe sur le compte d'un utilisateur.")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @PathVariable String id,
            @RequestBody java.util.Map<String, String> body) {
        String newPassword = body.get("newPassword");
        if (newPassword == null || newPassword.isBlank()) {
            throw new com.rhconnect.exception.BusinessException("Le nouveau mot de passe est requis", "MISSING_PASSWORD", 400);
        }
        adminUserService.resetUserPassword(id, newPassword);
        return ResponseEntity.ok(ApiResponse.success("Mot de passe réinitialisé"));
    }

    @PostMapping("/users/{id}/impersonate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Se connecter en tant que (impersonation)", description = "ADMIN uniquement - Génère un access token valide pour le compte cible et retourne aussi les tokens originaux pour revenir en arrière.")
    public ResponseEntity<java.util.Map<String, Object>> impersonate(@PathVariable String id) {
        java.util.Map<String, Object> result = adminUserService.impersonateUser(id);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/users/{id}/sessions")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Sessions d'un utilisateur", description = "ADMIN uniquement - Liste les refresh tokens (sessions) actifs et révoqués d'un utilisateur.")
    public ResponseEntity<java.util.List<java.util.Map<String, Object>>> getUserSessions(@PathVariable String id) {
        return ResponseEntity.ok(adminUserService.getUserSessions(id));
    }

    @PostMapping("/maintenance/cleanup-tokens")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Nettoyer les tokens expirés", description = "ADMIN uniquement - Force le nettoyage des tokens expirés ou révoqués. À utiliser en maintenance.")
    public ResponseEntity<ApiResponse<String>> cleanupExpiredTokens() {
        long deletedCount = tokenCleanupService.manualCleanup();
        return ResponseEntity.ok(ApiResponse.success("Nettoyage terminé: " + deletedCount + " tokens supprimés"));
    }
}
