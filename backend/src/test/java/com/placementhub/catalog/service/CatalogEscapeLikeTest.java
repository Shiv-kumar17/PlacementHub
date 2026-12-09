package com.placementhub.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CatalogEscapeLikeTest {

    @Test
    void escapesLikeWildcardsAndTheEscapeCharacter() {
        assertThat(CatalogService.escapeLike("100%_done!")).isEqualTo("100!%!_done!!");
    }

    @Test
    void leavesOrdinaryTextAlone() {
        assertThat(CatalogService.escapeLike("c++")).isEqualTo("c++");
    }
}
