package com.placementhub.profile.service;

import com.placementhub.common.error.Errors.FieldIssue;
import com.placementhub.profile.dto.CertificationDto;
import com.placementhub.profile.dto.ProfileRequest;
import java.net.URI;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Year;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Profile rules that span several fields or depend on today's date, so they cannot be plain
 * Bean Validation annotations. Returns every problem at once (better form UX than one-by-one).
 */
@Component
public class ProfileRules {

    /** Graduates up to this many years ago can still use the platform (e.g. alumni). */
    static final int MAX_YEARS_SINCE_GRADUATION = 10;
    /** Longest programme considered: integrated/dual degrees take five to six years. */
    static final int MAX_YEARS_UNTIL_GRADUATION = 6;

    private final Clock clock;

    public ProfileRules(Clock clock) {
        this.clock = clock;
    }

    public List<FieldIssue> check(ProfileRequest request) {
        List<FieldIssue> issues = new ArrayList<>();
        int currentYear = Year.now(clock).getValue();
        int min = currentYear - MAX_YEARS_SINCE_GRADUATION;
        int max = currentYear + MAX_YEARS_UNTIL_GRADUATION;
        if (request.graduationYear() < min || request.graduationYear() > max) {
            issues.add(new FieldIssue("graduationYear", "must be between " + min + " and " + max));
        }
        if (request.class12Percentage() == null && request.diplomaPercentage() == null) {
            issues.add(new FieldIssue("class12Percentage",
                    "provide your class 12 percentage, or your diploma percentage if you joined via lateral entry"));
        }
        if (request.historicalBacklogs() < request.activeBacklogs()) {
            issues.add(new FieldIssue("historicalBacklogs",
                    "counts every backlog you have ever had, so it cannot be less than your active backlogs"));
        }
        if (request.timezone() != null && !request.timezone().isBlank() && !isValidZone(request.timezone())) {
            issues.add(new FieldIssue("timezone", "is not a valid time zone (e.g. Asia/Kolkata)"));
        }
        return issues;
    }

    public List<FieldIssue> check(List<CertificationDto> certifications) {
        List<FieldIssue> issues = new ArrayList<>();
        LocalDate today = LocalDate.now(clock);
        for (int i = 0; i < certifications.size(); i++) {
            CertificationDto c = certifications.get(i);
            if (c.issuedOn() != null && c.issuedOn().isAfter(today)) {
                issues.add(new FieldIssue("certifications[" + i + "].issuedOn", "cannot be in the future"));
            }
            if (c.credentialUrl() != null && !c.credentialUrl().isBlank() && !isSafeHttpUrl(c.credentialUrl())) {
                issues.add(new FieldIssue("certifications[" + i + "].credentialUrl",
                        "must be a full http:// or https:// link"));
            }
        }
        return issues;
    }

    /**
     * Only absolute http(s) URLs with a host. Rejects {@code javascript:}, {@code data:} and
     * other schemes, which would become XSS if a page ever rendered the link.
     */
    static boolean isSafeHttpUrl(String value) {
        try {
            URI uri = new URI(value.trim());
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            return (scheme.equals("http") || scheme.equals("https")) && uri.getHost() != null;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isValidZone(String zone) {
        try {
            ZoneId.of(zone);
            return true;
        } catch (DateTimeException e) {
            return false;
        }
    }
}
