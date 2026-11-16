package com.truthlayer.app

import com.truthlayer.app.radio.TelephonyParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TelephonyParserTest {

    @Test
    fun testSanitizeSentinel_withMaxInt_returnsNull() {
        val result = TelephonyParser.sanitizeSentinel(Int.MAX_VALUE)
        assertNull(result)
    }

    @Test
    fun testSanitizeSentinel_withMinInt_returnsNull() {
        val result = TelephonyParser.sanitizeSentinel(Int.MIN_VALUE)
        assertNull(result)
    }

    @Test
    fun testSanitizeSentinel_withValidRsrp_returnsValue() {
        val rsrp = -95
        val result = TelephonyParser.sanitizeSentinel(rsrp)
        assertEquals(-95, result)
    }

    @Test
    fun testSanitizeSentinel_withValidRsrq_returnsValue() {
        val rsrq = -11
        val result = TelephonyParser.sanitizeSentinel(rsrq)
        assertEquals(-11, result)
    }
}
