package com.placementhub.profile.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class PreferencesCleanListTest {

    @Test
    void trimsCollapsesSpacesAndDropsCaseInsensitiveDuplicatesKeepingFirstSpelling() {
        assertThat(PreferencesService.cleanList(Arrays.asList(
                "  Backend   Developer ", "backend developer", "", null, "Data Analyst", "DATA ANALYST")))
                .containsExactly("Backend Developer", "Data Analyst");
    }

    @Test
    void nullListBecomesEmpty() {
        assertThat(PreferencesService.cleanList(null)).isEmpty();
    }
}
