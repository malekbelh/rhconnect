package com.rhconnect.controller;

import com.rhconnect.audit.Audit;
import com.rhconnect.dto.response.ApplicationResponse;
import com.rhconnect.model.AdminNote;
import com.rhconnect.model.enums.ApplicationStatus;
import com.rhconnect.service.AdminApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Administration des candidatures : mêmes routes qu'avant (/api/applications/admin/...), sorties d'ApplicationController. */
@RestController
@RequestMapping("/api/applications/admin")
@RequiredArgsConstructor
@Tag(name = "Admin - Candidatures", description = "Administration des candidatures (ADMIN, RECRUITER)")
public class AdminApplicationController {

    private final AdminApplicationService adminApplicationService;

    @GetMapping("/all")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Operation(summary = "Toutes les candidatures pour admin", description = "ADMIN/RECRUITER: liste globale de toutes les candidatures.")
    public ResponseEntity<List<ApplicationResponse>> getAllApplicationsForAdmin() {
        return ResponseEntity.ok(adminApplicationService.getAllApplicationsForAdmin());
    }

    @PatchMapping("/{id}/force-status")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "APPLICATION_FORCE_STATUS", entityType = "Application", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Forcer statut candidature", description = "ADMIN/RECRUITER: forcer un statut arbitraire avec motif obligatoire.")
    public ResponseEntity<ApplicationResponse> forceStatus(
            @PathVariable String id,
            @RequestBody Map<String, String> body
    ) {
        String statutStr = body.get("statut");
        String motif = body.getOrDefault("motif", "");
        ApplicationStatus newStatut = ApplicationStatus.valueOf(String.valueOf(statutStr));
        return ResponseEntity.ok(adminApplicationService.forceStatus(id, newStatut, motif));
    }

    @PostMapping("/{id}/notes")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "APPLICATION_NOTE_ADDED", entityType = "Application", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Ajouter note admin", description = "ADMIN/RECRUITER: ajouter une note interne d'audit ou de suivi sur la candidature.")
    public ResponseEntity<AdminNote> addAdminNote(
            @PathVariable String id,
            @RequestBody Map<String, String> body
    ) {
        String content = body.get("content");
        return ResponseEntity.status(HttpStatus.CREATED).body(adminApplicationService.addAdminNote(id, content));
    }

    @PostMapping("/{id}/dispute")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "APPLICATION_DISPUTE_OPENED", entityType = "Application", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Ouvrir un litige", description = "ADMIN/RECRUITER: déclarer un litige / incident administratif sur la candidature.")
    public ResponseEntity<ApplicationResponse> openDispute(
            @PathVariable String id,
            @RequestBody Map<String, String> body
    ) {
        String motif = body.get("motif");
        return ResponseEntity.ok(adminApplicationService.openDispute(id, motif));
    }

    @PostMapping("/{id}/dispute/resolve")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "APPLICATION_DISPUTE_RESOLVED", entityType = "Application", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Résoudre un litige", description = "ADMIN/RECRUITER: lever le litige administratif sur la candidature.")
    public ResponseEntity<ApplicationResponse> resolveDispute(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String comment = body != null ? body.get("comment") : null;
        return ResponseEntity.ok(adminApplicationService.resolveDispute(id, comment));
    }

    @PatchMapping("/{id}/incomplete")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "APPLICATION_INCOMPLETE_TOGGLED", entityType = "Application", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Marquer dossier incomplet", description = "ADMIN/RECRUITER: signaler ou lever le flag dossier incomplet.")
    public ResponseEntity<ApplicationResponse> toggleDossierIncomplet(
            @PathVariable String id,
            @RequestBody Map<String, Object> body
    ) {
        boolean incomplet = Boolean.TRUE.equals(body.get("incomplet"));
        String motif = body.get("motif") != null ? body.get("motif").toString() : null;
        return ResponseEntity.ok(adminApplicationService.toggleDossierIncomplet(id, incomplet, motif));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Operation(summary = "Supprimer candidature (Admin)", description = "ADMIN/RECRUITER: suppression administrative d'une candidature ou d'un doublon.")
    public ResponseEntity<Void> deleteApplicationAdmin(@PathVariable String id) {
        adminApplicationService.deleteApplicationAdmin(id);
        return ResponseEntity.noContent().build();
    }
}
