package com.calculator.app

import com.calculator.app.data.repository.CurrencyLocationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrencyLocationHelperTest {

    @Test
    fun `countryCodeToCurrencyCode resolves major supported countries`() {
        assertEquals("INR", CurrencyLocationHelper.countryCodeToCurrencyCode("IN"))
        assertEquals("INR", CurrencyLocationHelper.countryCodeToCurrencyCode(" in "))
        assertEquals("USD", CurrencyLocationHelper.countryCodeToCurrencyCode("US"))
        assertEquals("GBP", CurrencyLocationHelper.countryCodeToCurrencyCode("gb"))
        assertEquals("JPY", CurrencyLocationHelper.countryCodeToCurrencyCode("JP"))
        assertEquals("AED", CurrencyLocationHelper.countryCodeToCurrencyCode("AE"))
        assertEquals("EUR", CurrencyLocationHelper.countryCodeToCurrencyCode("DE"))
    }

    @Test
    fun `countryCodeToCurrencyCode returns null for invalid or blank country codes`() {
        assertNull(CurrencyLocationHelper.countryCodeToCurrencyCode(null))
        assertNull(CurrencyLocationHelper.countryCodeToCurrencyCode(""))
        assertNull(CurrencyLocationHelper.countryCodeToCurrencyCode("   "))
        assertNull(CurrencyLocationHelper.countryCodeToCurrencyCode("IND"))
        assertNull(CurrencyLocationHelper.countryCodeToCurrencyCode("12"))
    }
}
