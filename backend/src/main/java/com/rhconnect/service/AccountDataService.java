package com.rhconnect.service;

import com.rhconnect.model.Offer;
import com.rhconnect.model.VerificationDoc;
import com.rhconnect.repository.ApplicationRepository;
import com.rhconnect.repository.CandidateProfileRepository;
import com.rhconnect.repository.CompanyProfileRepository;
import com.rhconnect.repository.OfferRepository;
import com.rhconnect.repository.RefreshTokenRepository;
import com.rhconnect.repository.UserNotificationRepository;
import com.rhconnect.repository.UserSettingsRepository;
import com.rhconnect.repository.VerificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/** Suppression en cascade des données rattachées à un compte. */
@Service
@RequiredArgsConstructor
public class AccountDataService {

    private final CandidateProfileRepository candidateProfileRepository;
    private final CompanyProfileRepository companyProfileRepository;
    private final ApplicationRepository applicationRepository;
    private final OfferRepository offerRepository;
    private final VerificationRepository verificationRepository;
    private final UserSettingsRepository userSettingsRepository;
    private final UserNotificationRepository userNotificationRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final FileStorageService fileStorageService;

    public void deleteAllDataOf(String userId) {
        candidateProfileRepository.findByUserId(userId).ifPresent(profile -> {
            applicationRepository.deleteAll(
                    applicationRepository.findByCandidateIdIn(List.of(profile.getId(), userId)));
            deleteVerification(profile.getId());
            fileStorageService.deleteFile(profile.getCvFileId());
            fileStorageService.deleteFile(profile.getPhotoFileId());
            candidateProfileRepository.delete(profile);
        });

        companyProfileRepository.findByUserId(userId).ifPresent(profile -> {
            List<Offer> offers = offerRepository.findByCompanyId(profile.getId());
            for (Offer offer : offers) {
                applicationRepository.deleteAll(applicationRepository.findByOfferId(offer.getId()));
            }
            offerRepository.deleteAll(offers);
            deleteVerification(profile.getId());
            fileStorageService.deleteFile(profile.getLogoFileId());
            companyProfileRepository.delete(profile);
        });

        userSettingsRepository.findByUserId(userId).ifPresent(userSettingsRepository::delete);
        userNotificationRepository.deleteByUserId(userId);
        refreshTokenRepository.deleteAll(refreshTokenRepository.findByUserId(userId));
    }

    private void deleteVerification(String profileId) {
        verificationRepository.findByCandidateId(profileId).ifPresent(verification -> {
            if (verification.getPieces() != null) {
                for (VerificationDoc piece : verification.getPieces()) {
                    fileStorageService.deleteFile(piece.getFileId());
                }
            }
            verificationRepository.delete(verification);
        });
    }
}
