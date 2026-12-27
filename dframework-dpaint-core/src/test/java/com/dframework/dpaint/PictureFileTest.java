package com.dframework.dpaint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.dpaint.PictureFile.Kind;
import com.dframework.dpaint.PictureFile.Opened;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Opening and saving. */
class PictureFileTest {

    @TempDir
    Path folder;

    /** Red on the left and blue on the right. */
    private static BufferedImage halves(int type) {
        BufferedImage image = new BufferedImage(40, 20, type);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 20, 20);
        g.setColor(Color.BLUE);
        g.fillRect(20, 0, 20, 20);
        g.dispose();
        return image;
    }

    private static byte[] gif(int frames) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(out);
            writer.prepareWriteSequence(null);
            for (int i = 0; i < frames; i++) {
                BufferedImage frame = halves(BufferedImage.TYPE_INT_RGB);
                writer.writeToSequence(new IIOImage(frame, null,
                        writer.getDefaultImageMetadata(new ImageTypeSpecifier(frame), null)), null);
            }
            writer.endWriteSequence();
        }
        writer.dispose();
        return bytes.toByteArray();
    }

    private static Color at(BufferedImage image, int x, int y) {
        return new Color(image.getRGB(x, y), true);
    }

    @Test
    void savesAndOpensPngAndJpeg() throws Exception {
        for (String name : new String[] {"a.png", "b.jpg", "c.JPEG"}) {
            Path file = folder.resolve(name);
            PictureFile.save(halves(BufferedImage.TYPE_INT_ARGB), file);
            Opened opened = PictureFile.open(file);
            assertThat(opened.image().getWidth()).isEqualTo(40);
            assertThat(opened.notice()).isEmpty();
            assertThat(at(opened.image(), 5, 10).getRed()).as(name).isGreaterThan(240);
            assertThat(at(opened.image(), 35, 10).getBlue()).as(name).isGreaterThan(240);
        }
        assertThat(PictureFile.open(folder.resolve("a.png")).image().getRGB(0, 0)).isEqualTo(0xFFFF0000);
        try (var files = Files.list(folder)) {
            assertThat(files.map(file -> file.getFileName().toString())).as("nothing left over")
                    .containsExactlyInAnyOrder("a.png", "b.jpg", "c.JPEG");
        }
    }

    @Test
    void seeThroughPartsStayInAPngAndAreWhiteInAJpeg() throws Exception {
        BufferedImage clear = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        assertThat(at(PictureFile.open(PictureFile.bytes(clear, Kind.PNG)).image(), 8, 8).getAlpha()).isZero();
        assertThat(at(PictureFile.open(PictureFile.bytes(clear, Kind.JPEG)).image(), 8, 8)).isEqualTo(Color.WHITE);
    }

    @Test
    void anAnimatedGifOpensItsFirstFrameAndSaysSo() throws Exception {
        assertThat(PictureFile.open(gif(1)).notice()).isEmpty();
        Opened opened = PictureFile.open(gif(3));
        assertThat(opened.notice()).isEqualTo(PictureFile.FIRST_FRAME);
        assertThat(at(opened.image(), 5, 5)).isEqualTo(Color.RED);
    }

    @Test
    void aFrameSmallerThanItsGifIsPutInItsPlace() throws Exception {
        byte[] data = gif(1);
        data[6] = 60;   // the GIF's own width and height
        data[8] = 50;
        int frame = 0;
        for (int i = 13; data[i] != 0x2C || data[i + 5] != 40; i++) {
            frame = i + 1;
        }
        data[frame + 1] = 10;   // where the frame is in it
        data[frame + 3] = 20;
        BufferedImage opened = PictureFile.open(data).image();
        assertThat(opened.getWidth()).isEqualTo(60);
        assertThat(opened.getHeight()).isEqualTo(50);
        assertThat(at(opened, 12, 22)).isEqualTo(Color.RED);
        assertThat(at(opened, 5, 5).getAlpha()).isZero();
    }

    @Test
    void aPhotoOnItsSideIsTurnedUpright() throws Exception {
        byte[] jpeg = PictureFile.bytes(halves(BufferedImage.TYPE_INT_RGB), Kind.JPEG);
        byte[] note = {(byte) 0xFF, (byte) 0xE1, 0, 34, 'E', 'x', 'i', 'f', 0, 0, 'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1,
            1, 0x12, 0, 3, 0, 0, 0, 1, 0, 6, 0, 0, 0, 0, 0, 0};
        ByteArrayOutputStream photo = new ByteArrayOutputStream();
        photo.write(jpeg, 0, 2);
        photo.write(note);
        photo.write(jpeg, 2, jpeg.length - 2);
        BufferedImage opened = PictureFile.open(photo.toByteArray()).image();
        assertThat(opened.getWidth()).isEqualTo(20);
        assertThat(at(opened, 10, 5).getRed()).as("the left is the top").isGreaterThan(240);
        assertThat(at(opened, 10, 35).getBlue()).isGreaterThan(240);
    }

    @Test
    void saysWhyAFileCannotBeOpened() throws Exception {
        assertThatThrownBy(() -> PictureFile.open(folder.resolve("none.png"))).isInstanceOf(PaintException.class)
                .hasMessage("There's no such file.");
        assertThatThrownBy(() -> PictureFile.open(folder)).hasMessageContaining("folder");
        assertThatThrownBy(() -> PictureFile.open(new byte[0])).hasMessage("The file is empty.");
        assertThatThrownBy(() -> PictureFile.open("words".getBytes(StandardCharsets.UTF_8)))
                .hasMessage("It isn't a PNG, JPEG or GIF picture.");
        for (Kind kind : Kind.values()) {
            byte[] whole = PictureFile.bytes(halves(BufferedImage.TYPE_INT_RGB), kind);
            assertThatThrownBy(() -> PictureFile.open(Arrays.copyOf(whole, 30))).as(kind.label())
                    .isInstanceOf(PaintException.class).hasMessageContaining("damaged");
        }
        byte[] huge = PictureFile.bytes(halves(BufferedImage.TYPE_INT_RGB), Kind.PNG);
        huge[17] = 100;   // its width, in its header: 6.5 million
        assertThatThrownBy(() -> PictureFile.open(huge)).isInstanceOf(PaintException.class);
    }

    @Test
    void saysWhyAFileCannotBeSaved() throws Exception {
        BufferedImage image = halves(BufferedImage.TYPE_INT_ARGB);
        assertThatThrownBy(() -> PictureFile.save(image, folder.resolve("a.gif"))).hasMessageContaining(".png or .jpg");
        assertThatThrownBy(() -> PictureFile.save(image, folder.resolve("none/a.png"))).isInstanceOf(PaintException.class)
                .hasMessageContaining("folder isn't there");
        Path taken = Files.createDirectories(folder.resolve("folder.png/inside"));
        assertThatThrownBy(() -> PictureFile.save(image, taken.getParent())).isInstanceOf(PaintException.class);
        assertThat(taken).exists();
    }

    @Test
    void namesAFileForItsKind() {
        assertThat(PictureFile.named("cat.gif", Kind.PNG)).isEqualTo("cat.png");
        assertThat(PictureFile.named("cat.jpeg", Kind.JPEG)).isEqualTo("cat.jpeg");
        assertThat(PictureFile.named("cat.png", Kind.JPEG)).isEqualTo("cat.jpg");
        assertThat(PictureFile.named("v1.2", Kind.PNG)).isEqualTo("v1.2.png");
        assertThat(Kind.of("cat")).isNull();
    }
}
