package com.example.kotlinconsole

import java.math.BigInteger

fun toBinary(
    value: BigInteger,
    minWidth: Int = 0
): String {
    val binary = value.toString(2)

    return if (binary.length < minWidth) {
        binary.padStart(minWidth, '0')
    } else {
        binary
    }
}

fun runCompressionTest(inputData: ByteArray) {

    println("================================")
    println("Original Data")
    println("================================")
    println(inputData.joinToString { (it.toInt() and 0xFF).toString() })

    // Step 1: Remove leading zero bytes
    var zeroCount = 0

    while (
        zeroCount < inputData.size &&
        inputData[zeroCount].toInt() == 0
    ) {
        zeroCount++
    }

    val activeBytes = inputData.copyOfRange(
        zeroCount,
        inputData.size
    )

    println("\nLeading Zero Count: $zeroCount")
    println("Active Bytes: ${activeBytes.size}")

    if (activeBytes.isEmpty()) {
        println("All bytes are zero.")
        return
    }

    // Step 2: Convert active bytes to BigInteger
    var currentNumber = BigInteger(1, activeBytes)

    var currentByteCount = activeBytes.size
    var loopCount = 0

    println("\n================================")
    println("Initial Number")
    println("================================")
    println("Decimal: $currentNumber")
    println("Binary : ${toBinary(currentNumber, currentByteCount * 8)}")

    // Step 3: Loop
    while (loopCount < 20) {

        loopCount++

        println("\n================================")
        println("LOOP $loopCount")
        println("================================")

        val startNumber = currentNumber

        // Active working bit count
        val bitCount = currentByteCount * 8

        // Half bit count
        val halfBitCount = bitCount / 2

        // M = 2^H - 1
        val m = BigInteger.ONE
        .shiftLeft(halfBitCount)
        .subtract(BigInteger.ONE)

        println("Start Number : $startNumber")
        println("Start Binary : ${toBinary(startNumber, bitCount)}")

        println("B = $bitCount")
        println("H = $halfBitCount")
        println("M = $m")
        println("M Binary = ${toBinary(m, halfBitCount)}")

        // Divide
        val result = startNumber.divideAndRemainder(m)

        val quotient = result[0]
        val remainder = result[1]

        println("\nQuotient  : $quotient")
        println("Q Binary  : ${toBinary(quotient)}")

        println("Remainder : $remainder")
        println("R Binary  : ${toBinary(remainder, halfBitCount)}")

        // Combine Quotient + Remainder
        val combined = quotient
        .shiftLeft(halfBitCount)
        .or(remainder)

        println("\nEnd Number : $combined")
        println("End Binary : ${toBinary(combined)}")

        // Check whether the number actually became smaller
        if (combined.bitLength() >= startNumber.bitLength()) {
            println("\nSTOP: No further bit-length reduction.")
            break
        }

        // Prepare next loop
        currentNumber = combined
        currentByteCount = (combined.bitLength() + 7) / 8

        println("Next Active Bytes: $currentByteCount")
    }

    println("\n================================")
    println("TEST FINISHED")
    println("================================")
}

fun main() {

    val inputData = byteArrayOf(
        0, 0, 0, 0,
        10, 20, 30, 40
    )

    runCompressionTest(inputData)
}

// Quotient  : 2580
// Q Binary  : 1010 0001 0100 → 1,4,1,2
// Remainder : 10300
// R Binary  : 0010 1000 0011 1100 → 1,5,-3,2

// Quotient  : 2130706432
// Q Binary  : 111 1111 0000 0000 0000 0000 0000 0000 → -6,24
// Remainder : 2299 7970 32
// R Binary  : 1000 1001 0001 0100 0001 1110 0010 1000 → 3,2,3,1,5,-3,3,1,3
