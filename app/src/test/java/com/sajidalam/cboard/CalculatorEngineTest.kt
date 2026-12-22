package com.sajidalam.cboard

import com.sajidalam.cboard.engine.CalculatorEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorEngineTest {

    @Test
    fun basicPrecedenceAndParentheses() {
        val r1 = CalculatorEngine.evaluate("2 + 3 * 4") as CalculatorEngine.CalcResult.Success
        assertEquals("14", r1.formatted)

        val r2 = CalculatorEngine.evaluate("(2 + 3) * 4") as CalculatorEngine.CalcResult.Success
        assertEquals("20", r2.formatted)
    }

    @Test
    fun unicodeOperatorsPowerAndSqrt() {
        val r1 = CalculatorEngine.evaluate("12×5÷3") as CalculatorEngine.CalcResult.Success
        assertEquals("20", r1.formatted)

        val r2 = CalculatorEngine.evaluate("2^8") as CalculatorEngine.CalcResult.Success
        assertEquals("256", r2.formatted)

        val r3 = CalculatorEngine.evaluate("√(81)+9") as CalculatorEngine.CalcResult.Success
        assertEquals("18", r3.formatted)
    }

    @Test
    fun percentageCalculations() {
        val r1 = CalculatorEngine.evaluate("200+10%") as CalculatorEngine.CalcResult.Success
        assertEquals("220", r1.formatted)

        val r2 = CalculatorEngine.evaluate("200-15%") as CalculatorEngine.CalcResult.Success
        assertEquals("170", r2.formatted)

        val r3 = CalculatorEngine.evaluate("400*15%") as CalculatorEngine.CalcResult.Success
        assertEquals("60", r3.formatted)
    }

    @Test
    fun implicitMultiplicationAndUnaryMinus() {
        val r1 = CalculatorEngine.evaluate("2(3+4)") as CalculatorEngine.CalcResult.Success
        assertEquals("14", r1.formatted)

        val r2 = CalculatorEngine.evaluate("-5+12") as CalculatorEngine.CalcResult.Success
        assertEquals("7", r2.formatted)
    }

    @Test
    fun handlesDivisionByZeroAndBadSyntaxSafely() {
        val div0 = CalculatorEngine.evaluate("10/0")
        assertTrue(div0 is CalculatorEngine.CalcResult.Error)

        val bad = CalculatorEngine.evaluate("5++")
        assertTrue(bad is CalculatorEngine.CalcResult.Error)

        val negSqrt = CalculatorEngine.evaluate("√(-4)")
        assertTrue(negSqrt is CalculatorEngine.CalcResult.Error)
    }

    @Test
    fun detectsInlineMathExpressions() {
        val m1 = CalculatorEngine.detectInlineExpression("Bill is 250*18")
        assertNotNull(m1)
        assertEquals("4500", m1?.second)

        val m2 = CalculatorEngine.detectInlineExpression("Discount 15% of 400")
        assertNotNull(m2)
        assertEquals("60", m2?.second)

        val m3 = CalculatorEngine.detectInlineExpression("Hello world")
        assertNull(m3)
    }
}
