package com.dframework.office.answers;

import com.dframework.office.verba.CharFormat;
import com.dframework.office.verba.Doc;
import com.dframework.office.verba.DocException;
import com.dframework.office.verba.PageSetup;
import com.dframework.office.verba.ParaFormat;
import com.dframework.office.verba.Paragraph;
import com.dframework.office.verba.PictureData;
import com.dframework.office.verba.Run;
import com.dframework.office.verba.Style;
import com.dframework.office.verba.Styles;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;

/** Documents and pictures to try the screens with. */
public final class Papers {

    private Papers() {
    }

    /** A picture's file, with a speck on every pixel, as a photo has. Each number makes a different one. */
    public static byte[] photo(String format, int width, int height, int number) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(number);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, (x * 255 / width) << 16 | (y * 255 / height) << 8 | random.nextInt(64));
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, format, out);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }

    /** One whose file was cut short. It starts as a picture does. */
    public static PictureData damaged() throws DocException {
        byte[] whole = photo("png", 200, 100, 0);
        return PictureData.of(Arrays.copyOf(whole, whole.length / 2));
    }

    private static Paragraph paragraph(Run... runs) {
        return new Paragraph(Style.NORMAL, ParaFormat.USUAL, List.of(runs), CharFormat.PLAIN);
    }

    /** About a hundred pages, with a photo of two million pixels on every fourth. */
    public static Doc hundredPages() throws DocException {
        List<Paragraph> all = new ArrayList<>();
        String sentence = "The quick brown fox jumps over the lazy dog, and nobody who saw it was at all surprised. ";
        for (int i = 0; i < 540; i++) {
            if (i % 12 == 0) {
                all.add(paragraph(new Run.Text("Chapter " + (i / 12 + 1), CharFormat.PLAIN)).withStyle(Style.HEADING_1, Styles.USUAL));
            }
            if (i % 24 == 3) {
                all.add(paragraph(Run.Picture.fitted(PictureData.of(photo("jpg", 1600, 1200, i)), 400)));
            }
            all.add(paragraph(new Run.Text(sentence.repeat(3), CharFormat.PLAIN), new Run.Text("Bold words here. ", CharFormat.PLAIN.withBold(true)),
                    new Run.Text(sentence.repeat(3), CharFormat.PLAIN)));
        }
        return new Doc(PageSetup.A4, Styles.USUAL, all);
    }
}
