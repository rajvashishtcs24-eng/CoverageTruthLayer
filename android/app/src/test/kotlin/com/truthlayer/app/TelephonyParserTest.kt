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
    fun testSanitizeSentinel_withZero_whenZeroDisallowed_returnsNull() {
        val result = TelephonyParser.sanitizeSentinel(0, allowZero = false)
        assertNull(result)
    }

    @Test
    fun testSanitizeSentinel_withZero_whenZeroAllowed_returnsZero() {
        val result = TelephonyParser.sanitizeSentinel(0, allowZero = true)
        assertEquals(0, result)
    }

    @Test
    fun testSanitizeLteRsrp_validRange() {
        assertEquals(-95, TelephonyParser.sanitizeLteRsrp(-95))
        assertEquals(-80, TelephonyParser.sanitizeLteRsrp(-80))
        assertEquals(-140, TelephonyParser.sanitizeLteRsrp(-140))
        assertEquals(-44, TelephonyParser.sanitizeLteRsrp(-44))
    }

    @Test
    fun testSanitizeLteRsrp_invalidOrSentinel() {
        assertNull("Zero must not be treated as a valid RSRP", TelephonyParser.sanitizeLteRsrp(0))
        assertNull("Positive values are invalid for RSRP", TelephonyParser.sanitizeLteRsrp(10))
        assertNull("Values above -44 dBm are invalid for RSRP", TelephonyParser.sanitizeLteRsrp(-30))
        assertNull("Values below -140 dBm are invalid for RSRP", TelephonyParser.sanitizeLteRsrp(-150))
        assertNull("Int.MAX_VALUE sentinel must be null", TelephonyParser.sanitizeLteRsrp(Int.MAX_VALUE))
    }

    @Test
    fun testSanitizeLteRsrq_validRange() {
        assertEquals(-11, TelephonyParser.sanitizeLteRsrq(-11))
        assertEquals(-20, TelephonyParser.sanitizeLteRsrq(-20))
        assertEquals(-3, TelephonyParser.sanitizeLteRsrq(-3))
    }

    @Test
    fun testSanitizeLteRsrq_invalidOrSentinel() {
        assertNull("Zero must not be treated as a default RSRQ", TelephonyParser.sanitizeLteRsrq(0))
        assertNull("Values above -3 dB are invalid for RSRQ", TelephonyParser.sanitizeLteRsrq(0))
        assertNull("Values below -20 dB are invalid for RSRQ", TelephonyParser.sanitizeLteRsrq(-25))
        assertNull("Int.MAX_VALUE sentinel must be null", TelephonyParser.sanitizeLteRsrq(Int.MAX_VALUE))
    }

    @Test
    fun testSanitizeLteRssnr_validAndSentinel() {
        // RSSNR is in 0.1 dB units (-200 to +300 = -20.0 to +30.0 dB)
        assertEquals(100, TelephonyParser.sanitizeLteRssnr(100))
        assertEquals(0, TelephonyParser.sanitizeLteRssnr(0)) // 0.0 dB SNR is valid
        assertEquals(-50, TelephonyParser.sanitizeLteRssnr(-50))
        assertNull("Int.MAX_VALUE sentinel must be null", TelephonyParser.sanitizeLteRssnr(Int.MAX_VALUE))
        assertNull("Out of range RSSNR must be null", TelephonyParser.sanitizeLteRssnr(500))
    }

    @Test
    fun testSanitize5G_NrMetrics() {
        // SS-RSRP (-156 to -31)
        assertEquals(-88, TelephonyParser.sanitizeNrSsRsrp(-88))
        assertNull(TelephonyParser.sanitizeNrSsRsrp(0))
        assertNull(TelephonyParser.sanitizeNrSsRsrp(Int.MAX_VALUE))

        // SS-RSRQ (-43 to 20)
        assertEquals(-12, TelephonyParser.sanitizeNrSsRsrq(-12))
        assertNull(TelephonyParser.sanitizeNrSsRsrq(Int.MAX_VALUE))

        // SS-SINR (-23 to 40)
        assertEquals(15, TelephonyParser.sanitizeNrSsSinr(15))
        assertNull(TelephonyParser.sanitizeNrSsSinr(Int.MAX_VALUE))
    }
}
