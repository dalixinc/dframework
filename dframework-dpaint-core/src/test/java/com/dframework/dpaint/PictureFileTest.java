package com.dframework.dpaint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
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
            PictureFile.save(Picture.of(halves(BufferedImage.TYPE_INT_ARGB)), 0, file);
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
        assertThat(at(PictureFile.open(PictureFile.bytes(Picture.of(clear), 0, Kind.PNG)).image(), 8, 8).getAlpha()).isZero();
        assertThat(at(PictureFile.open(PictureFile.bytes(Picture.of(clear), 0, Kind.JPEG)).image(), 8, 8)).isEqualTo(Color.WHITE);
    }

    @Test
    void anAnimatedGifKeepsItsFrames() throws Exception {
        assertThat(PictureFile.open(gif(1)).picture().frames()).isEqualTo(1);
        Opened opened = PictureFile.open(gif(3));
        assertThat(opened.notice()).isEmpty();
        assertThat(opened.picture().frames()).isEqualTo(3);
        assertThat(at(opened.image(), 5, 5)).isEqualTo(Color.RED);
    }

    /** A dot that moves along, over nothing if it's see-through. */
    private static Picture moving(boolean through) {
        List<BufferedImage> frames = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            BufferedImage frame = new BufferedImage(40, 20, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = frame.createGraphics();
            if (!through) {
                g.setColor(new Color(0x123456));
                g.fillRect(0, 0, 40, 20);
            }
            g.setColor(new Color(0xFEDCBA));
            g.fillRect(8 * i, 5, 6, 6);
            g.dispose();
            frames.add(frame);
        }
        return new Picture(40, 20, List.of(new Layer("Animation", true, 100, !through, frames)), List.of(5, 10, 200, 0), 3);
    }

    @Test
    void anAnimationIsTheSameAfterItsSavedAndOpened() throws Exception {
        for (boolean through : new boolean[] {false, true}) {
            Picture picture = moving(through);
            Picture opened = PictureFile.open(PictureFile.bytes(picture, 0, Kind.GIF)).picture();
            assertThat(opened.delays()).isEqualTo(picture.delays());
            assertThat(opened.loops()).isEqualTo(3);
            for (int i = 0; i < 4; i++) {
                assertThat(Picture.pixels(opened.flat(i))).as("frame " + i + (through ? ", see-through" : ""))
                        .isEqualTo(Picture.pixels(picture.flat(i)));
            }
        }
        assertThat(PictureFile.open(PictureFile.bytes(moving(true), 2, Kind.PNG)).image().getRGB(18, 7)).isEqualTo(0xFFFEDCBA);
        assertThat(PictureFile.open(gif(2)).picture().loops()).as("it doesn't say, so once").isEqualTo(-1);
        byte[] once = PictureFile.bytes(PictureFile.open(gif(2)).picture(), 0, Kind.GIF);
        assertThat(PictureFile.open(once).picture().loops()).isEqualTo(-1);
    }

    @Test
    void aPictureWithManyColoursIsStillCloseInAGif() throws Exception {
        BufferedImage image = new BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 200; x++) {
            for (int y = 0; y < 100; y++) {
                image.setRGB(x, y, y < 5 ? 0 : 0xFF000000 | x << 16 | 2 * y << 8 | 200 - x);
            }
        }
        BufferedImage opened = PictureFile.open(PictureFile.bytes(Picture.of(image), 0, Kind.GIF)).image();
        assertThat(opened.getRGB(50, 2)).as("see-through").isZero();
        for (int x = 0; x < 200; x += 7) {
            for (int y = 5; y < 100; y += 7) {
                assertThat(at(opened, x, y).getRed()).isCloseTo(x, within(16));
                assertThat(at(opened, x, y).getGreen()).isCloseTo(2 * y, within(16));
            }
        }
    }

    @Test
    void layersAreTheSameAfterTheyAreSavedAndOpened() throws Exception {
        Studio studio = new Studio();
        studio.start(60, 40);
        studio.addLayer();
        studio.write(new Words("A", "Serif", 30, false, false), 0xC62828, 5, 2);
        studio.nameLayer(1, "Title & \"more\" <1>");
        studio.fadeLayer(1, 40);
        studio.addLayer();
        studio.showLayer(2, false);
        Path file = folder.resolve("layers.ora");
        PictureFile.save(studio.picture(), 0, file);
        Opened opened = PictureFile.open(file);
        assertThat(opened.notice()).isEmpty();
        List<Layer> was = studio.picture().layers();
        List<Layer> now = opened.picture().layers();
        assertThat(now).hasSize(3);
        for (int i = 0; i < 3; i++) {
            assertThat(now.get(i).name()).isEqualTo(was.get(i).name());
            assertThat(now.get(i).opacity()).isEqualTo(was.get(i).opacity());
            assertThat(now.get(i).visible()).isEqualTo(was.get(i).visible());
            assertThat(now.get(i).paper()).isEqualTo(was.get(i).paper());
            assertThat(Picture.pixels(now.get(i).picture(0))).isEqualTo(Picture.pixels(was.get(i).picture(0)));
        }
        byte[] data = Files.readAllBytes(file);
        assertThatThrownBy(() -> PictureFile.open(Arrays.copyOf(data, data.length / 3))).isInstanceOf(PaintException.class)
                .hasMessageContaining("ORA file is damaged");
    }

    @Test
    void anotherProgramsOraCanHaveGroupsAndSmallLayers() throws Exception {
        ByteArrayOutputStream dot = new ByteArrayOutputStream();
        ImageIO.write(halves(BufferedImage.TYPE_INT_RGB).getSubimage(0, 0, 4, 4), "png", dot);
        byte[] ora = ora("""
                <image w="20" h="10"><stack>
                <stack x="5" y="1" opacity="0.5" name="group"><layer src="a.png" x="2" y="3" name="in it"/></stack>
                <layer src="a.png" composite-op="svg:multiply" name="low"/></stack></image>""", dot.toByteArray());
        Opened opened = PictureFile.open(ora);
        assertThat(opened.notice()).contains("mixed in ways");
        assertThat(opened.picture().layers()).extracting(Layer::name).containsExactly("low", "in it");
        assertThat(opened.picture().layers().get(1).opacity()).isEqualTo(50);
        assertThat(opened.picture().layers().get(1).picture(0).getRGB(7, 4)).isEqualTo(0xFFFF0000);
        assertThat(opened.picture().layers().get(1).picture(0).getRGB(6, 4)).isZero();
        assertThatThrownBy(() -> PictureFile.open(ora("<!DOCTYPE image [<!ENTITY x SYSTEM \"file:///etc/passwd\">]>"
                + "<image w=\"1\" h=\"1\"><stack><layer src=\"a.png\" name=\"&x;\"/></stack></image>", dot.toByteArray())))
                .as("nothing outside the file is read").isInstanceOf(PaintException.class).hasMessageContaining("damaged");
        assertThatThrownBy(() -> PictureFile.open(ora("<image w=\"99999\" h=\"1\"/>", dot.toByteArray())))
                .hasMessageContaining("too large");
    }

    private static byte[] ora(String list, byte[] picture) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            byte[] type = "image/openraster".getBytes(StandardCharsets.US_ASCII);
            ZipEntry first = new ZipEntry("mimetype");
            first.setMethod(ZipEntry.STORED);
            first.setSize(type.length);
            CRC32 sum = new CRC32();
            sum.update(type);
            first.setCrc(sum.getValue());
            zip.putNextEntry(first);
            zip.write(type);
            zip.putNextEntry(new ZipEntry("a.png"));
            zip.write(picture);
            zip.putNextEntry(new ZipEntry("stack.xml"));
            zip.write(list.getBytes(StandardCharsets.UTF_8));
        }
        return bytes.toByteArray();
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
        byte[] jpeg = PictureFile.bytes(Picture.of(halves(BufferedImage.TYPE_INT_RGB)), 0, Kind.JPEG);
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
                .hasMessage("It isn't a PNG, JPEG, GIF or ORA picture.");
        for (Kind kind : Kind.values()) {
            byte[] whole = PictureFile.bytes(Picture.of(halves(BufferedImage.TYPE_INT_RGB)), 0, kind);
            assertThatThrownBy(() -> PictureFile.open(Arrays.copyOf(whole, kind == Kind.ORA ? 70 : 30))).as(kind.label())
                    .isInstanceOf(PaintException.class).hasMessageContaining("damaged");
        }
        byte[] huge = PictureFile.bytes(Picture.of(halves(BufferedImage.TYPE_INT_RGB)), 0, Kind.PNG);
        huge[17] = 100;   // its width, in its header: 6.5 million
        assertThatThrownBy(() -> PictureFile.open(huge)).isInstanceOf(PaintException.class);
    }

    @Test
    void saysWhyAFileCannotBeSaved() throws Exception {
        BufferedImage image = halves(BufferedImage.TYPE_INT_ARGB);
        assertThatThrownBy(() -> PictureFile.save(Picture.of(image), 0, folder.resolve("a.bmp")))
                .hasMessageContaining(".png, .jpg, .gif or .ora");
        assertThatThrownBy(() -> PictureFile.save(Picture.of(image), 0, folder.resolve("none/a.png")))
                .isInstanceOf(PaintException.class)
                .hasMessageContaining("folder isn't there");
        Path taken = Files.createDirectories(folder.resolve("folder.png/inside"));
        assertThatThrownBy(() -> PictureFile.save(Picture.of(image), 0, taken.getParent())).isInstanceOf(PaintException.class);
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
