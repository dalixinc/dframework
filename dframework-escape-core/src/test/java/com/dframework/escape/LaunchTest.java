package com.dframework.escape;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;

class LaunchTest {

    @Test
    void escapeVelocityFromEachPlanet() {
        // About 11.2 kilometres a second from Earth, as the brief says; the Moon's and Mars's from NASA's fact sheets.
        assertThat(Planet.EARTH.escapeVelocity()).isCloseTo(11_186, within(5.0));
        assertThat(Planet.MOON.escapeVelocity()).isCloseTo(2_380, within(5.0));
        assertThat(Planet.MARS.escapeVelocity()).isCloseTo(5_027, within(5.0));
        assertThat(Planet.MOON.escapeVelocity()).isLessThan(Planet.MARS.escapeVelocity())
                .isLessThan(Planet.EARTH.escapeVelocity());
    }

    @Test
    void belowAtOrAbove() {
        double escape = Planet.EARTH.escapeVelocity();
        assertThat(new Launch(Planet.EARTH, 8_000).verdict()).isEqualTo(Launch.Verdict.BELOW);
        assertThat(new Launch(Planet.EARTH, escape).verdict()).isEqualTo(Launch.Verdict.AT);
        assertThat(new Launch(Planet.EARTH, escape + 4).verdict()).isEqualTo(Launch.Verdict.AT);
        assertThat(new Launch(Planet.EARTH, escape - 4).verdict()).isEqualTo(Launch.Verdict.AT);
        assertThat(new Launch(Planet.EARTH, 15_000).verdict()).isEqualTo(Launch.Verdict.ABOVE);
        // The same speed escapes the Moon, but not Earth.
        assertThat(new Launch(Planet.MOON, 3_000).escapes()).isTrue();
        assertThat(new Launch(Planet.EARTH, 3_000).escapes()).isFalse();
        // The escape velocity as the screen shows it, typed back in, is at escape velocity.
        double shown = Double.parseDouble(EscapeText.kilometresPerSecond(escape)) * 1000;
        assertThat(new Launch(Planet.EARTH, shown).verdict()).isEqualTo(Launch.Verdict.AT);
    }

    @Test
    void theHighestPointIsWhereItsSpeedRunsOut() {
        Launch launch = new Launch(Planet.EARTH, 8_000);
        Planet earth = Planet.EARTH;
        double r = earth.radius();
        double top = r + launch.highestPoint();
        // Energy: ½v² − GM/r at the surface is −GM/(r + highest) at the top, where it stops.
        assertThat(0.5 * 8_000 * 8_000 - earth.gm() / r).isCloseTo(-earth.gm() / top, within(1e-3));
        assertThat(launch.heightAt(launch.timeToTop())).isCloseTo(launch.highestPoint(), within(1.0));
        assertThat(launch.heightAt(launch.timeToLand())).isZero();
        assertThat(launch.heightAt(launch.timeToLand() + 100)).isZero();
        // It's the same either side of the top: up and down take as long.
        double t = launch.timeToTop();
        assertThat(launch.heightAt(t - 600)).isCloseTo(launch.heightAt(t + 600), within(1.0));
    }

    @Test
    void aSlowRocketFollowsTheSchoolFormula() {
        // At 100 metres a second gravity hardly changes on the way: height = speed × time − ½ × g × time².
        Launch slow = new Launch(Planet.EARTH, 100);
        double g = Planet.EARTH.gm() / Math.pow(Planet.EARTH.radius(), 2);
        for (double t : new double[] {1, 5, 10}) {
            assertThat(slow.heightAt(t)).isCloseTo(100 * t - 0.5 * g * t * t, within(0.05));
        }
        assertThat(slow.timeToLand()).isCloseTo(2 * 100 / g, within(0.01));
    }

    @Test
    void atOrAboveEscapeVelocityItKeepsGoingAway() {
        for (double speed : new double[] {Planet.EARTH.escapeVelocity(), 15_000, 40_000}) {
            Launch launch = new Launch(Planet.EARTH, speed);
            assertThat(launch.escapes()).isTrue();
            assertThat(launch.highestPoint()).isInfinite();
            double before = -1;
            for (double t = 0; t < 1e7; t += 50_000) {
                double h = launch.heightAt(t);
                assertThat(h).as("height at %s seconds", t).isGreaterThan(before);
                before = h;
            }
        }
        // Above escape velocity it keeps √(speed² − escape velocity²) far away.
        Launch fast = new Launch(Planet.EARTH, 15_000);
        double far = fast.heightAt(1e9);
        double later = fast.heightAt(1e9 + 1000);
        assertThat((later - far) / 1000).isCloseTo(fast.speedFarAway(), within(5.0));
        assertThat(fast.speedFarAway()).isCloseTo(Math.sqrt(15_000.0 * 15_000 - Math.pow(Planet.EARTH.escapeVelocity(), 2)),
                within(0.01));
    }

    @Test
    void theStartIsTheSpeedChosen() {
        // Just after the engines stop, it's rising at the speed chosen, whichever kind of path it's on.
        for (double speed : new double[] {3_000, 8_000, 11_186, 20_000}) {
            Launch launch = new Launch(Planet.EARTH, speed);
            assertThat(launch.heightAt(0.01) / 0.01).as("at %s", speed).isCloseTo(speed, within(1.0));
            assertThat(launch.heightAt(0)).isZero();
        }
    }

    @Test
    void theCurvesCoverTheGraph() {
        Launch below = new Launch(Planet.MARS, 4_000);
        List<double[]> curve = below.curve(50);
        assertThat(curve).hasSize(50);
        assertThat(curve.getFirst()[0]).isZero();
        assertThat(curve.getLast()[0]).isCloseTo(below.timeToLand(), within(1e-6));
        assertThat(curve.getLast()[1]).isZero();

        Launch above = new Launch(Planet.EARTH, 12_000);
        List<double[]> escape = above.escapeCurve(50);
        assertThat(escape.getLast()[1]).isCloseTo(Launch.GRAPH_RADII * Planet.EARTH.radius(), within(1.0));
        assertThat(new Launch(Planet.EARTH, 0).graphSeconds()).isEqualTo(60);
    }

    @Test
    void aLaunchNeedsAPlanetAndASpeedInRange() {
        assertThatThrownBy(() -> new Launch(null, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Launch(Planet.EARTH, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Launch(Planet.EARTH, Launch.MAX_SPEED + 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Launch(Planet.EARTH, Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        assertThat(new Launch(Planet.EARTH, 0).heightAt(10)).isZero();
    }
}
