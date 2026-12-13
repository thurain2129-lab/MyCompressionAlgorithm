
import java.math.BigInteger

// ==================================================
// DATA STRUCTURE
// ==================================================

data class EncodedData(
    val originalByteCount: Int,
    val leadingZeroCount: Int,
    val remainders: List<BigInteger>,
    val isShared: Boolean,
    val terminalQ: BigInteger?
)

// ==================================================
// CONSTANTS
// ==================================================

val ZERO = BigInteger.ZERO
val ONE = BigInteger.ONE
val BYTE_MASK = BigInteger.valueOf(255)

// ==================================================
// BINARY DISPLAY
// ==================================================

fun toBinary(value: BigInteger, width: Int = 0): String {
    val binary = value.toString(2)

    return if (binary.length < width) {
        "0".repeat(width - binary.length) + binary
    } else {
        binary
    }
}

fun printNumber(
    name: String,
    value: BigInteger,
    width: Int = 0
) {
    println("$name : $value")
    println("Binary : ${toBinary(value, width)}")
    println("BitLength : ${value.bitLength()}")
}

// ==================================================
// FIXED H SCHEDULE
// ==================================================

fun createHSchedule(byteCount: Int): List<Int> {

    require(byteCount > 0) {
        "ByteArray must not be empty."
    }

    var h = (byteCount * 8) / 2

    val schedule = mutableListOf<Int>()

    while (h >= 2) {
        schedule.add(h)
        h /= 2
    }

    return schedule
}

// ==================================================
// STEP 0
// Signed Byte -> Positive Byte
// -128..127 -> 0..255
// ==================================================

fun step0(input: ByteArray): Pair<BigInteger, Int> {

    val positiveBytes = input.map {
        it.toInt() + 128
    }

    val leadingZeroCount = positiveBytes
        .takeWhile { it == 0 }
        .size

    val activeBytes = positiveBytes.drop(leadingZeroCount)

    var number = ZERO

    for (value in activeBytes) {

        number = number
            .shiftLeft(8)
            .or(BigInteger.valueOf(value.toLong()))
    }

    println("\n========== STEP 0 ==========")

    println("Original Bytes : ${input.toList()}")
    println("Positive Bytes : $positiveBytes")
    println("Leading Zeros  : $leadingZeroCount")
    println("Active Bytes   : $activeBytes")

    printNumber(
        "Initial Number",
        number,
        activeBytes.size * 8
    )

    return Pair(number, leadingZeroCount)
}

// ==================================================
// ENCODER
// ==================================================

fun encode(input: ByteArray): EncodedData {

    val step0Result = step0(input)

    var currentNumber = step0Result.first

    val leadingZeroCount = step0Result.second

    val schedule = createHSchedule(input.size)

    val remainders = mutableListOf<BigInteger>()

    var isShared = false
    var terminalQ: BigInteger? = null

    println("\n========== FIXED H SCHEDULE ==========")

    println("Input Bytes : ${input.size}")
    println("Input Bits  : ${input.size * 8}")
    println("H Schedule  : $schedule")

    // ----------------------------------------------
    // LOOP
    // ----------------------------------------------

    for (index in schedule.indices) {

        val loopNumber = index + 1
        val h = schedule[index]

        val m = ONE.shiftLeft(h).subtract(ONE)

        println("\n========== LOOP $loopNumber ==========")

        printNumber("Input N", currentNumber)

        println("H : $h")

        printNumber("M = 2^H - 1", m, h)

        // N = Q * M + R
        val division = currentNumber.divideAndRemainder(m)

        val q = division[0]
        val r = division[1]

        printNumber("Q", q)
        printNumber("R", r, h)

        // ------------------------------------------
        // SHARED DETECTION
        // ------------------------------------------

        if (q == r) {

            println("\n*** SHARED DETECTED ***")

            println("Q == R")

            printNumber("Shared Value", q, h)

            println("Stop at Loop $loopNumber")

            // Store Shared only once.
            remainders.add(q)

            isShared = true

            break
        }

        // ------------------------------------------
        // NORMAL REMAINDER
        // ------------------------------------------

        println("Store R$loopNumber")

        remainders.add(r)

        currentNumber = q
    }

    // ----------------------------------------------
    // NORMAL TERMINAL
    // ----------------------------------------------

    if (!isShared) {

        terminalQ = currentNumber

        println("\n========== NORMAL TERMINAL ==========")

        printNumber("Terminal Q", currentNumber)
    }

    return EncodedData(
        originalByteCount = input.size,
        leadingZeroCount = leadingZeroCount,
        remainders = remainders,
        isShared = isShared,
        terminalQ = terminalQ
    )
}

// ==================================================
// ENCODED FORMAT DISPLAY
// ==================================================

fun calculatePayloadBits(data: EncodedData): Int {

    val schedule = createHSchedule(data.originalByteCount)

    var totalBits = 0

    // R Fields
    for (index in data.remainders.indices) {
        totalBits += schedule[index]
    }

    // Normal format requires Terminal Q.
    if (!data.isShared) {
        totalBits += data.terminalQ?.bitLength() ?: 0
    }

    return totalBits
}

fun printEncodedFormat(data: EncodedData) {

    val schedule = createHSchedule(data.originalByteCount)

    println("\n========== ENCODED FORMAT ==========")

    println(
        "Remainder Numbers : " +
        data.remainders.joinToString(", ")
    )

    for (index in data.remainders.indices) {

        val h = schedule[index]
        val value = data.remainders[index]

        val label = if (
            data.isShared &&
            index == data.remainders.lastIndex
        ) {
            "Shared/R${index + 1}"
        } else {
            "R${index + 1}"
        }

        println(
            "$label : ${toBinary(value, h)} ($h bits)"
        )
    }

    if (!data.isShared) {

        val q = data.terminalQ ?: ZERO

        println("\nTerminal Q : $q")
        println("Binary     : ${toBinary(q)}")
        println("Bits       : ${q.bitLength()}")
    }

    println("\nTotal Encoded Bits : ${calculatePayloadBits(data)}")

    println("Original Bits      : ${data.originalByteCount * 8}")
}

// ==================================================
// DECODER
// ==================================================

fun decode(data: EncodedData): ByteArray {

    val schedule = createHSchedule(data.originalByteCount)

    require(data.leadingZeroCount in 0..data.originalByteCount)

    require(data.remainders.size <= schedule.size)

    println("\n========== DECODER ==========")

    var currentNumber: BigInteger

    // ----------------------------------------------
    // SHARED DECODER
    // ----------------------------------------------

    if (data.isShared) {

        require(data.remainders.isNotEmpty()) {
            "Shared Value is missing."
        }

        val sharedIndex = data.remainders.lastIndex

        val h = schedule[sharedIndex]

        val sharedValue = data.remainders[sharedIndex]

        println("End Type : SHARED")

        println("Shared Loop : ${sharedIndex + 1}")

        printNumber("Shared Value", sharedValue, h)

        // N = Shared * 2^H
        currentNumber = sharedValue.shiftLeft(h)

        printNumber(
            "Reconstructed N",
            currentNumber
        )

        // ------------------------------------------
        // Reverse previous normal loops
        // ------------------------------------------

        for (index in sharedIndex - 1 downTo 0) {

            val loopNumber = index + 1
            val previousH = schedule[index]

            val m = ONE.shiftLeft(previousH).subtract(ONE)

            val r = data.remainders[index]

            println("\n========== REVERSE LOOP $loopNumber ==========")

            printNumber("Q", currentNumber)

            printNumber("M", m, previousH)

            printNumber("R", r, previousH)

            // N = Q * M + R
            currentNumber = currentNumber
                .multiply(m)
                .add(r)

            printNumber(
                "Reconstructed N",
                currentNumber
            )
        }

    } else {

        // ------------------------------------------
        // NORMAL DECODER
        // ------------------------------------------

        println("End Type : NORMAL")

        currentNumber = data.terminalQ ?: ZERO

        printNumber("Terminal Q", currentNumber)

        for (index in data.remainders.indices.reversed()) {

            val loopNumber = index + 1
            val h = schedule[index]

            val m = ONE.shiftLeft(h).subtract(ONE)

            val r = data.remainders[index]

            println("\n========== REVERSE LOOP $loopNumber ==========")

            printNumber("Q", currentNumber)

            printNumber("M", m, h)

            printNumber("R", r, h)

            currentNumber = currentNumber
                .multiply(m)
                .add(r)

            printNumber(
                "Reconstructed N",
                currentNumber
            )
        }
    }

    // ==================================================
    // RESTORE ORIGINAL BYTES
    // ==================================================

    println("\n========== RESTORE BYTES ==========")

    val activeByteCount =
        data.originalByteCount - data.leadingZeroCount

    require(currentNumber.bitLength() <= activeByteCount * 8) {
        "Decoded number exceeds original byte size."
    }

    val positiveBytes =
        MutableList(data.originalByteCount) { 0 }

    for (index in 0 until activeByteCount) {

        val shift = (activeByteCount - 1 - index) * 8

        val value = currentNumber
            .shiftRight(shift)
            .and(BYTE_MASK)
            .toInt()

        positiveBytes[data.leadingZeroCount + index] = value
    }

    val originalBytes = ByteArray(data.originalByteCount) { index ->

        (positiveBytes[index] - 128).toByte()
    }

    println("Positive Bytes : $positiveBytes")

    println("Original Bytes : ${originalBytes.toList()}")

    return originalBytes
}

// ==================================================
// TEST
// ==================================================

fun runTest(input: ByteArray) {

    println("\n\n########################################")
    println("              COMPRESSION TEST")
    println("########################################")

    println("Input : ${input.toList()}")

    val encoded = encode(input)

    printEncodedFormat(encoded)

    val decoded = decode(encoded)

    println("\n========== TEST RESULT ==========")

    println("Original : ${input.toList()}")

    println("Decoded  : ${decoded.toList()}")

    println("Match    : ${input.contentEquals(decoded)}")

    val originalBits = input.size * 8

    val encodedBits = calculatePayloadBits(encoded)

    println("\nOriginal Bits : $originalBits")

    println("Encoded Bits  : $encodedBits")

    println("Difference    : ${originalBits - encodedBits}")
}

// ==================================================
// MAIN
// ==================================================

fun main() {

    // Test 1: Shared at Loop 2
    val test8 = byteArrayOf(
        127, 1, 127, 127,
        127, 64, 127, 120
    )

    // Test 2: 16 Byte input
    val test16 = byteArrayOf(
        127, 127, 127, 127,
        127, 127, 127, 127,
        127, 127, 127, 127,
        127, 127, 127, 127
    )

    runTest(test8)

    runTest(test16)
}
