
import java.math.BigInteger

fun toBinary(
    value: BigInteger,
    minWidth: Int = 0
): String {
    val binary = value.toString(2)

    return binary.padStart(
        maxOf(binary.length, minWidth),
        '0'
    )
}

fun bitLength(value: BigInteger): Int {
    return value.bitLength()
}

fun runCompressionTest(inputData: ByteArray) {

    println("================================")
    println("ORIGINAL DATA")
    println("================================")

    println(inputData.joinToString {
            (it.toInt() and 0xFF).toString()
    })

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

    // Step 2: Convert bytes to BigInteger
    val originalNumber = BigInteger(1, activeBytes)

    var currentNumber = originalNumber
    var currentByteCount = activeBytes.size

    val remainders = ArrayList<BigInteger>()
    val divisors = ArrayList<BigInteger>()

    var loopCount = 0

    println("\nInitial Number: $currentNumber")
    println("Initial Binary: ${toBinary(currentNumber)}")
    println("Initial Bits: ${bitLength(currentNumber)}")

    // Step 3: Repeated division
    while (currentNumber > BigInteger.ZERO && loopCount < 100) {

        loopCount++

        println("\n================================")
        println("LOOP $loopCount")
        println("================================")

        val startNumber = currentNumber
        val startBits = bitLength(startNumber)

        // Calculate active bit width
        val bitCount = currentByteCount * 8
        val halfBitCount = bitCount / 2

        // M = 2^H - 1
        val m = BigInteger.ONE
        .shiftLeft(halfBitCount)
        .subtract(BigInteger.ONE)

        // Divide
        val result = startNumber.divideAndRemainder(m)

        val quotient = result[0]
        val remainder = result[1]

        println("Start Number : $startNumber")
        println("Start Bits   : $startBits")
        println("B            : $bitCount")
        println("H            : $halfBitCount")
        println("M            : $m")

        println("\nQuotient     : $quotient")
        println("Q Binary     : ${toBinary(quotient)}")
        println("Q Bits       : ${bitLength(quotient)}")

        println("\nRemainder    : $remainder")
        println("R Binary     : ${toBinary(remainder)}")
        println("R Bits       : ${bitLength(remainder)}")

        // Save remainder and divisor
        remainders.add(remainder)
        divisors.add(m)

        println("\nSaved Remainder Count: ${remainders.size}")

        // Quotient becomes next input
        currentNumber = quotient

        if (quotient == BigInteger.ZERO) {
            println("\nQuotient is zero. Loop finished.")
            break
        }

        // Update active byte count
        currentByteCount = (quotient.bitLength() + 7) / 8

        println("\nNext Input: $currentNumber")
        println("Next Active Bytes: $currentByteCount")

        // Stop if division cannot reduce the number
        if (quotient >= startNumber) {
            println("\nSTOP: Quotient did not decrease.")
            break
        }
    }

    // Step 4: Reconstruct original number
    println("\n================================")
    println("DECODE TEST")
    println("================================")

    var decodedNumber = BigInteger.ZERO

    for (i in remainders.indices.reversed()) {

        decodedNumber = decodedNumber
        .multiply(divisors[i])
        .add(remainders[i])

        println("Decode Step ${i + 1}: $decodedNumber")
    }

    println("\nOriginal Number: $originalNumber")
    println("Decoded Number : $decodedNumber")
    println("Match          : ${originalNumber == decodedNumber}")

    // Step 5: Estimate storage
    val quotientBits = if (currentNumber == BigInteger.ZERO) {
        0
    } else {
        currentNumber.bitLength()
    }

    val remainderBits = remainders.sumOf {
        it.bitLength()
    }

    val totalBits = quotientBits + remainderBits

    println("\n================================")
    println("BIT SUMMARY")
    println("================================")

    println("Final Quotient Bits : $quotientBits")
    println("Remainder Bits      : $remainderBits")
    println("Total Data Bits     : $totalBits")
    println("Original Data Bits  : ${activeBytes.size * 8}")

    println("Saved Bits          : ${(activeBytes.size * 8) - totalBits}")
}

fun main() {

    val inputData = byteArrayOf(
        -128, 0, 0, 0,
        127, 127, -127, 127
    )

    runCompressionTest(inputData)
}
// 10300,30,10 →10 1000 0011 1100{ 5(101), 1(1), 1(1)},1 1110,1010
