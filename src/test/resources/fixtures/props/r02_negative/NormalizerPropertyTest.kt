package example.norm

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import org.junit.jupiter.api.Assertions.assertEquals

class NormalizerPropertyTest {
    fun normalize(raw: String): String = raw.trim().lowercase()

    @Property
    fun normalizeIsIdempotent(
        @ForAll s: String,
    ) {
        assertEquals(normalize(s), normalize(normalize(s)))
    }
}
