package com.dframework.office.verba;

/** A piece of a paragraph that's all formatted alike: some text, or a picture. */
public sealed interface Run {

    /** Where a picture is, in a document's {@link Doc#text}. */
    char PICTURE = '\uFFFC';
    /** A line that ends without ending the paragraph. */
    char LINE = '\u000B';

    CharFormat format();

    /** How much room it takes in the text. A picture is one character. */
    int length();

    Run withFormat(CharFormat now);

    record Text(String text, CharFormat format) implements Run {

        @Override
        public int length() {
            return text.length();
        }

        @Override
        public Text withFormat(CharFormat now) {
            return new Text(text, now);
        }
    }

    /**
     * @param width  how wide it's drawn, in points
     * @param height how high
     */
    record Picture(PictureData data, double width, double height, CharFormat format) implements Run {

        /** The smallest a picture can be drawn. */
        public static final double LEAST = 4;

        public Picture {
            width = ParaFormat.points(width, LEAST, ParaFormat.MOST);
            height = ParaFormat.points(height, LEAST, ParaFormat.MOST);
        }

        /** At its own size, 96 pixels to the inch, or as large as fits in this. */
        public static Picture fitted(PictureData data, double most) {
            double width = data.width() * 0.75;
            return new Picture(data, width, data.height() * 0.75, CharFormat.PLAIN).wide(Math.min(width, most));
        }

        /** This wide, and the same shape. */
        public Picture wide(double now) {
            double ratio = (double) data.height() / data.width();
            double fits = Math.max(LEAST, Math.min(now, Math.min(ParaFormat.MOST, ParaFormat.MOST / ratio)));
            return new Picture(data, fits, fits * ratio, format);
        }

        @Override
        public int length() {
            return 1;
        }

        @Override
        public Picture withFormat(CharFormat now) {
            return new Picture(data, width, height, now);
        }
    }
}
