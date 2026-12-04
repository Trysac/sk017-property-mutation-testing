package example.bad

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertTrue

class ConstantGeneratorTest {
    @Provide
    fun alwaysOne(): Arbitrary<Int> = Arbitraries.just(1)

    @Property
    fun checksPositive(
        @ForAll("alwaysOne") n: Int,
    ) {
        assertTrue(n > 0)
    }
}
