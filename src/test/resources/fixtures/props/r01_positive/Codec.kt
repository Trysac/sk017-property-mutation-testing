package example.codec

class Codec {
    fun encode(input: String): String = input.reversed()

    fun decode(encoded: String): String = encoded.reversed()
}
