package com.placementhub.catalog.dto;

import com.placementhub.catalog.domain.Branch;

public record BranchResponse(String code, String name) {

    public static BranchResponse from(Branch branch) {
        return new BranchResponse(branch.getCode(), branch.getName());
    }
}
