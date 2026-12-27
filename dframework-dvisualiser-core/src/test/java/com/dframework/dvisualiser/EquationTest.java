package com.dframework.dvisualiser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Equations, written the ways people write them. */
class EquationTest {

    private static final Map<String, Double> LETTERS = Map.of("a", 2.0, "b", 3.0, "c", 5.0, "m", 7.0);

    /** Each at x = 4, with a = 2, b = 3, c = 5 and m = 7. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            y = x^2                 | 16
            y = x²                  | 16
            y=2x                    | 8
            Y = 2X                  | 8
            2x                      | 8
            y = a*x^2 + b*x + c     | 49
            y = ax² + bx + c        | 49
            y = m*x + c             | 33
            y = mx+c                | 33
            y = -x^2                | -16
            y = (-x)^2              | 16
            y = 2^3^2               | 512
            y = 2^-1                | 0.5
            y = x⁻¹                 | 0.25
            y = x^10                | 1048576
            y = x¹⁰                 | 1048576
            y = 1/2x                | 2
            y = 1/(2x)              | 0.125
            y = 10 - 3 - 2          | 5
            y = 24/4/2              | 3
            y = 2(x+1)(x-1)         | 30
            y = (x+1)2              | 10
            y = x(x+1)              | 20
            y = --x                 | 4
            y = 3 × x ÷ 2 − 1       | 5
            y = [x + {1}]           | 5
            y = .5x + 1.            | 3
            y = sqrt(x)             | 2
            y = √x                  | 2
            y = sqrt x + 1          | 3
            y = abs(-x)             | 4
            y = abs -x              | 4
            y = ab                  | 6
            y = xx                  | 16
            """)
    void isWorkedOut(String written, double expected) throws Exception {
        assertThat(Equation.read(written).at(4, LETTERS)).isCloseTo(expected, within(1e-9));
    }

    @Test
    void functionsTakeWhatFollowsThemWithOrWithoutBrackets() throws Exception {
        assertThat(at("sin(2x)", 0.3)).isEqualTo(Math.sin(0.6));
        assertThat(at("sin 2x", 0.3)).isEqualTo(Math.sin(0.6));
        assertThat(at("sinx", 0.3)).isEqualTo(Math.sin(0.3));
        assertThat(at("sin x cos x", 0.3)).isEqualTo(Math.sin(0.3) * Math.cos(0.3));
        assertThat(at("sin x + 1", 0.3)).isEqualTo(Math.sin(0.3) + 1);
        assertThat(at("x sin(x)", 0.3)).isEqualTo(0.3 * Math.sin(0.3));
        assertThat(at("sin²x + cos^2(x)", 0.3)).isCloseTo(1, within(1e-12));
        assertThat(at("tan(pi x)", 0.25)).isCloseTo(1, within(1e-12));
        assertThat(at("2πx", 1)).isEqualTo(2 * Math.PI);
        assertThat(Equation.read("y = a sin(bx)").letters()).containsExactly("a", "b");
    }

    private static double at(String written, double x) throws EquationException {
        return Equation.read(written).at(x, Map.of());
    }

    @Test
    void theLettersNeedingAValueAreTheOnesThatArentXYOrNames() throws Exception {
        assertThat(Equation.read("y = a*x^2 + b*x + c").letters()).containsExactly("a", "b", "c");
        assertThat(Equation.read("y = sin(x) + pi + sqrt(x) + abs(x)").letters()).isEmpty();
        assertThat(Equation.read("  x^2 ").text()).isEqualTo("y = x^2");
    }

    @Test
    void hasNoValueWhereItsUndefined() throws Exception {
        assertThat(at("1/x", 0)).isNaN();
        assertThat(at("sqrt(x)", -1)).isNaN();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            y =              | nothing after y =
            y = x +          | missing after + at the end
            y = x + * 2      | missing between + and *
            y = * 2          | missing before *
            y = (x + 1       | no closing one
            y = x + 1)       | no opening one
            y = ()           | missing between ( and )
            y = x2           | x^2 for a power, or x*2 to multiply
            y = 2 3          | Put a sign between 2 and 3
            y = x + y        | y on its own on the left
            x = 2            | y on its own on the left
            y = x = 2        | y on its own on the left
            y = sin          | such as sin(x)
            y = sin^-1 x     | such as sin^2 x
            y = log(x)       | doesn't know log
            y = 0,5x         | Use a point
            y = 1.2.3        | isn't a number
            y = x ! 2        | can't go in an equation
            y = x^           | missing after ^ at the end
            y = x⁻           | missing after - at the end
            """)
    void saysWhatIsWrong(String written, String expected) {
        assertThatThrownBy(() -> Equation.read(written)).isInstanceOf(EquationException.class).hasMessageContaining(expected);
    }

    @Test
    void deepBracketsAreReadAndVeryLongOnesRefused() throws Exception {
        assertThat(at("(".repeat(240) + "x" + ")".repeat(240), 3)).isEqualTo(3);
        assertThatThrownBy(() -> Equation.read("x+".repeat(300) + "x")).hasMessageContaining("too long");
    }

    @Test
    void readsNumbers() throws Exception {
        assertThat(Equation.number(" -0.5 ")).isEqualTo(-0.5);
        assertThat(Equation.number("pi/2")).isEqualTo(Math.PI / 2);
        for (String not : new String[] {"", "x", "x - x", "a", "y = 2", "1/0", "two"}) {
            assertThatThrownBy(() -> Equation.number(not)).as(not).isInstanceOf(EquationException.class);
        }
    }
}
