package com.dframework.builder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DesignStoreTest {

    @TempDir
    Path temp;

    @Test
    void savesByIdAndListsWhatsThere() throws Exception {
        DesignStore store = new DesignStore(temp.resolve("cartridges"));
        assertThat(store.list()).isEmpty();
        assertThat(store.save(Examples.bookFinder())).isEqualTo(temp.resolve("cartridges/book-finder.json"));
        store.save(Examples.bookApi());
        Files.writeString(store.folder().resolve("broken.json"), "{");
        assertThat(store.list()).extracting(e -> e.file().getFileName().toString())
                .containsExactly("book-api.json", "book-finder.json", "broken.json");
        assertThat(store.list().get(1).design()).isEqualTo(Examples.bookFinder());
        assertThat(store.list().get(2).readable()).isFalse();
        assertThat(store.list().get(2).problem()).startsWith("This isn't a Cartridge file:");
    }

    @Test
    void wontSaveUnderANameThatCantNameAFile() {
        DesignStore store = new DesignStore(temp);
        assertThatThrownBy(() -> store.save(CartridgeDesign.blank().with("id", "../escape")))
                .hasMessageContaining("small letters, digits and hyphens");
        assertThat(temp.getParent().resolve("escape.json")).doesNotExist();
    }
}
