package com.rhconnect.controller;

import com.rhconnect.dto.response.VerificationResponse;
import com.rhconnect.service.VerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/verifications")
@RequiredArgsConstructor
@Tag(name = "Vérifications", description = "Vérification administrative des profils candidats")
public class VerificationController {

    private final VerificationService verificationService;

    @GetMapping("/me")
    @PreAuthorize("hasRole('CANDIDATE')")
    @Operation(summary = "Ma vérification", description = "Candidat: statut et pièces de sa propre vérification.")
    public ResponseEntity<VerificationResponse> getMyVerification() {
        return ResponseEntity.ok(verificationService.getMyVerification());
    }

    @PostMapping(value = "/upload-piece", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CANDIDATE')")
    @Operation(summary = "Téléverser une pièce", description = "Candidat: ajoute une pièce justificative. Si statut VALIDE, reste VALIDE sinon EN_ATTENTE.")
    public ResponseEntity<VerificationResponse> uploadPiece(
            @RequestParam("fichier") MultipartFile fichier,
            @RequestParam("nomFichier") String nomFichier,
            @RequestParam("type") String type
    ) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(verificationService.uploadPiece(fichier, nomFichier, type));
    }

    @GetMapping("/{id}/download/{pieceId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Télécharger une pièce", description = "Candidat owner ou ADMIN/RECRUITER: récupère le fichier pièce.")
    public ResponseEntity<Resource> downloadPiece(
            @PathVariable String id,
            @PathVariable String pieceId
    ) {
        Resource resource = verificationService.downloadPiece(id, pieceId);
        String filename = verificationService.getPieceFileName(id, pieceId);
        String encodedFilename = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");

        // Détecter le type MIME pour permettre prévisualisation PDF/images
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        String disposition = "attachment";
        String lower = filename.toLowerCase();
        if (lower.endsWith(".pdf")) {
            mediaType = MediaType.APPLICATION_PDF;
            disposition = "inline";
        } else if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            mediaType = MediaType.IMAGE_JPEG;
            disposition = "inline";
        } else if (lower.endsWith(".png")) {
            mediaType = MediaType.IMAGE_PNG;
            disposition = "inline";
        }

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition + "; filename=\"" + filename + "\"; filename*=UTF-8''" + encodedFilename)
                .header("Access-Control-Expose-Headers", HttpHeaders.CONTENT_DISPOSITION)
                .body(resource);
    }

    // ---- Company verification ----

    @GetMapping("/company/me")
    @PreAuthorize("hasRole('COMPANY')")
    @Operation(summary = "Vérification entreprise", description = "COMPANY: statut et pièces de vérification de l'entreprise connectée.")
    public ResponseEntity<VerificationResponse> getCompanyVerification() {
        return ResponseEntity.ok(verificationService.getCompanyVerification());
    }

    @PostMapping(value = "/company/upload-piece", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('COMPANY')")
    @Operation(summary = "Téléverser une pièce entreprise", description = "COMPANY: ajoute un document officiel (RNE, statuts, certification).")
    public ResponseEntity<VerificationResponse> uploadCompanyPiece(
            @RequestParam("fichier") MultipartFile fichier,
            @RequestParam("nomFichier") String nomFichier,
            @RequestParam("type") String type
    ) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(verificationService.uploadCompanyPiece(fichier, nomFichier, type));
    }
}


