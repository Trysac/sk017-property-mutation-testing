# Go Example: rapid Properties & go-mutesting Triage

## Before (Triggers `SK017-R01` and `SK017-R06`)

```go
package token

import "testing"

func EncodeToken(raw string) string { return "v1:" + raw }
func DecodeToken(enc string) string { return enc[3:] }

func TestEncodeExample(t *testing.T) {
	if DecodeToken(EncodeToken("abc")) != "abc" {
		t.Fatal("failed example")
	}
}
```

## After (Roundtrip Property with `rapid`)

```go
package token

import (
	"testing"
	"pgregory.net/rapid"
)

func TestRoundtripEncodeDecode(t *testing.T) {
	rapid.Check(t, func(t *rapid.T) {
		raw := rapid.String().Draw(t, "raw")
		if got := DecodeToken(EncodeToken(raw)); got != raw {
			t.Fatalf("roundtrip mismatch: got %q, want %q", got, raw)
		}
	})
}
```
