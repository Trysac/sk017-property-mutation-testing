#!/bin/sh
set -eu

if [ "$#" -lt 1 ] || [ "$#" -gt 2 ]; then
    echo "usage: survivors.sh <pit-mutations.xml> [threshold]" >&2
    exit 2
fi

report_file="$1"
threshold="${2:-70}"

if [ ! -f "$report_file" ]; then
    echo "error: report file not found: $report_file" >&2
    exit 2
fi

case "$threshold" in
    ''|*[!0-9]*)
        echo "error: invalid threshold: $threshold" >&2
        exit 2
        ;;
esac

if [ "$threshold" -lt 0 ] || [ "$threshold" -gt 100 ]; then
    echo "error: threshold out of range 0..100: $threshold" >&2
    exit 2
fi

if ! grep -q "<mutations" "$report_file" || ! grep -q "</mutations>" "$report_file"; then
    echo "error: corrupt or unrecognized PIT XML report: $report_file" >&2
    exit 2
fi

awk -v threshold="$threshold" -v report="$report_file" '
BEGIN {
    total = 0
    killed = 0
    findings = 0
    status = ""
    source_file = ""
    method = ""
    line_no = "1"
    mutator = ""
    desc = ""
}
/<mutation / {
    status = ""
    if (match($0, /status="[^"]+"/)) {
        status = substr($0, RSTART + 8, RLENGTH - 9)
    }
    source_file = ""
    method = ""
    line_no = "1"
    mutator = ""
    desc = ""
}
/<sourceFile>/ {
    gsub(/.*<sourceFile>|<\/sourceFile>.*/, "", $0)
    source_file = $0
}
/<mutatedMethod>/ {
    gsub(/.*<mutatedMethod>|<\/mutatedMethod>.*/, "", $0)
    method = $0
}
/<lineNumber>/ {
    gsub(/.*<lineNumber>|<\/lineNumber>.*/, "", $0)
    line_no = $0
}
/<mutator>/ {
    gsub(/.*<mutator>|<\/mutator>.*/, "", $0)
    mutator = $0
}
/<description>/ {
    gsub(/.*<description>|<\/description>.*/, "", $0)
    desc = $0
}
/<\/mutation>/ {
    total++
    if (status == "KILLED" || status == "TIMED_OUT" || status == "MEMORY_ERROR") {
        killed++
    } else if (status == "NO_COVERAGE") {
        printf "%s:%s: SK017-R08 mutant in %s has no test coverage (%s)\n", source_file, line_no, method, mutator
        findings++
    } else if (status == "SURVIVED" || status == "NON_VIABLE" || status == "RUN_ERROR") {
        combined = tolower(mutator " " method " " desc)
        if (index(combined, "equivalent") > 0 || index(combined, "hashcode") > 0 || index(combined, "tostring") > 0) {
            printf "%s:%s: SK017-R10 candidate equivalent mutant in %s requires review (%s)\n", source_file, line_no, method, desc
            findings++
        }
        low_mut = tolower(mutator)
        if (index(low_mut, "conditionalsboundary") > 0 || index(low_mut, "boundary") > 0) {
            printf "%s:%s: SK017-R06 surviving conditional boundary mutant in %s (%s)\n", source_file, line_no, method, mutator
            findings++
        } else if (index(low_mut, "return") > 0 || index(low_mut, "emptymethod") > 0) {
            printf "%s:%s: SK017-R07 surviving return value mutant in %s (%s)\n", source_file, line_no, method, mutator
            findings++
        }
    }
}
END {
    if (total == 0) {
        exit 2
    }
    score = int((killed * 100) / total)
    if (score < threshold) {
        printf "%s:1: SK017-R09 mutation score %d%% (%d/%d) is below threshold %d%%\n", report, score, killed, total, threshold
        findings++
    }
    if (findings > 0) {
        exit 1
    }
    exit 0
}
' "$report_file"
