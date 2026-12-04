package example.codec

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import org.junit.jupiter.api.Assertions.assertEquals

class CodecWithRoundtripTest {
    fun encode(input: String): String = input.reversed()

    fun decode(encoded: String): String = encoded.reversed()

    @Property
    fun roundtripEncodeDecode(
        @ForAll s: String,
    ) {
        assertEquals(s, decode(encode(s)))
    }
}
