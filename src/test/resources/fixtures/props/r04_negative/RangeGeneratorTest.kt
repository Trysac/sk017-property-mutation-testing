package example.good

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertTrue

class RangeGeneratorTest {
    @Provide
    fun positiveInts(): Arbitrary<Int> = Arbitraries.integers().between(1, 1000)

    @Property
    fun checksPositive(
        @ForAll("positiveInts") n: Int,
    ) {
        assertTrue(n > 0)
    }
}
