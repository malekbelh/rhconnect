package com.rhconnect.service;

import com.rhconnect.dto.response.CandidateProfileResponse;
import com.rhconnect.dto.response.CompanyProfileResponse;
import com.rhconnect.dto.response.UserResponse;
import com.rhconnect.model.CandidateProfile;
import com.rhconnect.model.CompanyProfile;
import com.rhconnect.model.User;
import com.rhconnect.model.enums.Role;
import com.rhconnect.model.enums.VerificationStatus;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Construit les UserResponse, partagés par AuthService (compte) et AdminUserService (administration). */
@Component
@RequiredArgsConstructor
public class UserResponseMapper {

    private final CandidateProfileRepository candidateProfileRepository;
    private final CompanyProfileRepository companyProfileRepository;

    public static UserResponse simple(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .roles(user.getRoles())
                .enabled(user.isEnabled())
                .verified(user.isVerified())
                .createdAt(user.getCreatedAt())
                .build();
    }

    public UserResponse enriched(User user) {
        UserResponse.UserResponseBuilder builder = UserResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .roles(user.getRoles())
                .enabled(user.isEnabled())
                .verified(user.isVerified())
                .createdAt(user.getCreatedAt());

        if (user.getRoles().contains(Role.CANDIDATE)) {
            candidateProfileRepository.findByUserId(user.getId())
                    .ifPresent(p -> builder.candidateProfile(toCandidateProfileResponse(p)));
        } else if (user.getRoles().contains(Role.COMPANY)) {
            companyProfileRepository.findByUserId(user.getId())
                    .ifPresent(p -> {
                        builder.companyProfile(toCompanyProfileResponse(p));
                        if (p.getVerifiedStatus() == VerificationStatus.VALIDE) {
                            builder.verified(true);
                        }
                    });
        }

        return builder.build();
    }

    private static CandidateProfileResponse toCandidateProfileResponse(CandidateProfile p) {
        return CandidateProfileResponse.builder()
                .id(p.getId())
                .userId(p.getUserId())
                .firstName(p.getFirstName())
                .lastName(p.getLastName())
                .phone(p.getPhone())
                .address(p.getAddress())
                .bio(p.getBio())
                .competences(p.getCompetences())
                .parcours(p.getParcours())
                .formation(p.getFormation())
                .cvFileId(p.getCvFileId())
                .cvFileName(p.getCvFileName())
                .photoFileId(p.getPhotoFileId())
                .photoFileName(p.getPhotoFileName())
                .matchingTags(p.getMatchingTags())
                .build();
    }

    private static CompanyProfileResponse toCompanyProfileResponse(CompanyProfile p) {
        return CompanyProfileResponse.builder()
                .id(p.getId())
                .userId(p.getUserId())
                .companyName(p.getCompanyName())
                .siret(p.getSiret())
                .sector(p.getIndustry())
                .size(p.getSize())
                .description(p.getDescription())
                .address(p.getAddress())
                .phone(p.getPhone())
                .website(p.getWebsite())
                .verifiedStatus(p.getVerifiedStatus())
                .build();
    }
}
