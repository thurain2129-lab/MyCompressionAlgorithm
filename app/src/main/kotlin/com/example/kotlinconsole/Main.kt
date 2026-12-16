package com.example.kotlinconsole

import java.math.BigInteger

// ==================================================
// ENCODED DATA
// ==================================================

data class EncodedData(
    val bitWidth: Int,
    val remainders: List<BigInteger>,
    // 0 means Shared; 1..6 means Normal with Q = code - 1.
    val terminalQ: BigInteger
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

private fun createHSchedule(bitWidth: Int, originalLength: Int): List<Int> {
    validateBitWidth(bitWidth)
    require(originalLength > 0) {
        "originalLength must be greater than zero."
    }

    val totalBits = bitWidth.toLong() * originalLength.toLong()
    require(totalBits <= Int.MAX_VALUE.toLong()) {
        "The requested input is too large for this H schedule."
    }

    var h = (totalBits / 2).toInt()
    require(h >= 2) {
        "The input is too small to create an H schedule."
    }

    val schedule = mutableListOf<Int>()
    while (h >= 2) {
        schedule.add(h)
        h /= 2
    }
    return schedule
}

/** Returns the number of bits needed for the terminal code for this schedule. */
fun terminalQBitWidth(bitWidth: Int, originalLength: Int): Int {
    val schedule = createHSchedule(bitWidth, originalLength)
    val totalBits = bitWidth.toLong() * originalLength.toLong()
    var maximumNumber = BIG_ONE.shiftLeft(totalBits.toInt()).subtract(BIG_ONE)

    for (h in schedule) {
        val divisor = BIG_ONE.shiftLeft(h).subtract(BIG_ONE)
        maximumNumber = maximumNumber.divide(divisor)
    }

    // Code zero is reserved for Shared; Normal Q is stored as Q + 1.
    return maximumNumber.add(BIG_ONE).bitLength().coerceAtLeast(1)
}

// ==================================================
// PREPARE AND ENCODE
// ==================================================

/** Interprets Kotlin bytes as unsigned values and passes them to encode. */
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
        val preparedValue = input[index].toInt() and 0xFF
        require(preparedValue in 0..maximumValue) {
            "Unsigned byte at index $index exceeds bitWidth=$bitWidth."
        }
        preparedValue.toByte()
    }

    return encode(preparedInput, bitWidth, originalLength)
}

/** Encodes byte patterns that already contain values in the selected bitWidth. */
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
        require(value <= maximumValue) {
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

    val remainders = mutableListOf<BigInteger>()

    for ((index, h) in schedule.withIndex()) {
        println("\n---------- LOOP ${index + 1} ----------")
        printTraceValue("Input N", currentNumber)
        println("H: $h bits")

        val divisor = BIG_ONE.shiftLeft(h).subtract(BIG_ONE)
        printTraceValue("M = 2^$h - 1", divisor, h)

        val (quotient, remainder) = currentNumber.divideAndRemainder(divisor)
        printTraceValue("Q", quotient)
        printTraceValue("R", remainder, h)

        val reconstructed = quotient.multiply(divisor).add(remainder)
        printTraceValue("Q * M + R", reconstructed)
        check(reconstructed == currentNumber) {
            "Division identity failed at loop ${index + 1}."
        }

        if (quotient == remainder) {
            // The final stored remainder carries the Shared value.
            println("Termination: Shared (Q equals R).")
            printTraceValue("Terminal code (Shared)", BIG_ZERO, terminalQBitWidth(bitWidth, originalLength))
            remainders.add(quotient)
            return EncodedData(
                bitWidth = bitWidth,
                remainders = remainders,
                terminalQ = BIG_ZERO
            )
        }

        println("Store R${index + 1}; pass Q to the next loop as N.")
        remainders.add(remainder)
        currentNumber = quotient
    }

    // Store Normal Q as Q + 1; zero is reserved for Shared.
    println("\nTermination: Normal.")
    printTraceValue("Final Q", currentNumber)
    printTraceValue("Terminal code (Q + 1)", currentNumber.add(BIG_ONE), terminalQBitWidth(bitWidth, originalLength))
    return EncodedData(
        bitWidth = bitWidth,
        remainders = remainders,
        terminalQ = currentNumber.add(BIG_ONE)
    )
}

// ==================================================
// DECODE AND RESTORE ORIGINAL BYTES
// ==================================================

/** Decodes EncodedData into the prepared byte values (0..255 bit patterns). */
fun decode(data: EncodedData, originalLength: Int): ByteArray {
    val schedule = createHSchedule(data.bitWidth, originalLength)
    require(data.terminalQ.signum() >= 0) {
        "terminalQ code must not be negative."
    }
    val maximumTerminalCode = BIG_ONE.shiftLeft(
        terminalQBitWidth(data.bitWidth, originalLength)
    ).subtract(BIG_ONE)
    require(data.terminalQ <= maximumTerminalCode) {
        "terminalQ code exceeds the width allowed by this H schedule."
    }
    require(data.remainders.size in 1..schedule.size) {
        "The number of remainders does not match the H schedule."
    }

    for (index in data.remainders.indices) {
        val remainder = data.remainders[index]
        val h = schedule[index]
        require(remainder.signum() >= 0 && remainder.bitLength() <= h) {
            "Remainder at index $index does not fit its $h-bit field."
        }
    }

    var currentNumber: BigInteger

    if (data.terminalQ == BIG_ZERO) {
        // Shared termination: the last remainder is the shared value.
        val sharedIndex = data.remainders.lastIndex
        val sharedH = schedule[sharedIndex]
        currentNumber = data.remainders[sharedIndex].shiftLeft(sharedH)

        for (index in sharedIndex - 1 downTo 0) {
            val h = schedule[index]
            val divisor = BIG_ONE.shiftLeft(h).subtract(BIG_ONE)
            currentNumber = currentNumber
                .multiply(divisor)
                .add(data.remainders[index])
        }
    } else {
        require(data.remainders.size == schedule.size) {
            "Normal termination requires a remainder for every H value."
        }

        // Normal termination stores Q as Q + 1.
        currentNumber = data.terminalQ.subtract(BIG_ONE)

        for (index in data.remainders.indices.reversed()) {
            val h = schedule[index]
            val divisor = BIG_ONE.shiftLeft(h).subtract(BIG_ONE)
            currentNumber = currentNumber
                .multiply(divisor)
                .add(data.remainders[index])
        }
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
    val remainderBits = data.remainders.indices.sumOf { schedule[it].toLong() }
    return remainderBits + terminalQBitWidth(data.bitWidth, originalLength)
}

private fun printEncodedData(data: EncodedData, originalLength: Int) {
    val schedule = createHSchedule(data.bitWidth, originalLength)
    println("Encoded data:")

    data.remainders.forEachIndexed { index, remainder ->
        val h = schedule[index]
        val modulus = BIG_ONE.shiftLeft(h).subtract(BIG_ONE)
        val label = if (data.terminalQ == BIG_ZERO && index == data.remainders.lastIndex) {
            "Shared/R${index + 1}"
        } else {
            "R${index + 1}"
        }
        println("Loop ${index + 1}:")
        println("H: $h bits")
        println("M = 2^$h - 1: $modulus")
        println("M binary: ${toBinary(modulus, h)}")
        println("$label: ${toBinary(remainder, h)} ($h bits)")
    }

    if (data.terminalQ == BIG_ZERO) {
        println("Terminal code: 0 (Shared)")
    } else {
        println("Terminal code: ${data.terminalQ} (Normal, Q=${data.terminalQ.subtract(BIG_ONE)})")
    }
    println("Terminal code width: ${terminalQBitWidth(data.bitWidth, originalLength)} bits")
    println("Encoded payload bits: ${encodedPayloadBits(data, originalLength)}")
}

// ==================================================
// TESTS
// ==================================================

private fun runTest(input: ByteArray, bitWidth: Int) {
    val originalLength = input.size
    println("\n========================================")
    println("Input length: $originalLength bytes")
    println("Bit width: $bitWidth")
    println("Original input: ${input.map { it.toInt() }}")

    val encoded = prepareForEncode(input, bitWidth, originalLength)
    printEncodedData(encoded, originalLength)

    val decoded = prepareForDecode(encoded, originalLength)
    check(input.contentEquals(decoded)) {
        "Round-trip test failed."
    }

    println("Decoded input: ${decoded.map { it.toInt() }}")
    println("Round-trip result: PASS")
}

fun main() {
    // Exercise the agreed 8-bit H schedules for the requested array lengths.
    for (length in listOf(2, 4, 8, 16, 32, 62)) {
        val input = ByteArray(length) { index -> (index % 128).toByte() }
        runTest(input, bitWidth = 8)
    }

    // The maximum 8-bit input exercises the terminalQ upper bound at length 62.
    runTest(ByteArray(62) { 0xFF.toByte() }, bitWidth = 8)

    // A 4-bit example containing values from 0 to 15.
    runTest(
        byteArrayOf(0, 1, 8, 15),
        bitWidth = 4
    )
}
