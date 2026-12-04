package io.github.trysac.property_mutation_testing

private const val PIT_CODE = "CORRUPT_PIT_XML"
private const val STRYKER_CODE = "CORRUPT_STRYKER_JSON"
private const val FIRST_TAIL_GROUP = 4

/** Flags mutants whose name or description suggests they cannot change observable behavior. */
internal fun isEquivalentCandidate(
    mutator: String,
    method: String,
    description: String,
): Boolean {
    val combined = "$mutator $method $description".lowercase()
    return listOf("equivalent", "hashcode", "tostring", "logging", "logger", "capacity")
        .any { combined.contains(it) }
}

/** Parses PIT XML mutation reports. */
internal object PitXmlParser {
    private val mutationBlockRegex =
        Regex("""<mutation\b([^>]*)>(.*?)</mutation>""", setOf(RegexOption.DOT_MATCHES_ALL))
    private val xmlAttrRegex = Regex("""(\w+)\s*=\s*"([^"]*)"""")

    fun parse(xml: String): List<MutantRecord> {
        if (!xml.contains("<mutations") || !xml.contains("</mutations>")) {
            usageError(PIT_CODE, "Invalid or truncated PIT XML report")
        }
        val matches = mutationBlockRegex.findAll(xml).toList()
        if (matches.isEmpty()) {
            usageError(PIT_CODE, "PIT XML report contains no valid <mutation> entries")
        }
        return matches.map { parseMutation(it) }
    }

    private fun parseMutation(match: MatchResult): MutantRecord {
        val attrs = xmlAttrRegex.findAll(match.groupValues[1]).associate { it.groupValues[1] to it.groupValues[2] }
        val body = match.groupValues[2]
        val statusRaw = attrs["status"] ?: usageError(PIT_CODE, "Missing status attribute in PIT mutation")
        val sourceFile = extractXmlTag(body, "sourceFile")
        val mutatedMethod = extractXmlTag(body, "mutatedMethod").ifEmpty { "unknown" }
        val lineNumber =
            extractXmlTag(body, "lineNumber").toIntOrNull()
                ?: usageError(PIT_CODE, "Invalid or missing lineNumber in PIT XML")
        val mutator = extractXmlTag(body, "mutator")
        if (sourceFile.isEmpty() || mutator.isEmpty()) {
            usageError(PIT_CODE, "Missing sourceFile or mutator in PIT XML")
        }
        val description = extractXmlTag(body, "description")
        return MutantRecord(
            file = sourceFile,
            line = lineNumber,
            mutator = mutator,
            method = mutatedMethod,
            status = statusOf(statusRaw),
            description = description,
            equivalentCandidate = isEquivalentCandidate(mutator, mutatedMethod, description),
        )
    }

    private fun statusOf(raw: String): MutantStatus =
        when (raw.uppercase()) {
            "KILLED", "TIMED_OUT", "MEMORY_ERROR" -> MutantStatus.KILLED
            "NO_COVERAGE" -> MutantStatus.NO_COVERAGE
            "SURVIVED", "NON_VIABLE", "RUN_ERROR" -> MutantStatus.SURVIVED
            else -> usageError(PIT_CODE, "Unknown PIT status: $raw")
        }

    private fun extractXmlTag(
        body: String,
        tag: String,
    ): String {
        val regex = Regex("""<$tag>(.*?)</$tag>""", RegexOption.DOT_MATCHES_ALL)
        return regex
            .find(body)
            ?.groupValues
            ?.get(1)
            ?.trim() ?: ""
    }
}

/** Parses Stryker.NET JSON mutation reports. */
internal object StrykerJsonParser {
    private val fileBlockRegex =
        Regex(
            """"([^"]+\.(?:cs|fs|vb))"\s*:\s*\{.*?"mutants"\s*:\s*\[(.*?)\]\s*\}""",
            setOf(RegexOption.DOT_MATCHES_ALL),
        )
    private val mutantStartRegex = Regex("""\{\s*"id"\s*:""")
    private val mutatorNameRegex = Regex(""""mutatorName"\s*:\s*"([^"]+)"""")
    private val statusRegex = Regex(""""status"\s*:\s*"([^"]+)"""")
    private val lineRegex = Regex(""""line"\s*:\s*(\d+)""")
    private val replacementRegex = Regex(""""replacement"\s*:\s*"([^"]*)"""")
    private val descriptionRegex = Regex(""""description"\s*:\s*"([^"]*)"""")

    fun parse(json: String): List<MutantRecord> {
        if (!json.contains("\"files\"") || !json.endsWith("}")) {
            usageError(STRYKER_CODE, "Invalid or truncated Stryker.NET JSON report")
        }
        val fileMatches = fileBlockRegex.findAll(json).toList()
        if (fileMatches.isEmpty()) {
            usageError(STRYKER_CODE, "Stryker.NET JSON report contains no valid file mutant blocks")
        }
        return fileMatches.flatMap { parseFile(it) }
    }

    private fun parseFile(fileMatch: MatchResult): List<MutantRecord> {
        val filePath = fileMatch.groupValues[1]
        val block = fileMatch.groupValues[2]
        val starts = mutantStartRegex.findAll(block).map { it.range.first }.toList()
        val records =
            starts.mapIndexedNotNull { i, start ->
                parseMutant(filePath, block.substring(start, starts.getOrElse(i + 1) { block.length }))
            }
        if (records.isEmpty()) {
            usageError(STRYKER_CODE, "No mutants parsed for file $filePath")
        }
        return records
    }

    private fun parseMutant(
        filePath: String,
        rawObj: String,
    ): MutantRecord? {
        val mutatorName = mutatorNameRegex.find(rawObj)?.groupValues?.get(1) ?: return null
        val statusStr =
            statusRegex.find(rawObj)?.groupValues?.get(1)
                ?: usageError(STRYKER_CODE, "Missing status in Stryker mutant")
        val line =
            lineRegex
                .find(rawObj)
                ?.groupValues
                ?.get(1)
                ?.toIntOrNull()
                ?: usageError(STRYKER_CODE, "Missing line number in Stryker mutant")
        val description =
            descriptionRegex.find(rawObj)?.groupValues?.get(1)
                ?: replacementRegex.find(rawObj)?.groupValues?.get(1)
                ?: mutatorName
        return MutantRecord(
            file = filePath,
            line = line,
            mutator = mutatorName,
            method = mutatorName,
            status = statusOf(statusStr),
            description = description,
            equivalentCandidate = isEquivalentCandidate(mutatorName, mutatorName, description),
        )
    }

    private fun statusOf(raw: String): MutantStatus =
        when (raw.lowercase()) {
            "killed", "timeout" -> MutantStatus.KILLED
            "nocoverage" -> MutantStatus.NO_COVERAGE
            "survived" -> MutantStatus.SURVIVED
            else -> usageError(STRYKER_CODE, "Unknown Stryker mutant status: $raw")
        }
}

/** Parses go-mutesting text output. */
internal object GoMutestingParser {
    private val lineRegex =
        Regex(
            """^(PASS|FAIL|SKIP)\s+"([^"]+)"\s+with\s+checksum\s+[A-Fa-f0-9]+""" +
                """\s+in\s+([^:\s]+):(\d+)\s*(?:\(([^)]+)\))?""",
        )

    fun parse(text: String): List<MutantRecord> {
        val records =
            text
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { lineRegex.find(it) }
                .map { toRecord(it) }
        if (records.isEmpty()) {
            usageError("CORRUPT_REPORT", "Unrecognized or corrupt mutation report format")
        }
        return records
    }

    private fun toRecord(match: MatchResult): MutantRecord {
        val (outcome, mutator, file) = match.destructured
        val tail = match.groupValues.drop(FIRST_TAIL_GROUP)
        val lineText = tail[0]
        val detailRaw = tail.getOrElse(1) { "" }
        val lineNo =
            lineText.toIntOrNull()
                ?: usageError("CORRUPT_GO_MUTESTING", "Invalid line number in go-mutesting output")
        val detail = detailRaw.ifEmpty { mutator }
        val status =
            when (outcome) {
                "PASS" -> MutantStatus.KILLED
                "SKIP" -> MutantStatus.NO_COVERAGE
                else -> MutantStatus.SURVIVED
            }
        return MutantRecord(
            file = file,
            line = lineNo,
            mutator = mutator,
            method = detail,
            status = status,
            description = detail,
            equivalentCandidate = isEquivalentCandidate(mutator, detail, detail),
        )
    }
}
