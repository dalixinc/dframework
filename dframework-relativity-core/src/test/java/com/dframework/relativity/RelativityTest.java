package com.dframework.relativity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.assertj.core.api.Assertions.withinPercentage;

import java.util.List;

import org.junit.jupiter.api.Test;

class RelativityTest {

    @Test
    void atRestNothingChanges() {
        Relativity rest = new Relativity(0);
        assertThat(rest.lorentzFactor()).isEqualTo(1.0);
        assertThat(rest.lengthRatio()).isEqualTo(1.0);
        assertThat(rest.timeRatio()).isEqualTo(1.0);
        assertThat(rest.metresPerSecond()).isZero();
    }

    @Test
    void atFourFifthsOfTheSpeedOfLightTheFactorIsFiveThirds() {
        Relativity at = new Relativity(0.8);
        assertThat(at.lorentzFactor()).isCloseTo(5.0 / 3, within(1e-12));
        assertThat(at.lengthRatio()).isCloseTo(0.6, within(1e-12));
        assertThat(at.timeRatio()).isCloseTo(0.6, within(1e-12));
        assertThat(at.metresPerSecond()).isCloseTo(239_833_966.4, within(0.01));
        assertThat(new Relativity(0.6).lorentzFactor()).isCloseTo(1.25, within(1e-12));
    }

    @Test
    void staysAccurateVeryCloseToTheSpeedOfLight() {
        double speed = 1 - 1e-12;
        double gap = 1 - speed;   // exact
        // 1 − speed² is very nearly 2 × gap; computed as 1 − speed × speed it would lose most of its digits.
        assertThat(new Relativity(speed).lorentzFactor()).isCloseTo(1 / Math.sqrt(2 * gap), withinPercentage(0.001));
        assertThat(new Relativity(Math.nextDown(1.0)).lorentzFactor()).isFinite().isGreaterThan(6e7);
    }

    @Test
    void refusesSpeedsOutsideZeroUpToOne() {
        for (double speed : new double[] {-0.1, 1, 1.5, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThatThrownBy(() -> new Relativity(speed)).as("speed " + speed).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void theCurveRunsFromRestToTheSpeedOfLightCloserNearTheEnd() {
        List<double[]> curve = Relativity.curve(101);
        assertThat(curve).hasSize(101);
        assertThat(curve.get(0)).containsExactly(0, 1);
        assertThat(curve.get(100)).containsExactly(1, 0);
        for (int i = 1; i < curve.size(); i++) {
            assertThat(curve.get(i)[0]).isGreaterThan(curve.get(i - 1)[0]);
            assertThat(curve.get(i)[1]).isLessThan(curve.get(i - 1)[1]);
        }
        double firstStep = curve.get(1)[0] - curve.get(0)[0];
        double lastStep = curve.get(100)[0] - curve.get(99)[0];
        assertThat(lastStep).isLessThan(firstStep / 50);
        assertThatThrownBy(() -> Relativity.curve(1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void readsAFractionOrAPercentage() {
        assertThat(SpeedInput.read("0.8").relativity()).hasValue(new Relativity(0.8));
        assertThat(SpeedInput.read(" .8 ").relativity()).hasValue(new Relativity(0.8));
        assertThat(SpeedInput.read("0,8").relativity()).hasValue(new Relativity(0.8));
        assertThat(SpeedInput.read("80%").relativity()).hasValue(new Relativity(0.8));
        assertThat(SpeedInput.read("99.99 %").relativity()).hasValue(new Relativity(0.9999));
        assertThat(SpeedInput.read("0").relativity()).hasValue(new Relativity(0));
        assertThat(SpeedInput.read("0.999999999").isOk()).isTrue();
    }

    @Test
    void saysWhatToTypeInsteadOfAWrongSpeed() {
        assertThat(SpeedInput.read("").problem()).isEqualTo("Type a speed, such as 0.8.");
        assertThat(SpeedInput.read(null).isOk()).isFalse();
        assertThat(SpeedInput.read("fast").problem()).isEqualTo("\"fast\" isn't a speed. Type a fraction such as 0.8, "
                + "or a percentage such as 80%.");
        assertThat(SpeedInput.read("0.8.1").isOk()).isFalse();
        assertThat(SpeedInput.read("NaN").isOk()).isFalse();
        assertThat(SpeedInput.read("Infinity").isOk()).isFalse();
        assertThat(SpeedInput.read("-0.5").problem()).isEqualTo("A speed can't be less than 0.");
        assertThat(SpeedInput.read("1").problem()).isEqualTo("Nothing with mass reaches the speed of light, so the "
                + "speed must be less than 1, or 100%.");
        assertThat(SpeedInput.read("100%").problem()).startsWith("Nothing with mass").doesNotContain("type");
        assertThat(SpeedInput.read("80").problem()).endsWith("For 80% of the speed of light, type 80%.");
    }

    @Test
    void namesEveryNumberInPlainWords() {
        Relativity at = new Relativity(0.8);
        assertThat(RelativityText.speed(at)).isEqualTo("0.8 of the speed of light: 239,833,966 metres a second");
        assertThat(RelativityText.lorentzFactor(at)).isEqualTo("Lorentz factor: 1.6667");
        assertThat(RelativityText.length(at)).isEqualTo("At rest, the rocket is 10 metres long. Moving, it measures "
                + "6.00 metres: 60.0% of its length at rest.");
        assertThat(RelativityText.time(at)).isEqualTo("While 10 seconds pass on the clock at rest, the moving clock "
                + "shows 6.00 seconds: 60.0% of the time at rest.");
        assertThat(RelativityText.mark(at)).isEqualTo("0.8: 60.0%");
        assertThat(RelativityText.clock(RelativityText.MOVING_CLOCK, 7.25)).isEqualTo("Moving clock: 7.3 seconds");
        assertThat(RelativityText.factor(70.7124)).isEqualTo("70.71");
        assertThat(RelativityText.factor(1234.5)).isEqualTo("1,234.50");
        assertThat(RelativityText.percent(0.004472)).isEqualTo("0.45%");
        assertThat(RelativityText.fraction(0.9999)).isEqualTo("0.9999");
        assertThat(RelativityText.fraction(0)).isEqualTo("0.0");
    }
}
