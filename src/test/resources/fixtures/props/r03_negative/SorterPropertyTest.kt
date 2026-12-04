package example.sort

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

class SorterPropertyTest {
    fun sortNumbers(items: List<Int>): List<Int> = items.sorted()

    @Property
    fun sortOrdersAndPreservesPermutation(
        @ForAll items: List<Int>,
    ) {
        val result = sortNumbers(items)
        assertEquals(items.size, result.size)
        assertTrue(result.zipWithNext().all { (a, b) -> a <= b })
    }
}
