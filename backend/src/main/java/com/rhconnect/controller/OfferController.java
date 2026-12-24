package com.rhconnect.controller;

import com.rhconnect.dto.request.CreateOfferRequest;
import com.rhconnect.dto.request.UpdateOfferRequest;
import com.rhconnect.dto.response.OfferResponse;
import com.rhconnect.model.enums.NiveauExperience;
import com.rhconnect.model.enums.TypeContrat;
import com.rhconnect.service.OfferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/offers")
@RequiredArgsConstructor
@Tag(name = "Offres", description = "Gestion des offres d'emploi")
public class OfferController {

    private final OfferService offerService;

    @GetMapping
    @Operation(summary = "Rechercher des offres", description = "Liste paginée des offres actives avec filtres. Si candidat, ajoute le matchingScore.")
    public ResponseEntity<Page<OfferResponse>> searchOffers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String competence,
            @RequestParam(required = false) NiveauExperience niveauExperience,
            @RequestParam(required = false) TypeContrat typeContrat,
            @RequestParam(required = false) String localisation,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "datePublication"));
        return ResponseEntity.ok(offerService.searchOffers(keyword, competence, niveauExperience, typeContrat, localisation, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'une offre", description = "Retourne une offre par son ID. Si candidat, ajoute le matchingScore.")
    public ResponseEntity<OfferResponse> getOfferById(@PathVariable String id) {
        return ResponseEntity.ok(offerService.getOfferById(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('COMPANY','ADMIN')")
    @Operation(summary = "Créer une offre", description = "Crée une nouvelle offre. Entreprise -> son profil; Admin -> companyId requis.")
    public ResponseEntity<OfferResponse> createOffer(
            @Valid @RequestBody CreateOfferRequest request,
            @RequestParam(required = false) String companyId
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(offerService.createOffer(request, companyId));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('COMPANY')")
    @Operation(summary = "Mes offres", description = "Liste des offres publiées par l'entreprise connectée.")
    public ResponseEntity<List<OfferResponse>> getMyOffers() {
        return ResponseEntity.ok(offerService.getMyOffers());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('COMPANY','ADMIN')")
    @Operation(summary = "Modifier une offre", description = "Modifie une offre. Vérification de la propriété si COMPANY.")
    public ResponseEntity<OfferResponse> updateOffer(@PathVariable String id, @Valid @RequestBody UpdateOfferRequest request) {
        return ResponseEntity.ok(offerService.updateOffer(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('COMPANY','ADMIN')")
    @Operation(summary = "Supprimer une offre", description = "Supprime une offre. Vérification de la propriété si COMPANY.")
    public ResponseEntity<Void> deleteOffer(@PathVariable String id) {
        offerService.deleteOffer(id);
        return ResponseEntity.noContent().build();
    }
}
