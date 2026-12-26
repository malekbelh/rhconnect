package com.rhconnect.exception;

import com.rhconnect.dto.response.ApiResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Une erreur du client donne un code 4xx, sans détail interne dans la réponse. */
class GlobalExceptionHandlerStatusTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void un_acces_refuse_donne_401_sans_connexion_et_403_une_fois_connecte() {
        AccessDeniedException refus = new AccessDeniedException("x");
        assertEquals(HttpStatus.UNAUTHORIZED, handler.handleAccessDeniedException(refus).getStatusCode());

        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "cle", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        assertEquals(HttpStatus.UNAUTHORIZED, handler.handleAccessDeniedException(refus).getStatusCode());

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("u1", null, List.of()));
        assertEquals(HttpStatus.FORBIDDEN, handler.handleAccessDeniedException(refus).getStatusCode());
    }

    @Test
    void les_erreurs_de_requete_ont_chacune_leur_code() {
        assertEquals(HttpStatus.BAD_REQUEST, handler.handleBadRequest(new IllegalArgumentException("x")).getStatusCode());
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED,
                handler.handleMethodNotSupported(new HttpRequestMethodNotSupportedException("PATCH")).getStatusCode());
        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, handler.handleMediaType(
                new HttpMediaTypeNotSupportedException(MediaType.TEXT_PLAIN, List.of())).getStatusCode());
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE,
                handler.handleMaxUpload(new MaxUploadSizeExceededException(10)).getStatusCode());
    }

    @Test
    void un_doublon_donne_409_sans_reveler_la_valeur() {
        ResponseEntity<ApiResponse<Void>> r = handler.handleDuplicateKey(
                new DuplicateKeyException("E11000 dup key: { email: \"ali@test.tn\" }"));

        assertEquals(HttpStatus.CONFLICT, r.getStatusCode());
        assertFalse(r.getBody().getMessage().contains("ali@test.tn"));
    }

    @Test
    void une_erreur_metier_garde_son_code_ou_prend_celui_de_sa_categorie() {
        assertEquals(403, new BusinessException("x", "FORBIDDEN").getHttpStatus());
        assertEquals(404, new BusinessException("x", "OFFER_NOT_FOUND").getHttpStatus());
        assertEquals(422, new BusinessException("x", "INVALID_STATUS").getHttpStatus());
        assertEquals(422, new BusinessException("x", (String) null).getHttpStatus());
        assertEquals(409, handler.handleBusinessException(
                new BusinessException("x", "EMAIL_ALREADY_EXISTS", 409)).getStatusCode().value());
    }
}
