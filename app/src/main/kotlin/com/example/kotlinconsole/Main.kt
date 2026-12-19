package com.example.kotlinconsole

import java.math.BigInteger

/**
 * Encoded representation for the Q-storing/R-carrying algorithm.
 *
 * Each quotient is stored in the bit width specified by its H schedule entry.
 * A null terminalRemainder means Shared termination: at the final stored
 * quotient, Q == R, so the decoder reconstructs R from Q.
 * A non-null terminalRemainder is present only after the full H schedule.
 */
data class EncodedData(
    val bitWidth: Int,
    val quotients: List<BigInteger>,
    val terminalRemainder: BigInteger?
)

private val BIG_ZERO: BigInteger = BigInteger.ZERO
private val BIG_ONE: BigInteger = BigInteger.ONE

// ==================================================
// VALIDATION AND H SCHEDULE
// ==================================================

private fun validateBitWidth(bitWidth: Int) {
    require(bitWidth in 1..8) {
        "bitWidth must be between 1 and 8."
    }
}

/**
 * Builds H = totalBits / 2, then repeatedly halves H upward to 1.
 * Upward halving keeps every later Q within its H-bit field when H is odd.
 */
fun createHSchedule(bitWidth: Int, originalLength: Int): List<Int> {
    validateBitWidth(bitWidth)
    require(originalLength > 0) {
        "originalLength must be greater than zero."
    }

    val totalBits = bitWidth.toLong() * originalLength.toLong()
    require(totalBits <= Int.MAX_VALUE.toLong()) {
        "The requested input is too large for this H schedule."
    }
    require(totalBits % 2L == 0L) {
        "bitWidth * originalLength must be even for this H schedule."
    }

    var h = (totalBits / 2L).toInt()
    require(h >= 1) {
        "The input is too small to create an H schedule."
    }

    val schedule = mutableListOf<Int>()
    while (h >= 1) {
        schedule.add(h)
        if (h == 1) break
        h = (h + 1) / 2
    }
    return schedule
}

// ==================================================
// PREPARE AND ENCODE
// ==================================================

/**
 * Accepts Kotlin's signed Byte values. For bitWidth=8, every Byte value from
 * -128 through 127 is valid; its original 8-bit pattern is preserved.
 * Narrower widths accept unsigned field values from 0 through 2^bitWidth - 1.
 */
fun prepareForEncode(
    input: ByteArray,
    bitWidth: Int,
    originalLength: Int
): EncodedData {
    validateBitWidth(bitWidth)
    require(originalLength > 0) {
        "originalLength must be greater than zero."
    }
    require(input.size == originalLength) {
        "originalLength must match input.size."
    }

    val maximumValue = (1 shl bitWidth) - 1
    val preparedInput = ByteArray(input.size) { index ->
        val unsignedValue = input[index].toInt() and 0xFF
        require(bitWidth == 8 || unsignedValue <= maximumValue) {
            "Unsigned byte at index $index exceeds bitWidth=$bitWidth."
        }
        unsignedValue.toByte()
    }

    return encode(preparedInput, bitWidth, originalLength)
}

/**
 * Encodes prepared byte bit patterns.
 * Each loop divides N by M = 2^H, stores Q, and carries R to the next loop.
 * If Q == R, R is shared with Q and the encoding stops without a terminal R.
 */
fun encode(
    preparedInput: ByteArray,
    bitWidth: Int,
    originalLength: Int
): EncodedData {
    val schedule = createHSchedule(bitWidth, originalLength)
    require(preparedInput.size == originalLength) {
        "originalLength must match preparedInput.size."
    }

    val maximumValue = (1 shl bitWidth) - 1
    val unsignedValues = preparedInput.mapIndexed { index, byte ->
        val value = byte.toInt() and 0xFF
        require(bitWidth == 8 || value <= maximumValue) {
            "Prepared value at index $index exceeds bitWidth=$bitWidth."
        }
        value
    }

    // Leading zero values are omitted while constructing the BigInteger.
    val firstNonZeroIndex = unsignedValues.indexOfFirst { it != 0 }
    val activeValues = if (firstNonZeroIndex < 0) {
        emptyList()
    } else {
        unsignedValues.drop(firstNonZeroIndex)
    }

    var currentNumber = BIG_ZERO
    for (value in activeValues) {
        currentNumber = currentNumber
            .shiftLeft(bitWidth)
            .or(BigInteger.valueOf(value.toLong()))
    }

    println("\n========== ENCODE TRACE ==========")
    println("H schedule: $schedule")
    printTraceValue("Initial N", currentNumber)

    val quotients = mutableListOf<BigInteger>()

    for ((index, h) in schedule.withIndex()) {
        println("\n---------- LOOP ${index + 1} ----------")
        printTraceValue("Input N", currentNumber)
        println("H: $h bits")

        val divisor = BIG_ONE.shiftLeft(h)
        printTraceValue("M = 2^$h", divisor, h + 1)

        val (quotient, remainder) = currentNumber.divideAndRemainder(divisor)
        printTraceValue("Q (stored)", quotient, h)
        printTraceValue("R (next N)", remainder, h)

        val reconstructed = quotient.multiply(divisor).add(remainder)
        check(reconstructed == currentNumber) {
            "Division identity failed at loop ${index + 1}."
        }
        check(quotient.signum() >= 0 && quotient.bitLength() <= h) {
            "Q at loop ${index + 1} does not fit its $h-bit field."
        }

        quotients.add(quotient)

        if (quotient == remainder) {
            println("Termination: Shared (Q equals R; R is inferred from Q).")
            return EncodedData(
                bitWidth = bitWidth,
                quotients = quotients,
                terminalRemainder = null
            )
        }

        println("Store Q${index + 1}; pass R to the next loop as N.")
        currentNumber = remainder
    }

    // The last R follows all Q fields. It is distinct from the last Q here.
    println("\nTermination: Normal.")
    printTraceValue("Terminal R", currentNumber, schedule.last())
    return EncodedData(
        bitWidth = bitWidth,
        quotients = quotients,
        terminalRemainder = currentNumber
    )
}

// ==================================================
// DECODE AND RESTORE ORIGINAL BYTES
// ==================================================

/** Decodes EncodedData into the prepared byte values (0..255 bit patterns). */
fun decode(data: EncodedData, originalLength: Int): ByteArray {
    val schedule = createHSchedule(data.bitWidth, originalLength)
    require(data.quotients.isNotEmpty() && data.quotients.size <= schedule.size) {
        "The number of Q fields does not match the H schedule."
    }

    for (index in data.quotients.indices) {
        val quotient = data.quotients[index]
        val h = schedule[index]
        require(quotient.signum() >= 0 && quotient.bitLength() <= h) {
            "Q at index $index does not fit its $h-bit field."
        }
    }

    val isShared = data.terminalRemainder == null
    if (!isShared) {
        require(data.quotients.size == schedule.size) {
            "Normal termination requires every Q field in the H schedule."
        }
    }

    var currentNumber: BigInteger

    if (isShared) {
        val lastIndex = data.quotients.lastIndex
        val h = schedule[lastIndex]
        val sharedValue = data.quotients[lastIndex]
        // At the Shared step, Q == R, so N = Q * 2^H + Q.
        currentNumber = sharedValue.shiftLeft(h).add(sharedValue)
    } else {
        val terminalRemainder = requireNotNull(data.terminalRemainder)
        val lastH = schedule.last()
        require(
            terminalRemainder.signum() >= 0 &&
                terminalRemainder.bitLength() <= lastH
        ) {
            "Terminal R does not fit its $lastH-bit field."
        }
        currentNumber = terminalRemainder
    }

    // Reverse the preceding divisions: N = Q * 2^H + R.
    val lastQuotientIndex = if (isShared) {
        data.quotients.lastIndex - 1
    } else {
        data.quotients.lastIndex
    }

    for (index in lastQuotientIndex downTo 0) {
        val h = schedule[index]
        val divisor = BIG_ONE.shiftLeft(h)
        currentNumber = data.quotients[index]
            .multiply(divisor)
            .add(currentNumber)
    }

    val totalBits = data.bitWidth.toLong() * originalLength.toLong()
    require(currentNumber.signum() >= 0 && currentNumber.bitLength().toLong() <= totalBits) {
        "Decoded number exceeds the declared input width."
    }

    // Restore exactly originalLength prepared values, including leading zeros.
    val preparedValues = IntArray(originalLength)
    val mask = BigInteger.valueOf((1 shl data.bitWidth) - 1L)
    var remaining = currentNumber

    for (index in originalLength - 1 downTo 0) {
        preparedValues[index] = remaining.and(mask).toInt()
        remaining = remaining.shiftRight(data.bitWidth)
    }
    require(remaining == BIG_ZERO) {
        "Decoded number does not fit originalLength and bitWidth."
    }

    return ByteArray(originalLength) { index -> preparedValues[index].toByte() }
}

/** Decodes the data and returns the original byte patterns. */
fun prepareForDecode(input: EncodedData, originalLength: Int): ByteArray {
    return decode(input, originalLength)
}

// ==================================================
// DISPLAY HELPERS
// ==================================================

private fun toBinary(value: BigInteger, width: Int = 0): String {
    val binary = value.toString(2)
    return if (binary.length < width) {
        "0".repeat(width - binary.length) + binary
    } else {
        binary
    }
}

private fun printTraceValue(label: String, value: BigInteger, width: Int = 0) {
    println("$label (decimal): $value")
    println("$label (binary): ${toBinary(value, width)}")
}

private fun encodedPayloadBits(data: EncodedData, originalLength: Int): Long {
    val schedule = createHSchedule(data.bitWidth, originalLength)
    val quotientBits = data.quotients.indices.sumOf { schedule[it].toLong() }
    val terminalBits = if (data.terminalRemainder == null) 0L else schedule.last().toLong()
    return quotientBits + terminalBits
}

private fun printFinalQRSummary(data: EncodedData, originalLength: Int) {
    val schedule = createHSchedule(data.bitWidth, originalLength)
    val decimalArray = data.quotients.joinToString(", ")
    val binaryArray = data.quotients.mapIndexed { index, quotient ->
        toBinary(quotient, schedule[index])
    }.joinToString(", ")

    println("\n========== FINAL Q/R SUMMARY ==========")
    println("Q Array (decimal): [$decimalArray]")
    println("Q Array (binary, field-width padded): [$binaryArray]")
    println("Q field widths (bits): ${data.quotients.indices.map { schedule[it] }}")

    if (data.terminalRemainder == null) {
        val lastIndex = data.quotients.lastIndex
        val sharedR = data.quotients.last()
        val width = schedule[lastIndex]
        println("R (decimal): $sharedR (Shared; inferred from Q${lastIndex + 1})")
        println("R (binary): ${toBinary(sharedR, width)} ($width bits; Shared)")
    } else {
        val width = schedule.last()
        println("R (decimal): ${data.terminalRemainder}")
        println("R (binary): ${toBinary(data.terminalRemainder, width)} ($width bits)")
    }
}

private fun printEncodedData(data: EncodedData, originalLength: Int) {
    val schedule = createHSchedule(data.bitWidth, originalLength)
    println("Encoded data:")

    data.quotients.forEachIndexed { index, quotient ->
        val h = schedule[index]
        val divisor = BIG_ONE.shiftLeft(h)
        println("Loop ${index + 1}:")
        println("H: $h bits")
        println("M = 2^$h: $divisor")
        println("M binary: ${toBinary(divisor, h + 1)}")
        println("Q${index + 1}: ${toBinary(quotient, h)} ($h bits)")
    }

    if (data.terminalRemainder == null) {
        println("Terminal R: omitted (Shared; inferred as the last Q).")
    } else {
        val width = schedule.last()
        println("Terminal R: ${toBinary(data.terminalRemainder, width)} ($width bits)")
    }
    println("Encoded payload bits: ${encodedPayloadBits(data, originalLength)}")
    printFinalQRSummary(data, originalLength)
}

// ==================================================
// TESTS
// ==================================================

private fun runTest(input: ByteArray, bitWidth: Int) {
    val originalLength = input.size
    println("\n========================================")
    println("Input length: $originalLength bytes")
    println("Bit width: $bitWidth")
    println("Original input (signed Byte): ${input.map { it.toInt() }}")

    val encoded = prepareForEncode(input, bitWidth, originalLength)
    printEncodedData(encoded, originalLength)

    val decoded = prepareForDecode(encoded, originalLength)
    check(input.contentEquals(decoded)) {
        "Round-trip test failed for ${input.contentToString()}."
    }

    println("Decoded input (signed Byte): ${decoded.map { it.toInt() }}")
    println("Round-trip result: PASS")
}

private fun runRoundTripTestSuite() {
    for (length in listOf(2, 4, 8, 16, 32, 62)) {
        val input = ByteArray(length) { index -> (index % 128).toByte() }
        runTest(input, bitWidth = 8)
    }

    runTest(ByteArray(62) { 0xFF.toByte() }, bitWidth = 8)
    runTest(byteArrayOf(-128, -1, 0, 127), bitWidth = 8)
    runTest(byteArrayOf(0, 1, 8, 15), bitWidth = 4)
    runTest(ByteArray(8), bitWidth = 8)
    runTest(byteArrayOf(0, 1), bitWidth = 8)
}

fun main() {
    runRoundTripTestSuite()
}
