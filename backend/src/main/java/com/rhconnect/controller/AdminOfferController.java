package com.rhconnect.controller;

import com.rhconnect.audit.Audit;
import com.rhconnect.dto.response.OfferResponse;
import com.rhconnect.service.AdminOfferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Administration des offres : mêmes routes qu'avant (/api/offers/admin/...), sorties d'OfferController. */
@RestController
@RequestMapping("/api/offers/admin")
@RequiredArgsConstructor
@Tag(name = "Admin - Offres", description = "Administration et modération des offres (ADMIN, RECRUITER)")
public class AdminOfferController {

    private final AdminOfferService adminOfferService;

    @GetMapping("/all")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Operation(summary = "Toutes les offres pour admin", description = "ADMIN/RECRUITER: liste complète de toutes les offres avec stats (vues, candidatures, infos modération).")
    public ResponseEntity<List<OfferResponse>> getAllOffersForAdmin() {
        return ResponseEntity.ok(adminOfferService.getAllOffersForAdmin());
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Operation(summary = "Statistiques globales des offres", description = "ADMIN/RECRUITER: total, par statut, vues totales, candidatures totales.")
    public ResponseEntity<Map<String, Object>> getAdminStats() {
        return ResponseEntity.ok(adminOfferService.getAdminStats());
    }

    @PatchMapping("/{id}/moderate")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "OFFER_MODERATED", entityType = "Offer", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Modérer une offre", description = "ADMIN/RECRUITER: APPROVE → ACTIVE, REJECT → REJECTED, REQUEST_EDIT → DRAFT. Historique de modération conservé.")
    public ResponseEntity<OfferResponse> moderateOffer(
            @PathVariable String id,
            @RequestBody Map<String, String> body
    ) {
        String action = body.get("action");
        String comment = body.getOrDefault("comment", "");
        return ResponseEntity.ok(adminOfferService.moderateOffer(id, action, comment));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "OFFER_ADMIN_UPDATE", entityType = "Offer", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Mise à jour admin d'une offre", description = "ADMIN/RECRUITER: modifier statut, titre, description, note modération.")
    public ResponseEntity<OfferResponse> updateOfferAdmin(
            @PathVariable String id,
            @RequestBody Map<String, Object> body
    ) {
        return ResponseEntity.ok(adminOfferService.updateOfferAdmin(id, body));
    }

    @PostMapping("/{id}/duplicate")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @Audit(action = "OFFER_DUPLICATED", entityType = "Offer", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    @Operation(summary = "Dupliquer une offre", description = "ADMIN/RECRUITER: clone une offre en DRAFT avec le préfixe [Copie].")
    public ResponseEntity<OfferResponse> duplicateOffer(@PathVariable String id) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminOfferService.duplicateOffer(id));
    }
}

