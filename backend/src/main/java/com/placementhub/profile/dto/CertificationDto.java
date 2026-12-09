package com.placementhub.profile.dto;

import com.placementhub.profile.domain.Certification;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** A certification, used for both request and response. */
public record CertificationDto(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 120) String issuer,
        LocalDate issuedOn,
        @Size(max = 500) String credentialUrl) {

    public static CertificationDto from(Certification c) {
        return new CertificationDto(c.getName(), c.getIssuer(), c.getIssuedOn(), c.getCredentialUrl());
    }

    /** PUT body: the complete list (replace-all). */
    public record ListRequest(@NotNull @Size(max = 20) List<@Valid @NotNull CertificationDto> certifications) {
    }
}
