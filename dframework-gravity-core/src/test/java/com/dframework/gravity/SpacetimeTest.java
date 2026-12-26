package com.dframework.gravity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.offset;

import org.junit.jupiter.api.Test;

import com.dframework.gravity.GravityPlace.Part;

/** General Relativity's numbers, against the ones measured and quoted. */
class SpacetimeTest {

    @Test
    void starlightBendsAbout175SecondsOfArcAtTheSunsEdge() {
        assertThat(Spacetime.sunBendArcseconds(1)).isCloseTo(1.75, offset(0.01));
        assertThat(Spacetime.sunBendArcseconds(2)).as("twice as far, half the bend")
                .isCloseTo(Spacetime.sunBendArcseconds(1) / 2, offset(1e-12));
        assertThat(Spacetime.sunBendArcseconds(10)).isCloseTo(0.175, offset(0.001));
        assertThatThrownBy(() -> Spacetime.bend(Body.SUN, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void satelliteNavigationsClocksGainAbout45MicrosecondsADay() {
        assertThat(Spacetime.microsecondsADay(GravityPlace.SATNAV_HEIGHT)).isBetween(45.0, 46.5);
        assertThat(Spacetime.microsecondsADay(0)).isZero();
        double last = 0;
        for (double km = 100; km <= 100_000; km *= 2) {
            double gain = Spacetime.microsecondsADay(km * 1000);
            assertThat(gain).as("higher is faster, at %s km", km).isGreaterThan(last);
            last = gain;
        }
        // Never more than a clock far away gains on one at the surface.
        double farAway = Spacetime.slowAtSurface(Body.EARTH) / (1 - Spacetime.slowAtSurface(Body.EARTH))
                * Spacetime.DAY * 1e6;
        assertThat(last).isLessThan(farAway);
        assertThat(farAway).isCloseTo(60.2, offset(0.2));
        assertThatThrownBy(() -> Spacetime.fasterBy(Body.EARTH, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aClockLowerDownRunsSlower() {
        assertThat(Spacetime.slowAtSurface(Body.EARTH)).isCloseTo(6.96e-10, offset(0.02e-10));
        assertThat(Spacetime.slowAtSurface(Body.SUN)).isCloseTo(2.12e-6, offset(0.01e-6));
        assertThat(Spacetime.clockRate(Body.EARTH, Body.EARTH.radius()))
                .isLessThan(Spacetime.clockRate(Body.EARTH, 2 * Body.EARTH.radius())).isLessThan(1);
        assertThat(1 - Spacetime.clockRate(Body.SUN, Body.SUN.radius()))
                .isCloseTo(Spacetime.slowAtSurface(Body.SUN), offset(1e-15));
        assertThatThrownBy(() -> Spacetime.clockRate(Body.EARTH, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theBallReachesTheFloorAtTheSameTimeInBothLifts() {
        assertThat(Spacetime.dropTime()).isCloseTo(0.553, offset(0.001));
        assertThat(Spacetime.ballHeight(0)).isEqualTo(Spacetime.DROP_HEIGHT);
        assertThat(Spacetime.ballHeight(Spacetime.dropTime())).isCloseTo(0, offset(1e-12));
        assertThat(Spacetime.ballHeight(5)).as("then it rests on the floor").isZero();
    }

    @Test
    void theSunIs333000EarthMasses() {
        assertThat(Body.SUN.earthMasses()).isCloseTo(333_000, offset(500.0));
        assertThat(Body.EARTH.earthMasses()).isEqualTo(1);
        assertThat(Body.MOON.mass()).isEqualTo(com.dframework.escape.Planet.MOON.mass());
    }

    @Test
    void eachPartKeepsItsPlace() {
        GravityPlace place = new GravityPlace();
        assertThat(place.part()).isEqualTo(Part.EQUIVALENCE);
        place.lift(Lift.IN_ROCKET);
        place.choose(Part.CURVED_SPACETIME);
        place.body(Body.SUN);
        place.choose(Part.LIGHT_BENDING);
        place.closest(2.5);
        place.choose(Part.TIME_DILATION);
        place.height(400_000);
        place.choose(Part.EQUIVALENCE);
        assertThat(place.lift()).isEqualTo(Lift.IN_ROCKET);
        assertThat(place.body()).isEqualTo(Body.SUN);
        assertThat(place.closest()).isEqualTo(2.5);
        assertThat(place.height()).isEqualTo(400_000);
        assertThatThrownBy(() -> place.closest(0.9)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> place.closest(10.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> place.height(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> place.height(100_000_001)).isInstanceOf(IllegalArgumentException.class);
    }
}
