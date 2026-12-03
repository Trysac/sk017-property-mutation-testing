package io.github.trysac.property_mutation_testing

/**
 * Base exception for property-mutation-testing errors with a stable machine-readable [code].
 *
 * @property code Stable machine-readable error code.
 */
public open class PmtException(
    public val code: String,
    message: String,
) : IllegalArgumentException(sanitizeMessage(message)) {
    internal companion object {
        private const val MAX_MESSAGE_LENGTH = 180

        internal fun sanitizeMessage(raw: String): String =
            if (raw.length <= MAX_MESSAGE_LENGTH) {
                raw
            } else {
                raw.take(MAX_MESSAGE_LENGTH) + "..."
            }
    }
}

/**
 * Thrown when CLI arguments, flags, or input files are invalid or corrupt.
 */
public class UsageException(
    code: String,
    message: String,
) : PmtException(code, message)
