
import java.math.BigInteger

// ======================================
// BitNoteNumber
// ======================================

data class BitNoteNumber(
    val loopNumber: Int,
    val sourceBitWidth: Int,
    val remainder: BigInteger
) {
    // H ကို B ကနေ ပြန်တွက်နိုင်တယ်
    val h: Int
        get() = sourceBitWidth / 2

    // M = 2^H - 1
    val divisor: BigInteger
        get() = BigInteger.ONE.shiftLeft(h)
            .subtract(BigInteger.ONE)
}

// ======================================
// Compression Result
// ======================================

data class CompressionResult(
    val bitNotes: List<BitNoteNumber>,
    val terminalQuotient: BigInteger,
    val sharedTerminal: Boolean,
    val leadingZeroCount: Int,
    val inputCount: Int
)

// ======================================
// Step 0
// ======================================

data class Step0Result(
    val activeValues: List<Int>,
    val leadingZeroCount: Int,
    val number: BigInteger
)

fun step0(inputData: ByteArray): Step0Result {

    // Signed Byte -> 0..255
    val unsignedValues = inputData.map {
        it.toInt() + 128
    }

    // Leading Zero Count
    var zeroCount = 0

    while (
        zeroCount < unsignedValues.size &&
        unsignedValues[zeroCount] == 0
    ) {
        zeroCount++
    }

    // Remove Leading Zeros
    val activeValues = unsignedValues.drop(zeroCount)

    // Convert values to BigInteger
    var number = BigInteger.ZERO

    for (value in activeValues) {
        number = number.shiftLeft(8)
            .or(BigInteger.valueOf(value.toLong()))
    }

    return Step0Result(
        activeValues,
        zeroCount,
        number
    )
}

// ======================================
// Compression
// ======================================

fun encode(inputData: ByteArray): CompressionResult {

    val step0Result = step0(inputData)

    var currentNumber = step0Result.number

    val bitNotes = mutableListOf<BitNoteNumber>()

    var terminalQuotient = currentNumber
    var sharedTerminal = false

    var loopNumber = 1

    while (currentNumber > BigInteger.ZERO) {

        // B = Current Number Bit Width
        val B = currentNumber.bitLength()

        // H = B / 2
        val H = B / 2

        // M = 2^H - 1
        if (H < 1) break

        val M = BigInteger.ONE.shiftLeft(H)
            .subtract(BigInteger.ONE)

        if (M <= BigInteger.ONE) break

        // Q and R
        val division = currentNumber.divideAndRemainder(M)

        val Q = division[0]
        val R = division[1]

        println()
        println("========== LOOP $loopNumber ==========")
        println("Start Number : $currentNumber")
        println("B            : $B")
        println("H            : $H")
        println("M            : $M")
        println("Q            : $Q")
        println("R            : $R")

        // Store R as BitNoteNumber
        val bitNote = BitNoteNumber(
            loopNumber = loopNumber,
            sourceBitWidth = B,
            remainder = R
        )

        bitNotes.add(bitNote)

        // Q == R : Store only one shared value
        if (Q == R) {

            terminalQuotient = Q
            sharedTerminal = true

            println()
            println("Q == R : TRUE")
            println("Shared Value : $Q")
            println("Loop Stopped")

            break
        }

        terminalQuotient = Q

        // Stop if quotient cannot make useful progress
        if (Q == BigInteger.ZERO ||
            Q.bitLength() >= B
        ) {
            println()
            println("No useful reduction. Loop stopped.")
            break
        }

        currentNumber = Q
        loopNumber++
    }

    return CompressionResult(
        bitNotes = bitNotes,
        terminalQuotient = terminalQuotient,
        sharedTerminal = sharedTerminal,
        leadingZeroCount = step0Result.leadingZeroCount,
        inputCount = inputData.size
    )
}

// ======================================
// Decode
// ======================================

fun decode(result: CompressionResult): ByteArray {

    // Final Quotient
    var currentNumber = result.terminalQuotient

    // Reverse all saved Remainders
    for (note in result.bitNotes.asReversed()) {

        val H = note.h

        val M = BigInteger.ONE.shiftLeft(H)
            .subtract(BigInteger.ONE)

        // N = Q * M + R
        currentNumber = currentNumber
            .multiply(M)
            .add(note.remainder)
    }

    // Convert reconstructed number to active values
    val activeCount =
        result.inputCount - result.leadingZeroCount

    val activeValues = MutableList(activeCount) { 0 }

    var temp = currentNumber

    for (i in activeCount - 1 downTo 0) {

        activeValues[i] = temp
            .and(BigInteger.valueOf(255))
            .toInt()

        temp = temp.shiftRight(8)
    }

    // Restore leading zeros
    val allValues = MutableList(
        result.leadingZeroCount
    ) { 0 }

    allValues.addAll(activeValues)

    // Reverse Step 0: 0..255 -> -128..127
    return ByteArray(allValues.size) { index ->
        (allValues[index] - 128).toByte()
    }
}

// ======================================
// Display Helpers
// ======================================

fun binary(value: BigInteger, width: Int): String {

    val raw = value.toString(2)

    return raw.padStart(width, '0')
}

// ======================================
// Test
// ======================================

fun runCompressionTest(inputData: ByteArray) {

    println("========== ORIGINAL DATA ==========")
    println(inputData.joinToString())

    val step0Result = step0(inputData)

    println()
    println("========== STEP 0 ==========")
    println("Mapped Values : ${inputData.map { it.toInt() + 128 }}")
    println("Leading Zeros : ${step0Result.leadingZeroCount}")
    println("Active Values : ${step0Result.activeValues}")
    println("Initial Number: ${step0Result.number}")
    println("Initial Bits  : ${step0Result.number.bitLength()}")

    val result = encode(inputData)

    println()
    println("========== BIT NOTE NUMBERS ==========")

    for (note in result.bitNotes) {

        println()
        println("Loop Number : ${note.loopNumber}")
        println("B           : ${note.sourceBitWidth}")
        println("H           : ${note.h}")
        println("M           : ${note.divisor}")
        println("Remainder   : ${note.remainder}")
        println(
            "R Binary    : ${
                binary(note.remainder, note.h)
            }"
        )
    }

    println()
    println("========== TERMINAL VALUE ==========")
    println("Terminal Quotient : ${result.terminalQuotient}")
    println("Shared Q == R     : ${result.sharedTerminal}")

    val decoded = decode(result)

    println()
    println("========== DECODE TEST ==========")
    println("Original : ${inputData.joinToString()}")
    println("Decoded  : ${decoded.joinToString()}")
    println("Match    : ${inputData.contentEquals(decoded)}")
}

// ======================================
// Main
// ======================================

fun main() {

    val inputData = byteArrayOf(
        -128, 0, 0, 0,
        127, 127, -127, 127
    )

    runCompressionTest(inputData)
}
