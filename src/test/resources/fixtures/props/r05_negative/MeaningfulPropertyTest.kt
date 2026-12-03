package example.meaningful

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import org.junit.jupiter.api.Assertions.assertEquals

class MeaningfulPropertyTest {
    @Property
    fun additionIsCommutative(
        @ForAll a: Int,
        @ForAll b: Int,
    ) {
        assertEquals(a + b, b + a)
    }
}
