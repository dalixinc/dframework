package com.dframework.office.verba;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

/** Pictures that are damaged, and more of them than there's memory for. */
class PicturesTest {

    /** A picture whose file was cut short. How it starts is fine. */
    private static PictureData cut(String format) throws DocException {
        byte[] whole = noise(format, 200, 100);
        return PictureData.of(Arrays.copyOf(whole, whole.length / 2));
    }

    private static byte[] noise(String format, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        java.util.Random random = new java.util.Random(5);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, random.nextInt());
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            javax.imageio.ImageIO.write(image, format, out);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }

    @Test
    void aDamagedOneHasABoxThatSaysSoAndNothingElseIsHarmed() throws Exception {
        PictureData damaged = cut("png");
        assertThat(damaged.damaged()).isTrue();
        assertThat(PictureCache.once(damaged, 100, 50)).isNull();
        Editor editor = new Editor(Doc.of("before after"));
        editor.select(7, 7);
        editor.insert(damaged);
        editor.type("still typing ");
        assertThat(editor.doc().text()).isEqualTo("before \uFFFCstill typing after");

        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        PdfFile.write(editor.doc(), "x", pdf);
        try (PDDocument read = Loader.loadPDF(pdf.toByteArray())) {
            assertThat(new PDFTextStripper().getText(read)).contains("before", "still typing after", "Damaged picture");
        }
        byte[] rtf = DocFile.write(editor.doc(), DocFile.Kind.RICH, TextForm.USUAL);
        Doc again = DocFile.read(rtf, "x.rtf").doc();
        assertThat(again).isEqualTo(editor.doc());   // the file's bytes are as they were
        assertThat(Samples.picture("png").damaged()).isFalse();
        assertThat(Samples.picture("jpg").damaged()).isFalse();
    }

    /** What there is of a JPEG is shown, as browsers do. Whatever the reader makes of it, a PDF can be made. */
    @Test
    void aJpegThatWasCutShortIsShownAsFarAsItGoes() throws Exception {
        Editor editor = new Editor(Doc.empty());
        editor.insert(cut("jpg"));
        assertThat(PdfFile.write(editor.doc(), "x", new ByteArrayOutputStream()).pages()).isEqualTo(1);
    }

    @Test
    void onlyThoseNearThePageAreKeptAndAtTheSizeTheyreShown() throws Exception {
        Queue<Runnable> screen = new ConcurrentLinkedQueue<>();
        List<BufferedImage> made = new ArrayList<>();
        int[] arrived = {0};
        PictureCache<BufferedImage> cache = new PictureCache<>(image -> {
            synchronized (made) {
                made.add(image);
            }
            return image;
        }, screen::add, () -> arrived[0]++);
        // Each is small as a file, and 40 million pixels once it's whole.
        BufferedImage plain = new BufferedImage(8000, 5000, BufferedImage.TYPE_BYTE_BINARY);
        PictureData large = PictureData.of(plain);
        assertThat(large.shared().length).isLessThan(100_000);
        plain.setRGB(0, 0, -1);
        PictureData other = PictureData.of(plain);
        cache.near(Set.of(large), 1);
        assertThat(cache.at(large, 400, 250)).isNull();
        for (int i = 0; i < 600 && screen.isEmpty(); i++) {
            Thread.sleep(20);
        }
        screen.remove().run();
        assertThat(arrived[0]).isEqualTo(1);
        assertThat(cache.at(large, 400, 250).picture().getWidth()).isEqualTo(400);
        cache.near(Set.of(other), 1);
        assertThat(cache.size()).isZero();
        PictureData small = Samples.picture("png");
        cache.near(Set.of(small), 1);
        assertThat(cache.at(small, 1000, 500).picture().getWidth()).isEqualTo(small.width());   // no larger than it is
        cache.near(Set.of(small), 2);
        assertThat(cache.size()).isZero();
        assertThat(made).allMatch(image -> image.getWidth() <= 400);
    }

    @Test
    void thePagesSayWhichPicturesTheyHave() throws Exception {
        Editor editor = new Editor(Samples.pages(4));
        editor.move(Editor.Move.END, false, 0);
        PictureData own = PictureData.of(Samples.file("png", 31, 17));
        editor.insert(own);
        PageLayout layout = editor.layout();
        int last = layout.pages() - 1;
        assertThat(layout.pictures(last, last)).contains(own);
        assertThat(layout.pictures(0, 1)).doesNotContain(own);
        assertThat(new ArrayDeque<>(layout.pictures(0, last))).contains(own);
    }
}
