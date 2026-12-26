package com.dframework.spring;

/** Every word Spring and Spring Boot's screens show, so Swing, JavaFX and DFramework Web say the same. */
public final class SpringText {

    public static final String INTRO = "Spring makes and wires an application's objects, Spring Boot starts and "
            + "packages it, and Spring Cloud Data Flow runs Spring Boot apps as streams and tasks. Choose a part, "
            + "then step through its picture.";

    /** What the row of parts is called. */
    public static final String PARTS_LABEL = "Part";

    public static final String PARTS_HELP = "Each part keeps its step, so you can move between them and come back "
            + "to where you were.";

    public static final String BACK = "Back";

    public static final String NEXT = "Next";

    public static final String START_AGAIN = "Start again";

    public static final String START_AGAIN_HELP = "Back to this part's first step";

    /** Before the line of code on a step. */
    public static final String IN_CODE = "In code";

    /** Under the picture, before what the dot carries. */
    public static final String MOVING = "Moving now";

    private SpringText() {
    }

    /** A part's button: its number and title, such as "1. Spring". */
    public static String partButton(int index, SpringTour.Part part) {
        return (index + 1) + ". " + part.title();
    }

    /** Such as "Step 4 of 10: A request arrives". */
    public static String stepHeading(SpringPlace place) {
        return "Step " + (place.stepIndex() + 1) + " of " + place.part().steps().size() + ": " + place.step().title();
    }

    /** Under the picture: what the dot carries, or empty. */
    public static String moving(SpringTour.Step step) {
        return step.move().map(m -> MOVING + ": " + m.what()).orElse("");
    }

    /** What the picture shows, for a screen reader. */
    public static String pictureLabel(SpringPlace place) {
        return place.part().title() + ". " + stepHeading(place) + ". " + moving(place.step());
    }
}
