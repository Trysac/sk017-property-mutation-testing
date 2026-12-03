# .NET Example: FsCheck Properties & Stryker.NET Triage

## Before (Triggers `SK017-R03` and `SK017-R05`)

```csharp
using System.Linq;
using FsCheck;
using Xunit;

public static class OrderSorter
{
    public static int[] SortPrices(int[] prices) => prices.OrderBy(p => p).ToArray();
}

public class WeakOrderSorterTests
{
    [Fact]
    public void TrivialSortProperty()
    {
        Prop.ForAll<int[]>(xs =>
        {
            Assert.True(true);
        }).QuickCheckThrowOnFailure();
    }
}
```

## After (Verifies Both Ordering and Permutation Length)

```csharp
using System.Linq;
using FsCheck;
using Xunit;

public class StrongOrderSorterTests
{
    [Fact]
    public void SortOrdersAndPreservesLength()
    {
        Prop.ForAll<int[]>(xs =>
        {
            var sorted = OrderSorter.SortPrices(xs);
            Assert.Equal(xs.Length, sorted.Length);
            Assert.True(sorted.Zip(sorted.Skip(1), (a, b) => a <= b).All(ok => ok));
        }).QuickCheckThrowOnFailure();
    }
}
```
