package com.dframework.orbits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.dframework.escape.Planet;
import com.dframework.orbits.Orbit.Kind;

/** The physics: the two speeds, which path a speed gives, and where the rocket is when. */
class OrbitTest {

    private static Orbit earth(double heightKm, double speed) {
        return new Orbit(Planet.EARTH, heightKm * 1000, speed);
    }

    @Test
    void fromLowEarthOrbitTheSpeedsAreAbout7Point8And11() {
        Orbit low = earth(200, 0);
        assertThat(low.circularSpeed()).isCloseTo(7_788, within(5.0));
        assertThat(low.escapeVelocity()).isCloseTo(11_015, within(5.0));
        assertThat(low.circularPeriod() / 60).as("about an hour and a half").isCloseTo(88.3, within(0.5));
        // From the surface, escape velocity is the 11.2 kilometres a second often quoted.
        assertThat(earth(0, 0).escapeVelocity()).isCloseTo(Planet.EARTH.escapeVelocity(), within(1e-6));
    }

    @Test
    void escapeVelocityIsTheSquareRootOf2TimesTheCircularOrbitalSpeed() {
        for (Planet planet : Planet.values()) {
            for (double height : new double[] {0, 400_000, 35_786_000}) {
                Orbit orbit = new Orbit(planet, height, 0);
                assertThat(orbit.escapeVelocity() / orbit.circularSpeed()).isCloseTo(Math.sqrt(2), within(1e-12));
            }
        }
    }

    @Test
    void eachSpeedGivesItsPath() {
        Orbit at400 = earth(400, 0);
        double circular = at400.circularSpeed();
        double escape = at400.escapeVelocity();
        assertThat(at400.withSpeed(7_000).kind()).isEqualTo(Kind.FALLS_BACK);
        assertThat(at400.withSpeed(circular).kind()).isEqualTo(Kind.CIRCLE);
        assertThat(at400.withSpeed(circular + 4).kind()).as("as shown, to 10 metres a second").isEqualTo(Kind.CIRCLE);
        assertThat(at400.withSpeed(9_000).kind()).isEqualTo(Kind.ELLIPSE);
        assertThat(at400.withSpeed(escape).kind()).isEqualTo(Kind.PARABOLA);
        assertThat(at400.withSpeed(12_000).kind()).isEqualTo(Kind.HYPERBOLA);
        assertThat(at400.withSpeed(0).kind()).isEqualTo(Kind.FALLS_BACK);
        // High up, a little slow misses the ground: a smaller ellipse.
        Orbit high = earth(35_786, 2_900);
        assertThat(high.kind()).isEqualTo(Kind.LOW_ELLIPSE);
        assertThat(high.lowestPoint()).isBetween(0.0, 35_786_000.0);
        assertThat(Kind.LOW_ELLIPSE.goesRound()).isTrue();
        assertThat(Kind.PARABOLA.leaves()).isTrue();
    }

    @Test
    void geostationaryOrbitTakesADay() {
        Orbit geostationary = earth(35_786, 0);
        Orbit circle = geostationary.withSpeed(geostationary.circularSpeed());
        assertThat(circle.period() / 3600).as("a sidereal day").isCloseTo(23.93, within(0.02));
        assertThat(circle.circularSpeed()).isCloseTo(3_075, within(2.0));
    }

    @Test
    void aCircleStaysAtTheSameHeight() {
        Orbit circle = earth(400, earth(400, 0).circularSpeed());
        for (double t = 0; t < circle.period(); t += 300) {
            assertThat(circle.heightAt(t)).isEqualTo(400_000);
        }
        List<double[]> path = circle.path(50, 0);
        for (double[] p : path) {
            assertThat(Math.hypot(p[0], p[1])).isCloseTo(circle.distance(), within(1e-3));
        }
    }

    @Test
    void anEllipseClimbsToTheFarSideAndComesBack() {
        Orbit ellipse = earth(400, 9_000);
        double far = ellipse.highestPoint();
        assertThat(far).isGreaterThan(400_000);
        assertThat(ellipse.heightAt(ellipse.period() / 2)).isCloseTo(far, within(1.0));
        assertThat(ellipse.heightAt(ellipse.period())).isCloseTo(400_000, within(1.0));
        // Energy: speed at the far side × its distance = speed at the start × the start's distance.
        double[] top = ellipse.position(Math.PI);
        assertThat(top[1]).as("straight below the centre").isLessThan(0);
        assertThat(Math.abs(top[0])).isLessThan(1e-3);
        assertThat(-top[1] - Planet.EARTH.radius()).isCloseTo(far, within(1e-3));
    }

    @Test
    void aSlowerRocketFallsAndLandsRoundThePlanet() {
        Orbit falls = earth(400, 7_000);
        assertThat(falls.timeToLand()).isBetween(60.0, falls.circularPeriod() / 2);
        assertThat(falls.landingAngle()).isBetween(1.0, 180.0);
        assertThat(falls.heightAt(falls.timeToLand() / 2)).isBetween(0.0, 400_000.0);
        assertThat(falls.heightAt(falls.timeToLand() + 10)).isZero();
        double[] landed = falls.path(100, 0).getLast();
        assertThat(Math.hypot(landed[0], landed[1])).isCloseTo(Planet.EARTH.radius(), within(1.0));
        assertThat(landed[0]).as("forward, to the right").isPositive();

        // Slower lands sooner and nearer.
        Orbit slower = earth(400, 5_000);
        assertThat(slower.timeToLand()).isLessThan(falls.timeToLand());
        assertThat(slower.landingAngle()).isLessThan(falls.landingAngle());
    }

    @Test
    void withNoSidewaysSpeedItFallsStraightDown() {
        Orbit drop = earth(400, 0);
        assertThat(drop.kind()).isEqualTo(Kind.FALLS_BACK);
        assertThat(drop.landingAngle()).isZero();
        // From 400 kilometres, falling straight down takes about 5 minutes without air.
        assertThat(drop.timeToLand()).isCloseTo(Math.sqrt(2 * 400_000 / 9.0), within(20.0));
        assertThat(earth(0, 0).timeToLand()).isZero();
        assertThat(earth(0, 0).heightAt(10)).isZero();
    }

    @Test
    void leavingKeepsGoingAway() {
        for (double speed : new double[] {earth(400, 0).escapeVelocity(), 12_000, 30_000}) {
            Orbit leaves = earth(400, speed);
            double before = 0;
            for (double t = 0; t <= leaves.graphSeconds(); t += leaves.graphSeconds() / 20) {
                double h = leaves.heightAt(t);
                assertThat(h).isGreaterThanOrEqualTo(before);
                before = h;
            }
            assertThat(leaves.highestPoint()).isInfinite();
            List<double[]> path = leaves.path(40, 3 * leaves.distance());
            double[] end = path.getLast();
            assertThat(Math.hypot(end[0], end[1])).isCloseTo(3 * leaves.distance(), within(10.0));
        }
        assertThat(earth(400, 12_000).speedFarAway()).isCloseTo(Math.sqrt(12_000.0 * 12_000 - 10_850.7 * 10_850.7),
                within(2.0));
    }

    @Test
    void theEscapeCurveIsAtEscapeVelocity() {
        Orbit orbit = earth(400, 7_000);
        Orbit parabola = orbit.withSpeed(orbit.escapeVelocity());
        List<double[]> curve = orbit.escapeCurve(20);
        for (double[] p : curve) {
            assertThat(p[1]).isCloseTo(parabola.heightAt(p[0]), within(1e-6));
        }
        assertThat(orbit.curve(20)).hasSize(20);
    }

    @Test
    void refusesWhatItCantDraw() {
        assertThatThrownBy(() -> new Orbit(null, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> earth(-1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> earth(100_001, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> earth(0, 100_001)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> earth(0, Double.NaN)).isInstanceOf(IllegalArgumentException.class);
    }
}
