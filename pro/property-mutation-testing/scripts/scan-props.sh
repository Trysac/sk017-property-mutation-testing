#!/bin/sh
set -eu

if [ "$#" -ne 1 ]; then
    echo "usage: scan-props.sh <source-file-or-dir>" >&2
    exit 2
fi

target="$1"
if [ ! -e "$target" ]; then
    echo "error: path not found: $target" >&2
    exit 2
fi

findings=0

for file in $(find "$target" -type f \( -name "*.kt" -o -name "*.java" -o -name "*.go" -o -name "*.cs" \) | sort); do
    if grep -qE "fun encode|func Encode" "$file" && grep -qE "fun decode|func Decode" "$file"; then
        if ! grep -qE "@Property|rapid\.Check|Prop\.ForAll" "$file"; then
            line_no=$(grep -nE "fun encode|func Encode" "$file" | head -n 1 | cut -d: -f1)
            echo "$file:$line_no: SK017-R01 encode/decode pair without roundtrip property test"
            findings=$((findings + 1))
        fi
    fi
    if grep -qE "fun normalize|func Normalize" "$file"; then
        if ! grep -qE "@Property|rapid\.Check|Prop\.ForAll" "$file"; then
            line_no=$(grep -nE "fun normalize|func Normalize" "$file" | head -n 1 | cut -d: -f1)
            echo "$file:$line_no: SK017-R02 normalization function without idempotence property test"
            findings=$((findings + 1))
        fi
    fi
    if grep -qE "Arbitraries\.just\(|Gen\.Constant\(|rapid\.Just\(" "$file"; then
        line_no=$(grep -nE "Arbitraries\.just\(|Gen\.Constant\(|rapid\.Just\(" "$file" | head -n 1 | cut -d: -f1)
        echo "$file:$line_no: SK017-R04 property test with constant generator"
        findings=$((findings + 1))
    fi
    if grep -qE "assertTrue\(true\)|Assert\.True\(true\)" "$file"; then
        line_no=$(grep -nE "assertTrue\(true\)|Assert\.True\(true\)" "$file" | head -n 1 | cut -d: -f1)
        echo "$file:$line_no: SK017-R05 trivial property test assertion"
        findings=$((findings + 1))
    fi
done

if [ "$findings" -gt 0 ]; then
    exit 1
fi
exit 0
