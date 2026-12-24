package com.rhconnect.service;

import com.rhconnect.audit.Audit;
import com.rhconnect.dto.response.UserResponse;
import com.rhconnect.exception.BusinessException;
import com.rhconnect.exception.EntityNotFoundException;
import com.rhconnect.model.RefreshToken;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.Role;
import com.rhconnect.model.enums.VerificationStatus;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.RefreshTokenRepository;
import com.rhconnect.repository.UserRepository;
import com.rhconnect.security.CurrentUserService;
import com.rhconnect.security.JwtService;
import io.jsonwebtoken.Claims;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Administration des comptes (ADMIN) : séparée d'AuthService, qui ne garde que le compte de l'utilisateur connecté. */
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository userRepository;
    private final CompanyProfileRepository companyProfileRepository;
    private final RefreshTokenService refreshTokenService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AccountDataService accountDataService;
    private final PasswordEncoder passwordEncoder;
    private final UserResponseMapper userResponseMapper;

    @Audit(action = "USER_LIST", entityType = "User")
    public Page<UserResponse> getAllUsers(Pageable pageable) {
        return userRepository.findAll(pageable)
                .map(userResponseMapper::enriched);
    }

    @Audit(action = "USER_TOGGLE_VERIFICATION", entityType = "User", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public UserResponse toggleUserVerification(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User", userId));

        boolean currentVerified = user.isVerified();
        if (user.getRoles().contains(Role.COMPANY)) {
            var cpOpt = companyProfileRepository.findByUserId(userId);
            if (cpOpt.isPresent() && cpOpt.get().getVerifiedStatus() == VerificationStatus.VALIDE) {
                currentVerified = true;
            }
        }

        boolean newVerified = !currentVerified;
        user.setVerified(newVerified);
        user = userRepository.save(user);

        if (user.getRoles().contains(Role.COMPANY)) {
            companyProfileRepository.findByUserId(userId).ifPresent(cp -> {
                cp.setVerifiedStatus(newVerified ? VerificationStatus.VALIDE : VerificationStatus.EN_ATTENTE);
                companyProfileRepository.save(cp);
            });
        }
        return userResponseMapper.enriched(user);
    }

    @Audit(action = "USER_UPDATE_ROLE", entityType = "User", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public UserResponse updateUserRole(String userId, String roleStr) {
        checkNotSelfOrThrow(userId, "modifier le rôle de");

        Role newRole = Role.valueOf(roleStr.toUpperCase());
        Claims claims = CurrentUserService.getCurrentClaims();
        if (newRole == Role.ADMIN && !currentUserHasRole(Role.ADMIN, claims)) {
            throw new BusinessException("Seul un ADMIN peut attribuer le rôle ADMIN", "INSUFFICIENT_PRIVILEGE", 403);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User", userId));
        user.setRoles(List.of(newRole));
        user = userRepository.save(user);
        return UserResponseMapper.simple(user);
    }

    @Audit(action = "USER_TOGGLE_STATUS", entityType = "User", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public UserResponse toggleUserStatus(String userId) {
        checkNotSelfOrThrow(userId, "activer/désactiver");
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User", userId));
        user.setEnabled(!user.isEnabled());
        user = userRepository.save(user);
        if (!user.isEnabled()) {
            refreshTokenService.revokeAllUserRefreshTokens(userId);
        }
        return UserResponseMapper.simple(user);
    }

    @Audit(action = "USER_DELETE", entityType = "User", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public void deleteUser(String userId) {
        checkNotSelfOrThrow(userId, "supprimer");
        Claims claims = CurrentUserService.getCurrentClaims();
        if (!currentUserHasRole(Role.ADMIN, claims)) {
            throw new BusinessException("Seul un ADMIN peut supprimer un utilisateur", "INSUFFICIENT_PRIVILEGE", 403);
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User", userId));
        accountDataService.deleteAllDataOf(userId);
        userRepository.delete(user);
    }

    @Audit(action = "USER_RESET_PASSWORD", entityType = "User", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public void resetUserPassword(String userId, String newPassword) {
        Claims claims = CurrentUserService.getCurrentClaims();
        if (!currentUserHasRole(Role.ADMIN, claims)) {
            throw new BusinessException("Seul un ADMIN peut réinitialiser un mot de passe", "INSUFFICIENT_PRIVILEGE", 403);
        }
        
        if (newPassword == null || newPassword.isBlank()) {
            throw new BusinessException("Le nouveau mot de passe est requis", "MISSING_NEW_PASSWORD", 400);
        }
        
        // Valider la politique de mot de passe
        com.rhconnect.util.PasswordPolicyValidator.validatePassword(newPassword);
        
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User", userId));
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        refreshTokenService.revokeAllUserRefreshTokens(userId);
    }

    @Audit(action = "USER_VIEW_DETAIL", entityType = "User", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public UserResponse getUserDetail(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User", userId));
        return userResponseMapper.enriched(user);
    }

    @Audit(action = "USER_IMPERSONATE", entityType = "User", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public Map<String, Object> impersonateUser(String targetUserId) {
        Claims claims = CurrentUserService.getCurrentClaims();
        if (!currentUserHasRole(Role.ADMIN, claims)) {
            throw new BusinessException("Seul un ADMIN peut se connecter en tant qu'un autre utilisateur", "INSUFFICIENT_PRIVILEGE", 403);
        }
        // Pas d'impersonation imbriquée : la réponse contient les vrais jetons du compte courant,
        // qui serait ici le compte imité (l'admin réel les obtiendrait sans trace d'impersonation).
        if (CurrentUserService.getImpersonatorId() != null) {
            throw new BusinessException("Terminez l'impersonation en cours avant d'en commencer une autre",
                    "IMPERSONATION_IN_PROGRESS", 403);
        }
        checkNotSelfOrThrow(targetUserId, "vous impersonner vous-même en tant que");

        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new EntityNotFoundException("User", targetUserId));
        if (!target.isEnabled()) {
            throw new BusinessException("Le compte cible est désactivé", "TARGET_DISABLED", 400);
        }

        String currentId = CurrentUserService.getCurrentUserId();
        User current = userRepository.findById(currentId)
                .orElseThrow(() -> new EntityNotFoundException("User", currentId));

        List<String> targetRolesStr = target.getRoles().stream().map(Enum::name).collect(Collectors.toList());
        // Le jeton garde l'administrateur réel, à qui le journal d'audit attribue les actions.
        String impersonatedAccessToken = JwtService.generateImpersonationToken(
                target.getId(), targetRolesStr, target.getEmail(), current.getId(), current.getEmail());

        List<String> currentRolesStr = current.getRoles().stream().map(Enum::name).collect(Collectors.toList());
        String originalAccessToken = JwtService.generateAccessToken(current.getId(), currentRolesStr, current.getEmail());
        RefreshToken originalRefresh = refreshTokenService.createRefreshToken(current.getId());

        Map<String, Object> result = new HashMap<>();
        result.put("accessToken", impersonatedAccessToken);
        result.put("originalAccessToken", originalAccessToken);
        result.put("originalRefreshToken", originalRefresh.getToken());
        result.put("impersonatedUser", UserResponseMapper.simple(target));
        return result;
    }

    @Audit(action = "USER_VIEW_SESSIONS", entityType = "User", captureEntityIdFromArg = true, entityIdArgIndex = 0)
    public List<Map<String, Object>> getUserSessions(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User", userId));
        List<RefreshToken> tokens = refreshTokenRepository.findByUserId(userId);
        return tokens.stream().map(rt -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", rt.getId());
            m.put("createdAt", rt.getCreatedAt() != null ? rt.getCreatedAt().toString() : null);
            m.put("expiresAt", rt.getExpiresAt() != null ? rt.getExpiresAt().toString() : null);
            m.put("revoked", rt.isRevoked());
            return m;
        }).collect(Collectors.toList());
    }

    private void checkNotSelfOrThrow(String userId, String actionVerb) {
        String currentUserId = CurrentUserService.getCurrentUserId();
        if (currentUserId != null && currentUserId.equals(userId)) {
            throw new BusinessException(
                    "Vous ne pouvez pas " + actionVerb + " votre propre compte",
                    "SELF_ACTION_FORBIDDEN", 400);
        }
    }

    private boolean currentUserHasRole(Role requiredRole, Claims claims) {
        if (claims == null) return false;
        Object rolesObj = claims.get("roles");
        if (rolesObj instanceof List<?> rolesList) {
            return rolesList.contains(requiredRole.name());
        }
        return false;
    }
}
