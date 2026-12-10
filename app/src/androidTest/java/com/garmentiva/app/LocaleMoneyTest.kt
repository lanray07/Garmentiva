package com.garmentiva.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class LocaleMoneyTest {
    @Test fun frenchDecimalInputUsesComma() { assertEquals(BigDecimal("15.50"), parseAmount("15,50", Locale.FRANCE)) }
    @Test fun englishDecimalInputUsesPoint() { assertEquals(BigDecimal("15.50"), parseAmount("15.50", Locale.UK)) }
    @Test fun ambiguousGroupingIsRejected() { try { parseAmount("1,000.00", Locale.UK); fail("Grouping accepted") } catch (_: IllegalArgumentException) { } }
    @Test fun yenDisplayHasNoFractionalPart() { assertFalse(money("100", "JPY", Locale.UK).contains(".00")) }
}
