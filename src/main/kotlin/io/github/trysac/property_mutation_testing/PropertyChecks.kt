package io.github.trysac.property_mutation_testing

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.name

/** Heuristics that look for property tests of a function inside a test corpus. */
internal object PropertyChecks {
    val propertyMarkerRegex =
        Regex(
            """(@Property\b|rapid\.Check\b|Prop\.ForAll\b|@QuickCheck\b|checkAll\s*\(|forAll\s*\()""",
        )

    private val roundtripName = Regex("""roundtrip|roundTrip|ida_y_vuelta""", RegexOption.IGNORE_CASE)
    private val idempotenceKeyword = Regex("""idempoten""", RegexOption.IGNORE_CASE)

    fun hasNonTrivialAssertion(line: String): Boolean =
        listOf("assertEquals", "assertThat", "assertTrue", "assertFalse", "Assert.", "t.Fatal", "t.Error", ".Should()")
            .any { line.contains(it) }

    fun hasRoundtrip(
        encodeFn: String,
        corpus: String,
    ): Boolean {
        if (!propertyMarkerRegex.containsMatchIn(corpus)) {
            return false
        }
        val nestedCall =
            Regex(
                """(decode|deserialize|unmarshal|fromJson|fromBytes)\w*\s*\(\s*$encodeFn\s*\(""",
                RegexOption.IGNORE_CASE,
            )
        return nestedCall.containsMatchIn(corpus) ||
            (corpus.contains(encodeFn) && roundtripName.containsMatchIn(corpus))
    }

    fun hasIdempotence(
        fnName: String,
        corpus: String,
    ): Boolean {
        if (!propertyMarkerRegex.containsMatchIn(corpus)) {
            return false
        }
        val nested = Regex("""$fnName\s*\(\s*$fnName\s*\(""")
        return nested.containsMatchIn(corpus) || (corpus.contains(fnName) && idempotenceKeyword.containsMatchIn(corpus))
    }

    fun hasSort(
        fnName: String,
        corpus: String,
    ): Boolean {
        if (!propertyMarkerRegex.containsMatchIn(corpus)) {
            return false
        }
        val hasOrderCheck = listOf("<=", "isOrdered", "zipWithNext").any { corpus.contains(it) }
        val hasPermCheck = listOf("size", "len(", "Count", "permutation").any { corpus.contains(it) }
        return corpus.contains(fnName) && hasOrderCheck && hasPermCheck
    }
}

/** Collects the source files of a target path within the analyzer limits. */
internal object SourceCollector {
    fun collect(
        target: Path,
        explicitLang: SourceLanguage?,
    ): List<Path> {
        if (target.isRegularFile()) {
            return listOf(target)
        }
        if (!target.isDirectory()) {
            usageError("INVALID_PATH", "Unsupported path type: $target")
        }
        val collected =
            Files.walk(target, PropsAnalyzer.MAX_DIRECTORY_DEPTH).use { stream ->
                stream
                    .iterator()
                    .asSequence()
                    .filter { it.isRegularFile() && matchesLanguage(it, explicitLang) }
                    .take(PropsAnalyzer.MAX_FILES_ANALYZED + 1)
                    .toList()
            }
        if (collected.size > PropsAnalyzer.MAX_FILES_ANALYZED) {
            usageError(
                "TOO_MANY_FILES",
                "Directory exceeds maximum of ${PropsAnalyzer.MAX_FILES_ANALYZED} source files",
            )
        }
        return collected.sortedBy { relativeDisplayPath(target, it) }
    }

    fun relativeDisplayPath(
        root: Path,
        file: Path,
    ): String =
        if (root == file) {
            file.name
        } else {
            root.relativize(file).toString().replace('\\', '/')
        }

    private fun matchesLanguage(
        file: Path,
        explicitLang: SourceLanguage?,
    ): Boolean {
        val inferred = SourceLanguage.fromFileName(file.name) ?: return false
        return explicitLang == null || explicitLang == inferred
    }
}
