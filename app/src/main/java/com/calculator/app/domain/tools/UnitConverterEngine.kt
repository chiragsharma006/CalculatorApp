package com.calculator.app.domain.tools

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat

object UnitConverterEngine {

    const val GROUP_METRIC = "Metric Units"
    const val GROUP_IMPERIAL = "Imperial Units"

    private data class CurrencySpec(
        val code: String,
        val name: String,
        val symbol: String,
        val defaultRateToUsd: Double
    )

    private val CURRENCY_SPECS = listOf(
        // Popular currencies first (keeps default US Dollar -> Euro pair on open)
        CurrencySpec("USD", "US Dollar", "$", 1.0),
        CurrencySpec("EUR", "Euro", "€", 0.894),
        CurrencySpec("GBP", "British Pound", "£", 0.749),
        CurrencySpec("INR", "Indian Rupee", "₹", 95.27),
        CurrencySpec("JPY", "Japanese Yen", "¥", 155.20),
        CurrencySpec("CAD", "Canadian Dollar", "CA$", 1.37),
        CurrencySpec("AUD", "Australian Dollar", "A$", 1.52),
        CurrencySpec("CHF", "Swiss Franc", "CHF", 0.91),
        CurrencySpec("CNY", "Chinese Yuan", "¥", 7.24),
        CurrencySpec("AED", "UAE Dirham", "AED", 3.67),
        CurrencySpec("SGD", "Singapore Dollar", "S$", 1.35),
        CurrencySpec("SAR", "Saudi Riyal", "SAR", 3.75),
        CurrencySpec("NZD", "New Zealand Dollar", "NZ$", 1.68),
        CurrencySpec("ZAR", "South African Rand", "R", 18.25),
        CurrencySpec("BRL", "Brazilian Real", "R$", 5.45),
        // World currencies (alphabetical)
        CurrencySpec("DZD", "Algerian Dinar", "DZD", 134.0),
        CurrencySpec("ARS", "Argentine Peso", "ARS", 1020.0),
        CurrencySpec("BHD", "Bahrain Dinar", "BHD", 0.376),
        CurrencySpec("BDT", "Bangladeshi Taka", "৳", 119.5),
        CurrencySpec("BYN", "Belarus Ruble", "BYN", 3.27),
        CurrencySpec("BND", "Brunei Ringgit", "B$", 1.35),
        CurrencySpec("BGN", "Bulgarian Lev", "лв", 1.75),
        CurrencySpec("KHR", "Cambodian Riel", "៛", 4050.0),
        CurrencySpec("CLP", "Chilean Peso", "CLP$", 980.0),
        CurrencySpec("COP", "Colombian Peso", "COP$", 4350.0),
        CurrencySpec("CRC", "Costa Rican Colon", "₡", 510.0),
        CurrencySpec("CZK", "Czech Crown", "Kč", 24.0),
        CurrencySpec("DKK", "Danish Krone", "kr", 7.05),
        CurrencySpec("EGP", "Egyptian Pound", "E£", 49.5),
        CurrencySpec("HKD", "Hong Kong Dollar", "HK$", 7.78),
        CurrencySpec("HUF", "Hungarian Forint", "Ft", 390.0),
        CurrencySpec("ISK", "Icelandic Krona", "ISK", 138.0),
        CurrencySpec("IDR", "Indonesian Rupiah", "Rp", 15900.0),
        CurrencySpec("IRR", "Iranian Rial", "IRR", 42100.0),
        CurrencySpec("IQD", "Iraqi Dinar", "IQD", 1310.0),
        CurrencySpec("ILS", "Israel New Shekel", "₪", 3.65),
        CurrencySpec("JOD", "Jordanian Dinar", "JOD", 0.709),
        CurrencySpec("KZT", "Kazakhstani Tenge", "₸", 520.0),
        CurrencySpec("KES", "Kenya Shilling", "KES", 129.0),
        CurrencySpec("KWD", "Kuwaiti Dinar", "KWD", 0.308),
        CurrencySpec("MMK", "Kyat (Myanmar)", "MMK", 2100.0),
        CurrencySpec("LAK", "Lao Kip", "₭", 21900.0),
        CurrencySpec("LBP", "Lebanese Pound", "LBP", 89500.0),
        CurrencySpec("MOP", "Macau Pataca", "MOP", 8.01),
        CurrencySpec("MYR", "Malaysian Ringgit", "RM", 4.45),
        CurrencySpec("MXN", "Mexican Peso", "MX$", 20.2),
        CurrencySpec("MDL", "Moldovan Leu", "MDL", 18.3),
        CurrencySpec("MAD", "Moroccan Dirham", "MAD", 10.0),
        CurrencySpec("NGN", "Nigerian Naira", "₦", 1550.0),
        CurrencySpec("NPR", "Nepalese Rupee", "रू", 136.0),
        CurrencySpec("TWD", "New Taiwan Dollar", "NT$", 32.5),
        CurrencySpec("NOK", "Norwegian Krone", "kr", 11.2),
        CurrencySpec("OMR", "Omani Rial", "OMR", 0.385),
        CurrencySpec("PKR", "Pakistani Rupee", "Rs", 278.0),
        CurrencySpec("PHP", "Philippine Peso", "₱", 58.5),
        CurrencySpec("PLN", "Polish Zloty", "zł", 4.08),
        CurrencySpec("QAR", "Qatari Riyal", "QAR", 3.64),
        CurrencySpec("RON", "Romanian Leu", "lei", 4.75),
        CurrencySpec("RUB", "Russian Ruble", "₽", 100.0),
        CurrencySpec("KRW", "South Korean Won", "₩", 1450.0),
        CurrencySpec("LKR", "Sri Lanka Rupee", "Rs", 292.0),
        CurrencySpec("SEK", "Swedish Krona", "kr", 11.0),
        CurrencySpec("SYP", "Syrian Pound", "SYP", 13000.0),
        CurrencySpec("TZS", "Tanzania Shilling", "TZS", 2650.0),
        CurrencySpec("THB", "Thai Baht", "฿", 34.2),
        CurrencySpec("TND", "Tunisian Dinar", "TND", 3.15),
        CurrencySpec("TRY", "Turkish Lira", "₺", 35.0),
        CurrencySpec("UGX", "Uganda Shilling", "UGX", 3680.0),
        CurrencySpec("UAH", "Ukrainian Hryvnia", "₴", 41.8),
        CurrencySpec("UZS", "Uzbekistani Som", "UZS", 12850.0),
        CurrencySpec("VND", "Vietnamese Dong", "₫", 25400.0),
        CurrencySpec("ZMW", "Zambian Kwacha", "ZMW", 27.5)
    )

    val DEFAULT_CURRENCY_RATES: Map<String, Double> =
        CURRENCY_SPECS.associate { it.code to it.defaultRateToUsd }

    fun defaultUnitIds(category: UnitCategory): Pair<String, String> = when (category) {
        UnitCategory.CURRENCY -> "USD" to "EUR"
        UnitCategory.LENGTH -> "m" to "km"
        UnitCategory.AREA -> "sq_m" to "sq_ft"
        UnitCategory.VOLUME -> "l" to "ml"
        UnitCategory.WEIGHT -> "kg" to "g"
        UnitCategory.TEMPERATURE -> "c" to "f"
        UnitCategory.SPEED -> "km_h" to "mph"
        UnitCategory.PRESSURE -> "bar" to "psi"
        UnitCategory.POWER -> "w" to "kw"
        UnitCategory.DATA_STORAGE -> "MB" to "GB"
        UnitCategory.DATA_SPEED -> "mbps" to "mb_s"
    }

    fun getUnitsForCategory(
        category: UnitCategory,
        customCurrencyRates: Map<String, Double>? = null
    ): List<UnitItem> {
        val raw = when (category) {
            UnitCategory.CURRENCY -> CURRENCY_SPECS.map { spec ->
                UnitItem(
                    id = spec.code,
                    name = spec.name,
                    symbol = spec.symbol,
                    ratioToBase = customCurrencyRates?.get(spec.code) ?: spec.defaultRateToUsd
                )
            }
            UnitCategory.LENGTH -> listOf(
                UnitItem("m", "Meter", "m", 1.0, GROUP_METRIC),
                UnitItem("km", "Kilometer", "km", 1000.0, GROUP_METRIC),
                UnitItem("dm", "Decimeter", "dm", 0.1, GROUP_METRIC),
                UnitItem("cm", "Centimeter", "cm", 0.01, GROUP_METRIC),
                UnitItem("mm", "Millimeter", "mm", 0.001, GROUP_METRIC),
                UnitItem("um", "Micrometer", "µm", 1e-6, GROUP_METRIC),
                UnitItem("nm", "Nanometer", "nm", 1e-9, GROUP_METRIC),
                UnitItem("pm", "Picometer", "pm", 1e-12, GROUP_METRIC),
                UnitItem("ld", "Lunar Distance", "LD", 384400000.0, GROUP_METRIC),
                UnitItem("au", "Astronomical Unit", "AU", 149597870700.0, GROUP_METRIC),
                UnitItem("ly", "Light Year", "ly", 9.4607304725808e15, GROUP_METRIC),
                UnitItem("pc", "Parsec", "pc", 3.0856775814913673e16, GROUP_METRIC),
                UnitItem("mi", "Mile", "mi", 1609.344, GROUP_IMPERIAL),
                UnitItem("yd", "Yard", "yd", 0.9144, GROUP_IMPERIAL),
                UnitItem("ft", "Foot", "ft", 0.3048, GROUP_IMPERIAL),
                UnitItem("in", "Inch", "in", 0.0254, GROUP_IMPERIAL),
                UnitItem("nmi", "Nautical Mile", "nmi", 1852.0, GROUP_IMPERIAL),
                UnitItem("fathom", "Fathom", "fm", 1.8288, GROUP_IMPERIAL),
                UnitItem("furlong", "Furlong", "fur", 201.168, GROUP_IMPERIAL)
            )
            UnitCategory.AREA -> listOf(
                UnitItem("sq_m", "Square Meter", "m²", 1.0, GROUP_METRIC),
                UnitItem("sq_km", "Square Kilometer", "km²", 1000000.0, GROUP_METRIC),
                UnitItem("sq_dm", "Square Decimeter", "dm²", 0.01, GROUP_METRIC),
                UnitItem("sq_cm", "Square Centimeter", "cm²", 0.0001, GROUP_METRIC),
                UnitItem("sq_mm", "Square Millimeter", "mm²", 0.000001, GROUP_METRIC),
                UnitItem("are", "Are", "ar", 100.0, GROUP_METRIC),
                UnitItem("hectare", "Hectare", "ha", 10000.0, GROUP_METRIC),
                UnitItem("sq_mi", "Square Mile", "mi²", 2589988.110336, GROUP_IMPERIAL),
                UnitItem("sq_rd", "Square Rod", "rd²", 25.29285264, GROUP_IMPERIAL),
                UnitItem("sq_yd", "Square Yard", "yd²", 0.83612736, GROUP_IMPERIAL),
                UnitItem("sq_ft", "Square Foot", "ft²", 0.09290304, GROUP_IMPERIAL),
                UnitItem("sq_in", "Square Inch", "in²", 0.00064516, GROUP_IMPERIAL),
                UnitItem("acre", "Acre", "ac", 4046.8564224, GROUP_IMPERIAL)
            )
            UnitCategory.VOLUME -> listOf(
                UnitItem("l", "Liter", "l", 1.0, GROUP_METRIC),
                UnitItem("ml", "Milliliter", "ml", 0.001, GROUP_METRIC),
                UnitItem("cl", "Centiliter", "cl", 0.01, GROUP_METRIC),
                UnitItem("dl", "Deciliter", "dl", 0.1, GROUP_METRIC),
                UnitItem("hl", "Hectoliter", "hl", 100.0, GROUP_METRIC),
                UnitItem("cu_m", "Cubic Meter", "m³", 1000.0, GROUP_METRIC),
                UnitItem("cu_dm", "Cubic Decimeter", "dm³", 1.0, GROUP_METRIC),
                UnitItem("cu_cm", "Cubic Centimeter", "cm³", 0.001, GROUP_METRIC),
                UnitItem("cu_mm", "Cubic Millimeter", "mm³", 0.000001, GROUP_METRIC),
                UnitItem("cu_ft", "Cubic Foot", "ft³", 28.316846592, GROUP_IMPERIAL),
                UnitItem("cu_yd", "Cubic Yard", "yd³", 764.554857984, GROUP_IMPERIAL),
                UnitItem("cu_in", "Cubic Inch", "in³", 0.016387064, GROUP_IMPERIAL),
                UnitItem("acre_ft", "Acre-foot", "af³", 1233481.83754752, GROUP_IMPERIAL),
                UnitItem("gal_us", "US Gallon", "US gal", 3.785411784, GROUP_IMPERIAL),
                UnitItem("gal_uk", "UK Gallon", "UK gal", 4.54609, GROUP_IMPERIAL),
                UnitItem("qt_us", "US Quart", "qt", 0.946352946, GROUP_IMPERIAL),
                UnitItem("pt_us", "US Pint", "pt", 0.473176473, GROUP_IMPERIAL),
                UnitItem("cup_us", "US Cup", "cup", 0.2365882365, GROUP_IMPERIAL),
                UnitItem("fl_oz_us", "US Fluid Ounce", "US fl oz", 0.0295735295625, GROUP_IMPERIAL),
                UnitItem("fl_oz_uk", "UK Fluid Ounce", "UK fl oz", 0.0284130625, GROUP_IMPERIAL)
            )
            UnitCategory.WEIGHT -> listOf(
                UnitItem("kg", "Kilogram", "kg", 1.0, GROUP_METRIC),
                UnitItem("g", "Gram", "g", 0.001, GROUP_METRIC),
                UnitItem("mg", "Milligram", "mg", 0.000001, GROUP_METRIC),
                UnitItem("ug", "Microgram", "µg", 1e-9, GROUP_METRIC),
                UnitItem("q", "Quintal", "q", 100.0, GROUP_METRIC),
                UnitItem("ton", "Tonne", "t", 1000.0, GROUP_METRIC),
                UnitItem("carat", "Carat", "ct", 0.0002, GROUP_METRIC),
                UnitItem("lb", "Pound", "lb", 0.45359237, GROUP_IMPERIAL),
                UnitItem("oz", "Ounce", "oz", 0.028349523125, GROUP_IMPERIAL),
                UnitItem("stone", "Stone", "st", 6.35029318, GROUP_IMPERIAL),
                UnitItem("grain", "Grain", "gr", 0.00006479891, GROUP_IMPERIAL),
                UnitItem("dram", "Dram", "dr", 0.0017718451953125, GROUP_IMPERIAL),
                UnitItem("short_cwt", "Short Hundredweight", "sh cwt", 45.359237, GROUP_IMPERIAL),
                UnitItem("long_cwt", "Long Hundredweight", "lg cwt", 50.80234544, GROUP_IMPERIAL),
                UnitItem("short_ton", "Short Ton", "st", 907.18474, GROUP_IMPERIAL),
                UnitItem("long_ton", "Long Ton", "lt", 1016.0469088, GROUP_IMPERIAL)
            )
            UnitCategory.TEMPERATURE -> listOf(
                UnitItem("c", "Degree Celsius", "°C", 1.0),
                UnitItem("f", "Degree Fahrenheit", "°F", 1.0),
                UnitItem("k", "Kelvin", "K", 1.0),
                UnitItem("r", "Degree Rankine", "°R", 1.0),
                UnitItem("re", "Degree Reaumur", "°Re", 1.0)
            )
            UnitCategory.SPEED -> listOf(
                UnitItem("m_s", "Meter/second", "m/s", 1.0),
                UnitItem("km_h", "Kilometer/hour", "km/h", 1.0 / 3.6),
                UnitItem("km_s", "Kilometer/second", "km/s", 1000.0),
                UnitItem("mph", "Mile/hour", "mph", 0.44704),
                UnitItem("knot", "Knot", "kn", 0.5144444444444445),
                UnitItem("ft_s", "Feet/second", "ft/s", 0.3048),
                UnitItem("in_s", "Inch/second", "in/s", 0.0254),
                UnitItem("mach", "Mach", "Ma", 340.3),
                UnitItem("c", "Speed of Light", "c", 299792458.0)
            )
            UnitCategory.PRESSURE -> listOf(
                UnitItem("pa", "Pascal", "Pa", 1.0),
                UnitItem("hpa", "Hectopascal", "hPa", 100.0),
                UnitItem("kpa", "Kilopascal", "kPa", 1000.0),
                UnitItem("mpa", "Megapascal", "MPa", 1000000.0),
                UnitItem("bar", "Bar", "bar", 100000.0),
                UnitItem("mbar", "Millibar", "mbar", 100.0),
                UnitItem("psi", "Pounds/sq inch", "psi", 6894.757293168361),
                UnitItem("psf", "Pounds/sq foot", "psf", 47.88025898033584),
                UnitItem("atm", "Standard Atmosphere", "atm", 101325.0),
                UnitItem("torr", "Millimeter of Mercury", "mmHg", 133.322387415),
                UnitItem("inhg", "Inch of Mercury", "inHg", 3386.388640341),
                UnitItem("mmh2o", "Millimeter of Water", "mmH2O", 9.80665),
                UnitItem("kgf_cm2", "Kilogram-force/cm²", "kgf/cm²", 98066.5),
                UnitItem("kgf_m2", "Kilogram-force/m²", "kgf/m²", 9.80665)
            )
            UnitCategory.POWER -> listOf(
                UnitItem("w", "Watt", "W", 1.0),
                UnitItem("kw", "Kilowatt", "kW", 1000.0),
                UnitItem("mw", "Megawatt", "MW", 1000000.0),
                UnitItem("j_s", "Joule/second", "J/s", 1.0),
                UnitItem("nm_s", "Newton-meter/second", "N·m/s", 1.0),
                UnitItem("hp", "Imperial Horsepower", "hp", 745.6998715822702),
                UnitItem("hp_metric", "Metric Horsepower", "PS", 735.49875),
                UnitItem("kgm_s", "Kilogram-meter/second", "kg·m/s", 9.80665),
                UnitItem("kcal_s", "Kilocalorie/second", "kcal/s", 4186.8),
                UnitItem("btu_s", "BTU/second", "Btu/s", 1055.05585262),
                UnitItem("btu_h", "BTU/hour", "BTU/h", 0.2930710701722222),
                UnitItem("ft_lb_s", "Foot-pound/second", "ft·lb/s", 1.3558179483314004)
            )
            UnitCategory.DATA_STORAGE -> listOf(
                UnitItem("b", "Bit", "b", 0.125),
                UnitItem("B", "Byte", "B", 1.0),
                UnitItem("kb", "Kilobit (kb)", "kb", 125.0),
                UnitItem("KB", "Kilobyte (KB)", "KB", 1000.0),
                UnitItem("KiB", "Kibibyte (binary)", "KiB", 1024.0),
                UnitItem("mb", "Megabit (mb / Mb)", "Mb", 125000.0),
                UnitItem("MB", "Megabyte (MB)", "MB", 1000000.0),
                UnitItem("MiB", "Mebibyte (binary)", "MiB", 1048576.0),
                UnitItem("gb", "Gigabit (gb / Gb)", "Gb", 125000000.0),
                UnitItem("GB", "Gigabyte (GB)", "GB", 1000000000.0),
                UnitItem("GiB", "Gibibyte (binary)", "GiB", 1073741824.0),
                UnitItem("tb", "Terabit (tb / Tb)", "Tb", 125000000000.0),
                UnitItem("TB", "Terabyte (TB)", "TB", 1000000000000.0),
                UnitItem("TiB", "Tebibyte (binary)", "TiB", 1099511627776.0),
                UnitItem("pb", "Petabit (pb / Pb)", "Pb", 125000000000000.0),
                UnitItem("PB", "Petabyte (PB)", "PB", 1000000000000000.0),
                UnitItem("PiB", "Pebibyte (binary)", "PiB", 1125899906842624.0)
            )
            UnitCategory.DATA_SPEED -> listOf(
                UnitItem("bps", "Bit per second", "bps", 1.0),
                UnitItem("b_s", "Byte per second", "B/s", 8.0),
                UnitItem("kbps", "Kilobit per sec (kbps)", "Kbps", 1000.0),
                UnitItem("kb_s", "Kilobyte per sec (KB/s)", "KB/s", 8000.0),
                UnitItem("kibps", "Kibibit per sec", "Kibps", 1024.0),
                UnitItem("kib_s", "Kibibyte per sec", "KiB/s", 8192.0),
                UnitItem("mbps", "Megabit per sec (mbps)", "Mbps", 1000000.0),
                UnitItem("mb_s", "Megabyte per sec (MB/s)", "MB/s", 8000000.0),
                UnitItem("mibps", "Mebibit per sec", "Mibps", 1048576.0),
                UnitItem("mib_s", "Mebibyte per sec", "MiB/s", 8388608.0),
                UnitItem("gbps", "Gigabit per sec (Gbps)", "Gbps", 1000000000.0),
                UnitItem("gb_s", "Gigabyte per sec (GB/s)", "GB/s", 8000000000.0),
                UnitItem("tbps", "Terabit per sec (Tbps)", "Tbps", 1000000000000.0),
                UnitItem("tb_s", "Terabyte per sec (TB/s)", "TB/s", 8000000000000.0)
            )
        }
        return raw.sortedWith(
            compareBy<UnitItem>(
                {
                    when (it.group) {
                        GROUP_METRIC -> 0
                        GROUP_IMPERIAL -> 1
                        else -> 2
                    }
                },
                { it.name.lowercase() }
            )
        )
    }

    fun convert(
        value: Double,
        from: UnitItem,
        to: UnitItem,
        category: UnitCategory
    ): Double {
        if (from.id == to.id) return value

        if (category == UnitCategory.TEMPERATURE) {
            return convertTemperature(value, from.id, to.id)
        }

        if (category == UnitCategory.CURRENCY) {
            // For currency: ratioToBase is relative to USD (1 USD = X Currency)
            // Value in USD = value / from.ratioToBase
            // Target value = (value / from.ratioToBase) * to.ratioToBase
            val usd = value / from.ratioToBase
            return usd * to.ratioToBase
        }

        // Standard units: ratioToBase converts unit to standard SI base unit
        val baseValue = value * from.ratioToBase
        return baseValue / to.ratioToBase
    }

    private fun convertTemperature(value: Double, fromId: String, toId: String): Double {
        // Convert to Celsius first
        val celsius = when (fromId) {
            "c" -> value
            "f" -> (value - 32.0) * (5.0 / 9.0)
            "k" -> value - 273.15
            "r" -> (value * 5.0 / 9.0) - 273.15
            "re" -> value * 1.25
            else -> value
        }

        // Convert Celsius to target
        return when (toId) {
            "c" -> celsius
            "f" -> (celsius * 9.0 / 5.0) + 32.0
            "k" -> celsius + 273.15
            "r" -> (celsius + 273.15) * 9.0 / 5.0
            "re" -> celsius * 0.8
            else -> celsius
        }
    }

    fun formatResult(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "0"
        if (value == 0.0) return "0"

        val absVal = Math.abs(value)
        return when {
            absVal >= 1e9 || (absVal < 1e-4 && absVal > 0) -> {
                val df = DecimalFormat("0.######E0")
                df.format(value)
            }
            absVal >= 1000 -> {
                val bd = BigDecimal(value).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros()
                bd.toPlainString()
            }
            else -> {
                val bd = BigDecimal(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
                bd.toPlainString()
            }
        }
    }
}
