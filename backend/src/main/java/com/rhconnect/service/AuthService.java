package com.rhconnect.service;

import com.rhconnect.audit.Audit;
import com.rhconnect.audit.AuditService;
import com.rhconnect.dto.request.LoginRequest;
import com.rhconnect.dto.request.RegisterRequest;
import com.rhconnect.dto.response.AuthResponse;
import com.rhconnect.dto.response.UserResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.exception.EntityNotFoundException;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.PasswordResetToken;
import com.rhconnect.model.RefreshToken;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.Role;
import com.rhconnect.model.enums.VerificationStatus;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.PasswordResetTokenRepository;
import com.rhconnect.repository.UserRepository;
import com.rhconnect.security.JwtService;
import com.rhconnect.security.CurrentUserService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;



@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final CandidateProfileRepository candidateProfileRepository;
    private final CompanyProfileRepository companyProfileRepository;
    private final RefreshTokenService refreshTokenService;
    private final UserResponseMapper userResponseMapper;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final EmailNotificationService emailNotificationService;
    private final UserNotificationService userNotificationService;
    private final AccountDataService accountDataService;
    private final com.rhconnect.repository.VerificationRepository verificationRepository;

    @Value("${rhconnect.password.reset.token-ttl-minutes:30}")
    private long passwordResetTokenTtlMinutes;

    @Value("${rhconnect.app.base-url:http://localhost:5173}")
    private String appBaseUrl;

    @Value("${rhconnect.jwt.access-token-ttl-seconds:3600}")
    private long accessTokenTtlSeconds;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.getRole() == Role.ADMIN || request.getRole() == Role.RECRUITER) {
            throw new BusinessException("Ce rôle n'est pas autorisé à l'inscription", "ROLE_NOT_ALLOWED", 400);
        }
        request.setEmail(normalizeEmail(request.getEmail()));
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException("Cet email est déjà utilisé", "EMAIL_ALREADY_EXISTS", 409);
        }

        // Valider la politique de mot de passe
        com.rhconnect.util.PasswordPolicyValidator.validatePassword(request.getPassword());

        User user = User.builder()
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .roles(List.of(request.getRole()))
                .enabled(true)
                .verified(false)
                .build();
        user = userRepository.save(user);

        if (request.getRole() == Role.CANDIDATE) {
            CandidateProfile profile = CandidateProfile.builder()
                    .userId(user.getId())
                    .firstName(request.getFirstName())
                    .lastName(request.getLastName())
                    .phone(request.getPhone())
                    .address(request.getAddress())
                    .build();
            candidateProfileRepository.save(profile);
            
            // Envoyer email de bienvenue candidat
            emailNotificationService.sendCandidateWelcomeEmailAsync(user.getEmail(), "Candidat");
            
            // Notifier les admins
            userNotificationService.createAdminNotification(
                    "NEW_CANDIDATE",
                    "Nouveau candidat inscrit",
                    "Un nouveau candidat " + user.getEmail() + " vient de s'inscrire.",
                    "/admin/candidates"
            );
        } else if (request.getRole() == Role.COMPANY) {
            CompanyProfile profile = CompanyProfile.builder()
                    .userId(user.getId())
                    .companyName(request.getCompanyName())
                    .siret(request.getSiret())
                    .phone(request.getPhone())
                    .address(request.getAddress())
                    .verifiedStatus(VerificationStatus.EN_ATTENTE)
                    .build();
            CompanyProfile savedProfile = companyProfileRepository.save(profile);
            
            // Créer le dossier de vérification entreprise
            verificationRepository.save(com.rhconnect.model.Verification.builder()
                    .candidateId(savedProfile.getId())
                    .pieces(new java.util.ArrayList<>())
                    .statut(VerificationStatus.EN_ATTENTE)
                    .createdAt(LocalDateTime.now())
                    .build());
            
            // Envoyer email de bienvenue entreprise
            emailNotificationService.sendCompanyWelcomeEmailAsync(user.getEmail(), "Entreprise");
            
            // Notifier les admins
            userNotificationService.createAdminNotification(
                    "NEW_COMPANY",
                    "Nouvelle entreprise inscrite",
                    "Une nouvelle entreprise " + user.getEmail() + " vient de s'inscrire.",
                    "/admin/verifications"
            );
        }

        Map<String, Object> registerDetails = new HashMap<>();
        registerDetails.put("email", user.getEmail());
        registerDetails.put("role", request.getRole().name());
        auditService.logAsUser(user.getId(), user.getEmail(), user.getRoles(),
                "USER_REGISTER", "User", user.getId(), registerDetails, extractClientIp());

        return buildAuthResponse(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        request.setEmail(normalizeEmail(request.getEmail()));
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> {
                    Map<String, Object> failDetails = new HashMap<>();
                    failDetails.put("email", request.getEmail());
                    failDetails.put("reason", "USER_NOT_FOUND");
                    auditService.logAsUser(null, request.getEmail(), null,
                            "LOGIN_FAILURE", "Auth", null, failDetails, extractClientIp());
                    return new BusinessException("Identifiants invalides", "INVALID_CREDENTIALS", 401);
                });

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            Map<String, Object> failDetails = new HashMap<>();
            failDetails.put("email", request.getEmail());
            failDetails.put("reason", "BAD_PASSWORD");
            auditService.logAsUser(null, request.getEmail(), null,
                    "LOGIN_FAILURE", "Auth", null, failDetails, extractClientIp());
            throw new BusinessException("Identifiants invalides", "INVALID_CREDENTIALS", 401);
        }

        // Vérifié après le mot de passe pour ne pas révéler l'état d'un compte à un tiers
        if (!user.isEnabled()) {
            Map<String, Object> failDetails = new HashMap<>();
            failDetails.put("email", request.getEmail());
            failDetails.put("reason", "ACCOUNT_DISABLED");
            auditService.logAsUser(user.getId(), user.getEmail(), user.getRoles(),
                    "LOGIN_FAILURE", "Auth", user.getId(), failDetails, extractClientIp());
            throw new BusinessException("Votre compte a été désactivé. Contactez le support.", "ACCOUNT_DISABLED", 403);
        }

        user.setLastLogin(LocalDateTime.now());
        userRepository.save(user);

        Map<String, Object> loginDetails = new HashMap<>();
        loginDetails.put("email", user.getEmail());
        loginDetails.put("roles", user.getRoles().stream().map(Enum::name).collect(Collectors.toList()));
        auditService.logAsUser(user.getId(), user.getEmail(), user.getRoles(),
                "LOGIN_SUCCESS", "Auth", user.getId(), loginDetails, extractClientIp());

        return buildAuthResponse(user);
    }

    @Transactional
    public AuthResponse refreshToken(String refreshTokenStr) {
        RefreshToken refreshToken = refreshTokenService.validateRefreshToken(refreshTokenStr);
        User user = refreshTokenService.getUserFromRefreshToken(refreshToken);

        refreshTokenService.revokeRefreshToken(refreshTokenStr);

        if (!user.isEnabled()) {
            throw new BusinessException("Votre compte a été désactivé. Contactez le support.", "ACCOUNT_DISABLED", 401);
        }

        return buildAuthResponse(user);
    }

    @Transactional
    public void logout(String refreshTokenStr) {
        User logoutUser = null;
        try {
            RefreshToken rt = refreshTokenService.findByToken(refreshTokenStr);
            logoutUser = userRepository.findById(rt.getUserId()).orElse(null);
            refreshTokenService.revokeRefreshToken(refreshTokenStr);
        } catch (BusinessException e) {
        }

        if (logoutUser != null) {
            Map<String, Object> logoutDetails = new HashMap<>();
            logoutDetails.put("email", logoutUser.getEmail());
            auditService.logAsUser(logoutUser.getId(), logoutUser.getEmail(), logoutUser.getRoles(),
                    "LOGOUT", "Auth", logoutUser.getId(), logoutDetails, extractClientIp());
        }
    }

    @Audit(action = "USER_ME", entityType = "User", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public UserResponse me(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("Utilisateur non trouvé", "USER_NOT_FOUND", 404));
        return userResponseMapper.enriched(user);
    }

    @Transactional
    @Audit(action = "USER_CHANGE_EMAIL", entityType = "User")
    public void changeMyEmail(String newEmail, String password) {
        String userId = CurrentUserService.getCurrentUserId();
        if (userId == null || userId.isBlank()) {
            throw new BusinessException("Utilisateur non authentifié", "UNAUTHORIZED", 401);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("Utilisateur non trouvé", "USER_NOT_FOUND", 404));

        if (password == null || password.isBlank() || !passwordEncoder.matches(password, user.getPassword())) {
            throw new BusinessException("Mot de passe actuel incorrect", "INVALID_CURRENT_PASSWORD", 400);
        }

        String normalizedEmail = normalizeEmail(newEmail);
        if (normalizedEmail.isBlank()) {
            throw new BusinessException("Le nouvel email est requis", "MISSING_EMAIL", 400);
        }
        if (!com.rhconnect.util.XssSanitizer.isValidEmail(normalizedEmail)) {
            throw new BusinessException("Email invalide", "INVALID_EMAIL", 400);
        }

        userRepository.findByEmail(normalizedEmail)
                .ifPresent(existing -> {
                    if (!existing.getId().equals(userId)) {
                        throw new BusinessException("Cet email est déjà utilisé", "EMAIL_ALREADY_EXISTS", 409);
                    }
                });

        user.setEmail(normalizedEmail);
        userRepository.save(user);
    }

    @Transactional
    @Audit(action = "USER_CHANGE_PASSWORD", entityType = "User")
    public void changeMyPassword(String currentPassword, String newPassword) {
        String userId = CurrentUserService.getCurrentUserId();
        if (userId == null || userId.isBlank()) {
            throw new BusinessException("Utilisateur non authentifié", "UNAUTHORIZED", 401);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("Utilisateur non trouvé", "USER_NOT_FOUND", 404));

        if (currentPassword == null || currentPassword.isBlank() || !passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new BusinessException("Mot de passe actuel incorrect", "INVALID_CURRENT_PASSWORD", 400);
        }

        if (newPassword == null || newPassword.isBlank()) {
            throw new BusinessException("Le nouveau mot de passe est requis", "MISSING_NEW_PASSWORD", 400);
        }

        // Valider la politique de mot de passe
        com.rhconnect.util.PasswordPolicyValidator.validatePassword(newPassword);

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    @Transactional
    @Audit(action = "USER_DELETE_SELF", entityType = "User")
    public void deleteMyAccount(String password) {
        String userId = CurrentUserService.getCurrentUserId();
        if (userId == null || userId.isBlank()) {
            throw new BusinessException("Utilisateur non authentifié", "UNAUTHORIZED", 401);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("Utilisateur non trouvé", "USER_NOT_FOUND", 404));

        if (password == null || password.isBlank() || !passwordEncoder.matches(password, user.getPassword())) {
            throw new BusinessException("Mot de passe actuel incorrect", "INVALID_CURRENT_PASSWORD", 400);
        }

        accountDataService.deleteAllDataOf(userId);
        userRepository.delete(user);
    }

    // ========== PASSWORD RESET (Mot de passe oublié) ==========

    /**
     * Étape 1 : Demande de réinitialisation - génère un token et envoie un email
     */
    @Transactional
    public void requestPasswordReset(String email) {
        if (email == null || email.isBlank()) {
            throw new BusinessException("L'email est requis", "MISSING_EMAIL", 400);
        }

        String normalizedEmail = normalizeEmail(email);

        java.util.Optional<User> userOpt = userRepository.findByEmail(normalizedEmail);
        if (userOpt.isEmpty()) {
            // Pour éviter l'énumération des emails, on retourne un succès silencieux
            // même si l'email n'existe pas
            return;
        }

        User user = userOpt.get();

        String token = java.util.UUID.randomUUID().toString().replace("-", "");
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(passwordResetTokenTtlMinutes);

        PasswordResetToken resetToken = PasswordResetToken.builder()
                .userId(user.getId())
                .token(token)
                .expiresAt(expiresAt)
                .used(false)
                .build();
        passwordResetTokenRepository.save(resetToken);

        String resetLink = appBaseUrl + "/auth/reset-password?token=" + token;
        emailNotificationService.sendPasswordResetEmailAsync(user.getEmail(), resetLink);

        Map<String, Object> details = new HashMap<>();
        details.put("email", user.getEmail());
        details.put("tokenExpiresAt", expiresAt.toString());
        auditService.logAsUser(user.getId(), user.getEmail(), user.getRoles(),
                "PASSWORD_RESET_REQUESTED", "PasswordReset", null, details, extractClientIp());
    }

    /**
     * Étape 2 : Validation du token + changement de mot de passe
     */
    @Transactional
    public void confirmPasswordReset(String token, String newPassword) {
        if (token == null || token.isBlank()) {
            throw new BusinessException("Le token de réinitialisation est requis", "MISSING_TOKEN", 400);
        }
        if (newPassword == null || newPassword.isBlank()) {
            throw new BusinessException("Le nouveau mot de passe est requis", "MISSING_NEW_PASSWORD", 400);
        }

        com.rhconnect.util.PasswordPolicyValidator.validatePassword(newPassword);

        LocalDateTime now = LocalDateTime.now();
        PasswordResetToken resetToken = passwordResetTokenRepository.findValidToken(token, now)
                .orElseThrow(() -> new BusinessException(
                        "Le lien de réinitialisation est invalide ou a expiré.",
                        "INVALID_RESET_TOKEN",
                        400
                ));

        User user = userRepository.findById(resetToken.getUserId())
                .orElseThrow(() -> new EntityNotFoundException("User", resetToken.getUserId()));

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        resetToken.setUsed(true);
        passwordResetTokenRepository.save(resetToken);

        refreshTokenService.revokeAllUserRefreshTokens(user.getId());

        Map<String, Object> details = new HashMap<>();
        details.put("email", user.getEmail());
        details.put("reason", "Password reset");
        auditService.logAsUser(user.getId(), user.getEmail(), user.getRoles(),
                "PASSWORD_RESET_CONFIRMED", "User", user.getId(), details, extractClientIp());
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private AuthResponse buildAuthResponse(User user) {
        List<String> rolesStr = user.getRoles().stream()
                .map(Enum::name)
                .collect(Collectors.toList());

        String accessToken = JwtService.generateAccessToken(user.getId(), rolesStr, user.getEmail());
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user.getId());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken.getToken())
                .tokenType("Bearer")
                .expiresIn(accessTokenTtlSeconds)
                .user(UserResponseMapper.simple(user))
                .build();
    }


    private String extractClientIp() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest request = attrs.getRequest();
                String xForwardedFor = request.getHeader("X-Forwarded-For");
                if (xForwardedFor != null && !xForwardedFor.isBlank()) {
                    return xForwardedFor.split(",")[0].trim();
                }
                return request.getRemoteAddr();
            }
        } catch (Exception e) {
        }
        return null;
    }
}
