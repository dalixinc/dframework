package com.dframework.dpaint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The open picture and its file. */
class DocumentTest {

    @TempDir
    Path folder;

    private final Document document = new Document();

    private void draw() {
        document.studio().press(Brush.FIRST, 5, 5);
        document.studio().release();
    }

    @Test
    void savesOverItsOwnFile() throws Exception {
        assertThat(document.hasFile()).isFalse();
        assertThat(document.suggestedName()).isEqualTo("Untitled.png");
        draw();
        assertThat(document.describe()).isEqualTo("Untitled, not saved: 800 \u00d7 600 pixels");
        Path file = folder.resolve("a.png");
        document.saveAs(file);
        assertThat(document.describe()).isEqualTo("a.png: 800 \u00d7 600 pixels");
        long size = Files.size(file);
        document.start(20, 10);
        assertThat(document.hasFile()).as("a new picture isn't saved over the old one").isFalse();
        document.open(file);
        assertThat(document.folder()).isEqualTo(folder.toAbsolutePath());
        document.studio().scale(10, 10);
        document.save();
        assertThat(Files.size(file)).isLessThan(size);
        assertThat(document.studio().isChanged()).isFalse();
    }

    @Test
    void aFileThatCannotBeOpenedLeavesThePictureAsItWas() throws Exception {
        draw();
        Path words = Files.writeString(folder.resolve("words.png"), "words");
        assertThatThrownBy(() -> document.open(words)).isInstanceOf(PaintException.class);
        assertThat(document.describe()).isEqualTo("Untitled, not saved: 800 \u00d7 600 pixels");
        assertThat(document.studio().canUndo()).isTrue();
    }

    @Test
    void aGifIsSavedAsAGif() throws Exception {
        Path gif = folder.resolve("cat.gif");
        ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), "gif", gif.toFile());
        document.open(gif);
        assertThat(document.hasFile()).isTrue();
        assertThat(document.suggestedName()).isEqualTo("cat.gif");
        assertThat(document.save()).isEmpty();
        assertThat(PictureFile.open(gif).image().getWidth()).isEqualTo(8);
    }

    @Test
    void saysOnceWhenAFileDoesNotKeepTheLayers() throws Exception {
        document.studio().addLayer();
        assertThat(document.suggestedName()).isEqualTo("Untitled.ora");
        assertThat(document.saveAs(folder.resolve("a.ora"))).isEmpty();
        assertThat(document.saveAs(folder.resolve("a.jpg"))).startsWith("A JPEG file has no layers").contains("ORA file");
        assertThat(document.studio().picture().layers()).as("they're still here").hasSize(2);
        assertThat(document.save()).as("it's been said").isEmpty();
        assertThat(document.saveAs(folder.resolve("a.gif"))).startsWith("A GIF file has no layers");
        document.open(folder.resolve("a.ora"));
        assertThat(document.studio().picture().layers()).hasSize(2);
        assertThat(document.saveAs(folder.resolve("a.jpg"))).as("another picture").isNotEmpty();
    }
}
