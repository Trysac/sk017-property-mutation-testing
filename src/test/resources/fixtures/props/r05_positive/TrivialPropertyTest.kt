package example.trivial

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import org.junit.jupiter.api.Assertions.assertTrue

class TrivialPropertyTest {
    @Property
    fun tautology(
        @ForAll x: Int,
    ) {
        assertTrue(true)
    }
}
