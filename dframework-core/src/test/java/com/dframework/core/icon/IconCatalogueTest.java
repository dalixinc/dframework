package com.dframework.core.icon;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.dframework.core.icon.IconCatalogue.Entry;

class IconCatalogueTest {

    /** The manifests are the inventory, so DIcons' lists must match them exactly. */
    @Test
    void theCataloguesAndDIconsListTheSameIcons() {
        assertThat(IconCatalogue.JEWELS.entries()).extracting(Entry::id).hasSize(34).doesNotHaveDuplicates();
        assertThat(IconCatalogue.SPECTRUM.entries()).extracting(Entry::id).hasSize(93).doesNotHaveDuplicates();
        assertThat(IconCatalogue.JEWELS.entries().stream().map(Entry::id).collect(Collectors.toSet()))
                .isEqualTo(DIcons.jewelIds());
        assertThat(IconCatalogue.SPECTRUM.entries().stream().map(Entry::id).collect(Collectors.toSet()))
                .isEqualTo(DIcons.spectrumIds());
    }

    @Test
    void everyIconHasANameAndAGroup() {
        for (IconCatalogue pack : IconCatalogue.values()) {
            assertThat(pack.entries()).allSatisfy(entry -> {
                assertThat(entry.label()).isNotBlank().doesNotContain("\\");
                assertThat(entry.group()).isNotBlank().doesNotContain("\\");
            });
        }
    }

    @Test
    void searchesIdNameAndGroup() {
        assertThat(ids(IconCatalogue.JEWELS.search("server"))).containsExactly("d-server");
        assertThat(ids(IconCatalogue.JEWELS.search("  CALL log "))).containsExactly("log-call");
        assertThat(ids(IconCatalogue.SPECTRUM.search("security"))).contains("certificate", "key", "shield", "bug");
        assertThat(IconCatalogue.JEWELS.search(" ")).isEqualTo(IconCatalogue.JEWELS.entries());
        assertThat(IconCatalogue.JEWELS.search("no such icon")).isEmpty();
    }

    private static List<String> ids(List<Entry> entries) {
        return entries.stream().map(Entry::id).toList();
    }
}
