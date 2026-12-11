package com.placementhub.profile.service;

import com.placementhub.catalog.service.CatalogService;
import com.placementhub.common.error.Errors;
import com.placementhub.common.error.Errors.FieldIssue;
import com.placementhub.common.error.Versions;
import com.placementhub.profile.domain.Certification;
import com.placementhub.profile.domain.StudentProfile;
import com.placementhub.profile.dto.CertificationDto;
import com.placementhub.profile.dto.ProfileRequest;
import com.placementhub.profile.dto.ProfileResponse;
import com.placementhub.profile.repository.CertificationRepository;
import com.placementhub.profile.repository.StudentProfileRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import com.placementhub.profile.event.StudentProfileChanged;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Academic profile and certifications. Every method takes the user id from the security
 * context (never from the request), so a student can only read or change their own data.
 */
@Service
public class ProfileService {

    static final String DEFAULT_TIMEZONE = "Asia/Kolkata";

    private final StudentProfileRepository profileRepository;
    private final CertificationRepository certificationRepository;
    private final CatalogService catalogService;
    private final ProfileRules rules;
    private final ApplicationEventPublisher events;

    public ProfileService(StudentProfileRepository profileRepository, CertificationRepository certificationRepository,
            CatalogService catalogService, ProfileRules rules, ApplicationEventPublisher events) {
        this.profileRepository = profileRepository;
        this.certificationRepository = certificationRepository;
        this.catalogService = catalogService;
        this.rules = rules;
        this.events = events;
    }

    /** @throws Errors.NotFound until the student has saved a profile (the frontend then shows onboarding) */
    @Transactional(readOnly = true)
    public ProfileResponse get(Long userId) {
        return find(userId).orElseThrow(() -> new Errors.NotFound("You have not created your profile yet."));
    }

    /** For other modules (e.g. eligibility): empty until the student has saved a profile. */
    @Transactional(readOnly = true)
    public Optional<ProfileResponse> find(Long userId) {
        return profileRepository.findById(userId)
                .map(profile -> ProfileResponse.from(profile, catalogService.branchName(profile.getBranchCode())));
    }

    @Transactional
    public ProfileResponse upsert(Long userId, ProfileRequest request) {
        List<FieldIssue> issues = new ArrayList<>(rules.check(request));
        String branchCode = request.branchCode().trim().toUpperCase(Locale.ROOT);
        if (!catalogService.branchExists(branchCode)) {
            issues.add(new FieldIssue("branchCode", "is not a known branch; choose one from the list"));
        }
        if (!issues.isEmpty()) {
            throw new Errors.InvalidInput(issues);
        }

        StudentProfile profile = profileRepository.findById(userId).orElseGet(() -> StudentProfile.newFor(userId));
        Versions.requireCurrent(profile.getVersion(), request.version());
        profile.update(new StudentProfile.AcademicDetails(
                request.collegeName().trim(),
                request.degree(),
                branchCode,
                blankToNull(request.specialization()),
                request.graduationYear(),
                request.currentSemester(),
                request.cgpa(),
                request.class10Percentage(),
                request.class12Percentage(),
                request.diplomaPercentage(),
                request.activeBacklogs(),
                request.historicalBacklogs(),
                request.timezone() == null || request.timezone().isBlank() ? DEFAULT_TIMEZONE : request.timezone().trim()));
        profile = profileRepository.saveAndFlush(profile);
        events.publishEvent(new StudentProfileChanged(userId)); // eligibility recalculates in this transaction
        return ProfileResponse.from(profile, catalogService.branchName(branchCode));
    }

    @Transactional(readOnly = true)
    public List<CertificationDto> certifications(Long userId) {
        return certificationRepository.findByUserIdOrderByIdAsc(userId).stream().map(CertificationDto::from).toList();
    }

    /** Replaces the whole list in one transaction: the student sees all of it saved, or none. */
    @Transactional
    public List<CertificationDto> replaceCertifications(Long userId, List<CertificationDto> certifications) {
        List<FieldIssue> issues = rules.check(certifications);
        if (!issues.isEmpty()) {
            throw new Errors.InvalidInput(issues);
        }
        certificationRepository.deleteAllForUser(userId);
        certificationRepository.saveAll(certifications.stream()
                .map(c -> new Certification(userId, c.name().trim(), blankToNull(c.issuer()), c.issuedOn(),
                        blankToNull(c.credentialUrl())))
                .toList());
        return certifications(userId);
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
