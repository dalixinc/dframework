package com.dframework.learning;

import com.dframework.core.icon.DIcons;
import com.dframework.relativity.RelativityBackground;
import java.net.URL;
import java.util.List;
import java.util.function.Supplier;

/**
 * Everything a lesson's Cartridge and its screen need to know about it.
 *
 * @param id          the Cartridge's id
 * @param name        what it's called
 * @param lesson      its subject, and its place in the series
 * @param iconId      an icon that DFramework has
 * @param description one line about it
 * @param words       its words and exercises. They name its parts, and its How it works window: {@code background title} and
 *                    {@code background command}
 * @param boards      makes its parts, in order
 * @param background  reads How it works
 */
public record LessonInfo(String id, String name, Lesson lesson, String iconId, String description, LessonFile words, Supplier<List<LessonBoard>> boards,
        Supplier<List<RelativityBackground.Section>> background) {

    public URL iconUrl() {
        return DIcons.spectrum(iconId, 32, false).orElseThrow();
    }
}
