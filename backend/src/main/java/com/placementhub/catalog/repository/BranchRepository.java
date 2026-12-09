package com.placementhub.catalog.repository;

import com.placementhub.catalog.domain.Branch;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchRepository extends JpaRepository<Branch, String> {

    List<Branch> findAllByOrderBySortOrderAscNameAsc();
}
