package com.rhconnect.controller;

import com.rhconnect.audit.Audit;
import com.rhconnect.dto.request.ValidateVerificationRequest;
import com.rhconnect.dto.response.VerificationResponse;
import com.rhconnect.service.AdminVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Modération des dossiers de vérification : mêmes routes qu'avant (/api/verifications/...), sorties de VerificationController. */
@RestController
@RequestMapping("/api/verifications")
@RequiredArgsConstructor
@Tag(name = "Admin - Vérifications", description = "Modération des dossiers de vérification (ADMIN, RECRUITER)")
public class AdminVerificationController {

    private final AdminVerificationService adminVerificationService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Operation(summary = "Toutes les vérifications", description = "ADMIN/RECRUITER: liste de toutes les vérifications (avec filtre optionnel de statut).")
    public ResponseEntity<List<VerificationResponse>> getAll(@RequestParam(required = false) String status) {
        return ResponseEntity.ok(adminVerificationService.getAllVerifications(status));
    }

    @GetMapping("/pending")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Operation(summary = "Vérifications en attente", description = "ADMIN/RECRUITER: liste des vérifications EN_ATTENTE triées par date.")
    public ResponseEntity<List<VerificationResponse>> getPending() {
        return ResponseEntity.ok(adminVerificationService.getPendingVerifications());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Operation(summary = "Détail vérification", description = "ADMIN/RECRUITER: consultation d'une vérification par ID.")
    public ResponseEntity<VerificationResponse> getById(@PathVariable String id) {
        return ResponseEntity.ok(adminVerificationService.getVerificationById(id));
    }

    @PatchMapping("/{id}/validate")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "VERIFICATION_VALIDATED", entityType = "Verification", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Valider / Rejeter vérification", description = "ADMIN/RECRUITER: statut VALIDE ou REJETE. Si VALIDE, propage VERIFIE→TRANSMIS sur candidatures EN_VERIFICATION du candidat.")
    public ResponseEntity<VerificationResponse> validate(
            @PathVariable String id,
            @Valid @RequestBody ValidateVerificationRequest request
    ) {
        return ResponseEntity.ok(adminVerificationService.validateVerification(id, request));
    }

    @PostMapping("/{id}/lock")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "VERIFICATION_LOCKED", entityType = "Verification", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Verrouiller une vérification (TTL 15 min)", description = "ADMIN/RECRUITER: prend possession du dossier pour éviter les conflits d'édition.")
    public ResponseEntity<VerificationResponse> lock(@PathVariable String id) {
        return ResponseEntity.ok(adminVerificationService.lockVerification(id));
    }

    @PostMapping("/{id}/unlock")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "VERIFICATION_UNLOCKED", entityType = "Verification", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Libérer le verrou d'une vérification", description = "ADMIN/RECRUITER: libère le dossier pour les autres modérateurs.")
    public ResponseEntity<VerificationResponse> unlock(@PathVariable String id) {
        return ResponseEntity.ok(adminVerificationService.unlockVerification(id));
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "VERIFICATION_ASSIGNED", entityType = "Verification", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Attribuer une vérification", description = "ADMIN/RECRUITER: assigner le dossier à un modérateur précis.")
    public ResponseEntity<VerificationResponse> assign(
            @PathVariable String id,
            @RequestBody Map<String, String> body
    ) {
        String email = body.get("assignedToEmail");
        return ResponseEntity.ok(adminVerificationService.assignVerification(id, email));
    }

    @PatchMapping("/{id}/checklist")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "VERIFICATION_CHECKLIST_UPDATED", entityType = "Verification", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Mettre à jour la checklist", description = "ADMIN/RECRUITER: enregistre l'état des points de conformité de la checklist.")
    public ResponseEntity<VerificationResponse> updateChecklist(
            @PathVariable String id,
            @RequestBody Map<String, Boolean> checklist
    ) {
        return ResponseEntity.ok(adminVerificationService.updateChecklist(id, checklist));
    }
}
