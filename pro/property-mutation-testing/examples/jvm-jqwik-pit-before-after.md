# JVM Example: jqwik Properties & PIT Boundary Triage

## Before (Triggers `SK017-R02`, `SK017-R04`, and `SK017-R06`)

```kotlin
package example

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertTrue

object CouponPolicy {
    fun normalizeCode(code: String): String = code.trim().uppercase()
    fun qualifies(spendCents: Int): Boolean = spendCents >= 5000
}

class WeakCouponPolicyTest {
    @Provide
    fun constantSpend(): Arbitrary<Int> = Arbitraries.just(10000)

    @Property
    fun qualifiesForLargeSpend(@ForAll("constantSpend") spend: Int) {
        assertTrue(CouponPolicy.qualifies(spend))
    }
}
```

## After (Kills `ConditionalsBoundaryMutator` and Satisfies `R02` & `R04`)

```kotlin
package example

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertEquals

class StrongCouponPolicyTest {
    @Provide
    fun spendAroundBoundary(): Arbitrary<Int> = Arbitraries.integers().between(0, 10000)

    @Property
    fun normalizeCodeIsIdempotent(@ForAll raw: String) {
        val once = CouponPolicy.normalizeCode(raw)
        assertEquals(once, CouponPolicy.normalizeCode(once))
    }

    @Property
    fun qualifiesMatchesExactThreshold(@ForAll("spendAroundBoundary") spend: Int) {
        assertEquals(spend >= 5000, CouponPolicy.qualifies(spend))
    }
}
```
