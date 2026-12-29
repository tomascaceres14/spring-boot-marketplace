package com.tomasdev.localmarket.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StringUtilsUnitTest {

    @Test
    void normalizesNamesForUrls() {
        assertThat(StringUtils.normalizeToSearch("My Green Shop")).isEqualTo("my-green-shop");
    }

    @Test
    void sequencesAreUnique() {
        assertThat(StringUtils.uniqueSequence()).hasSize(56).isNotEqualTo(StringUtils.uniqueSequence());
    }
}
