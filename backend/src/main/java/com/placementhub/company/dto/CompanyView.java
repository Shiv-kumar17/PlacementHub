package com.placementhub.company.dto;

import com.placementhub.company.domain.Company;

/** How other modules (and the API) see a company. */
public record CompanyView(Long id, String publicId, String name, String website, boolean demo) {

    public static CompanyView from(Company company) {
        return new CompanyView(company.getId(), company.getPublicId(), company.getName(), company.getWebsite(),
                company.isDemo());
    }
}
