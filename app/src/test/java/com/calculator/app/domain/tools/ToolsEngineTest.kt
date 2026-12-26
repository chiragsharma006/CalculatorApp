package com.calculator.app.domain.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ToolsEngineTest {

    @Test
    fun testUnitConverterLength() {
        val meter = UnitItem("m", "Meter", "m", 1.0)
        val km = UnitItem("km", "Kilometer", "km", 1000.0)

        val result = UnitConverterEngine.convert(1500.0, meter, km, UnitCategory.LENGTH)
        assertEquals(1.5, result, 0.0001)

        val ft = UnitItem("ft", "Foot", "ft", 0.3048)
        val inUnit = UnitItem("in", "Inch", "in", 0.0254)
        val inchesInOneFoot = UnitConverterEngine.convert(1.0, ft, inUnit, UnitCategory.LENGTH)
        assertEquals(12.0, inchesInOneFoot, 0.0001)
    }

    @Test
    fun testUnitConverterTemperature() {
        val c = UnitItem("c", "Degree Celsius", "°C", 1.0)
        val f = UnitItem("f", "Degree Fahrenheit", "°F", 1.0)
        val k = UnitItem("k", "Kelvin", "K", 1.0)
        val r = UnitItem("r", "Degree Rankine", "°R", 1.0)
        val re = UnitItem("re", "Degree Reaumur", "°Re", 1.0)

        // 100 C -> 212 F
        val fVal = UnitConverterEngine.convert(100.0, c, f, UnitCategory.TEMPERATURE)
        assertEquals(212.0, fVal, 0.001)

        // 0 C -> 273.15 K
        val kVal = UnitConverterEngine.convert(0.0, c, k, UnitCategory.TEMPERATURE)
        assertEquals(273.15, kVal, 0.001)

        // 0 C -> 491.67 R, 100 C -> 80 Re
        assertEquals(491.67, UnitConverterEngine.convert(0.0, c, r, UnitCategory.TEMPERATURE), 0.001)
        assertEquals(0.0, UnitConverterEngine.convert(491.67, r, c, UnitCategory.TEMPERATURE), 0.001)
        assertEquals(80.0, UnitConverterEngine.convert(100.0, c, re, UnitCategory.TEMPERATURE), 0.001)
        assertEquals(100.0, UnitConverterEngine.convert(80.0, re, c, UnitCategory.TEMPERATURE), 0.001)
    }

    @Test
    fun testExtendedUnitCategoriesCoverage() {
        // Length: 1 fathom = 6 ft, 1 furlong = 220 yd
        val len = UnitConverterEngine.getUnitsForCategory(UnitCategory.LENGTH).associateBy { it.id }
        assertEquals(6.0, UnitConverterEngine.convert(1.0, len.getValue("fathom"), len.getValue("ft"), UnitCategory.LENGTH), 0.0001)
        assertEquals(220.0, UnitConverterEngine.convert(1.0, len.getValue("furlong"), len.getValue("yd"), UnitCategory.LENGTH), 0.0001)

        // Area: 1 hectare = 100 are = 10,000 dm² * 100
        val area = UnitConverterEngine.getUnitsForCategory(UnitCategory.AREA).associateBy { it.id }
        assertEquals(100.0, UnitConverterEngine.convert(1.0, area.getValue("hectare"), area.getValue("are"), UnitCategory.AREA), 0.0001)

        // Volume: 1 hl = 100 L = 100 dm³, 1 UK gal = 160 UK fl oz
        val vol = UnitConverterEngine.getUnitsForCategory(UnitCategory.VOLUME).associateBy { it.id }
        assertEquals(100.0, UnitConverterEngine.convert(1.0, vol.getValue("hl"), vol.getValue("cu_dm"), UnitCategory.VOLUME), 0.0001)
        assertEquals(160.0, UnitConverterEngine.convert(1.0, vol.getValue("gal_uk"), vol.getValue("fl_oz_uk"), UnitCategory.VOLUME), 0.0001)

        // Weight: 1 quintal = 100 kg, 1 short ton = 2000 lb, 1 lb = 7000 gr
        val wt = UnitConverterEngine.getUnitsForCategory(UnitCategory.WEIGHT).associateBy { it.id }
        assertEquals(100.0, UnitConverterEngine.convert(1.0, wt.getValue("q"), wt.getValue("kg"), UnitCategory.WEIGHT), 0.0001)
        assertEquals(2000.0, UnitConverterEngine.convert(1.0, wt.getValue("short_ton"), wt.getValue("lb"), UnitCategory.WEIGHT), 0.0001)
        assertEquals(7000.0, UnitConverterEngine.convert(1.0, wt.getValue("lb"), wt.getValue("grain"), UnitCategory.WEIGHT), 0.001)

        // Speed & Pressure & Power sanity checks
        val spd = UnitConverterEngine.getUnitsForCategory(UnitCategory.SPEED).associateBy { it.id }
        assertEquals(1000.0, UnitConverterEngine.convert(1.0, spd.getValue("km_s"), spd.getValue("m_s"), UnitCategory.SPEED), 0.0001)

        val prs = UnitConverterEngine.getUnitsForCategory(UnitCategory.PRESSURE).associateBy { it.id }
        assertEquals(1.0, UnitConverterEngine.convert(1.0, prs.getValue("hpa"), prs.getValue("mbar"), UnitCategory.PRESSURE), 0.0001)
        assertEquals(1000.0, UnitConverterEngine.convert(1.0, prs.getValue("mpa"), prs.getValue("kpa"), UnitCategory.PRESSURE), 0.0001)

        val pwr = UnitConverterEngine.getUnitsForCategory(UnitCategory.POWER).associateBy { it.id }
        assertEquals(1.0, UnitConverterEngine.convert(1.0, pwr.getValue("j_s"), pwr.getValue("nm_s"), UnitCategory.POWER), 0.0001)

        // Currencies: 72 world currencies supported, alphabetical order, sensible default USD -> EUR pair
        val currencies = UnitConverterEngine.getUnitsForCategory(UnitCategory.CURRENCY)
        assertEquals(72, currencies.size)
        val (defFrom, defTo) = UnitConverterEngine.defaultUnitIds(UnitCategory.CURRENCY)
        assertEquals("USD", defFrom)
        assertEquals("EUR", defTo)
        val curMap = currencies.associateBy { it.id }
        listOf("DZD", "KWD", "PKR", "BDT", "NPR", "LKR", "KRW", "VND", "TRY", "ZMW").forEach { code ->
            assertTrue("Missing currency $code", curMap.containsKey(code))
        }

        // All categories sorted alphabetically within optional Metric / Imperial groups and have valid default pairs
        UnitCategory.entries.forEach { cat ->
            val list = UnitConverterEngine.getUnitsForCategory(cat)
            if (list.any { it.group != null }) {
                val metric = list.filter { it.group == UnitConverterEngine.GROUP_METRIC }
                val imperial = list.filter { it.group == UnitConverterEngine.GROUP_IMPERIAL }
                assertEquals(list.size, metric.size + imperial.size)
                assertEquals(metric + imperial, list)
                assertEquals(metric.map { it.name.lowercase() }.sorted(), metric.map { it.name.lowercase() })
                assertEquals(imperial.map { it.name.lowercase() }.sorted(), imperial.map { it.name.lowercase() })
            } else {
                val names = list.map { it.name.lowercase() }
                assertEquals("Category $cat not sorted alphabetically", names.sorted(), names)
            }
            val (fromId, toId) = UnitConverterEngine.defaultUnitIds(cat)
            assertTrue("Missing default fromId=$fromId in $cat", list.any { it.id == fromId })
            assertTrue("Missing default toId=$toId in $cat", list.any { it.id == toId })
        }
    }

    @Test
    fun testNumberSystemConversions() {
        val resultDec = NumberSystemEngine.convertAll("255", NumberBase.DECIMAL)
        assertEquals("255", resultDec.decimal)
        assertEquals("FF", resultDec.hexadecimal)
        assertEquals("377", resultDec.octal)
        assertEquals("1111 1111", resultDec.binary)

        val resultHex = NumberSystemEngine.convertAll("1A", NumberBase.HEXADECIMAL)
        assertEquals("26", resultHex.decimal)
        assertEquals("1A", resultHex.hexadecimal)
        assertEquals("32", resultHex.octal)
    }

    @Test
    fun testLoanEmi() {
        // Loan of 100,000 at 12% annual for 12 months
        val emiResult = FinanceEngine.calculateLoanEmi(100000.0, 12.0, 12)
        // Standard EMI for 100k @ 12% for 12 mo is ~8884.88
        assertTrue(emiResult.monthlyEmi > 8880.0 && emiResult.monthlyEmi < 8890.0)
        assertTrue(emiResult.totalPayment > 100000.0)
    }

    @Test
    fun testGstCalculation() {
        // Add 18% GST to 1000 -> 180 GST, 1180 Total
        val addGst = FinanceEngine.calculateGst(1000.0, 18.0, isAddGst = true)
        assertEquals(1000.0, addGst.netAmount, 0.001)
        assertEquals(180.0, addGst.gstAmount, 0.001)
        assertEquals(1180.0, addGst.grossAmount, 0.001)
        assertEquals(90.0, addGst.cgstAmount, 0.001)

        // Remove 18% GST from 1180 -> 1000 Net, 180 GST
        val removeGst = FinanceEngine.calculateGst(1180.0, 18.0, isAddGst = false)
        assertEquals(1000.0, removeGst.netAmount, 0.001)
        assertEquals(180.0, removeGst.gstAmount, 0.001)
    }

    @Test
    fun testBmiCalculation() {
        // 70 kg, 175 cm (1.75m) -> BMI ~ 22.86 (Normal)
        val bmi = HealthLifeEngine.calculateBmiMetric(175.0, 70.0)
        assertNotNull(bmi)
        assertEquals(22.86, bmi!!.bmi, 0.05)
        assertEquals(BmiCategory.NORMAL, bmi.category)
    }

    @Test
    fun testAgeCalculation() {
        val birth = LocalDate.of(2000, 1, 1)
        val target = LocalDate.of(2025, 1, 1)
        val age = HealthLifeEngine.calculateAge(birth, target)
        assertNotNull(age)
        assertEquals(25, age!!.years)
        assertEquals(0, age.months)
        assertEquals(0, age.days)
    }

    @Test
    fun testDataStorageConversion() {
        val storageUnits = UnitConverterEngine.getUnitsForCategory(UnitCategory.DATA_STORAGE)
        val mb = storageUnits.first { it.id == "mb" }
        val mB = storageUnits.first { it.id == "MB" }
        val gB = storageUnits.first { it.id == "GB" }
        val byteUnit = storageUnits.first { it.id == "B" }
        val bitUnit = storageUnits.first { it.id == "b" }

        // 8 Megabits (mb) should equal 1 Megabyte (MB)
        val mbToMB = UnitConverterEngine.convert(8.0, from = mb, to = mB, category = UnitCategory.DATA_STORAGE)
        assertEquals(1.0, mbToMB, 0.0001)

        // 1 Megabyte (MB) should equal 8 Megabits (mb)
        val mbToBits = UnitConverterEngine.convert(1.0, from = mB, to = mb, category = UnitCategory.DATA_STORAGE)
        assertEquals(8.0, mbToBits, 0.0001)

        // 1000 MB = 1 GB (decimal)
        val mbToGB = UnitConverterEngine.convert(1000.0, from = mB, to = gB, category = UnitCategory.DATA_STORAGE)
        assertEquals(1.0, mbToGB, 0.0001)

        // 1 Byte = 8 bits
        val byteToBit = UnitConverterEngine.convert(1.0, from = byteUnit, to = bitUnit, category = UnitCategory.DATA_STORAGE)
        assertEquals(8.0, byteToBit, 0.0001)
    }

    @Test
    fun testDataSpeedConversion() {
        val speedUnits = UnitConverterEngine.getUnitsForCategory(UnitCategory.DATA_SPEED)
        val mbps = speedUnits.first { it.id == "mbps" }
        val mB_s = speedUnits.first { it.id == "mb_s" }
        val gbps = speedUnits.first { it.id == "gbps" }

        // 100 Mbps internet speed = 12.5 MB/s download speed
        val downloadSpeed = UnitConverterEngine.convert(100.0, from = mbps, to = mB_s, category = UnitCategory.DATA_SPEED)
        assertEquals(12.5, downloadSpeed, 0.0001)

        // 1 Gbps = 1000 Mbps
        val gigabitSpeed = UnitConverterEngine.convert(1.0, from = gbps, to = mbps, category = UnitCategory.DATA_SPEED)
        assertEquals(1000.0, gigabitSpeed, 0.0001)
    }

    @Test
    fun testDateCalculatorDifference() {
        val start = LocalDate.of(2024, 1, 1)
        val end = LocalDate.of(2025, 2, 15)

        val diff = DateTimeEngine.calculateDateDifference(start, end)
        assertEquals(1, diff.years)
        assertEquals(1, diff.months)
        assertEquals(14, diff.days)
        assertTrue(diff.totalDays > 400)
        assertTrue(diff.workDays > 0)
        assertTrue(diff.weekendDays > 0)
        assertEquals(false, diff.isPast)
    }

    @Test
    fun testDateCalculatorAddSubtract() {
        val start = LocalDate.of(2024, 1, 1)
        val added = DateTimeEngine.addSubtractDate(
            baseDate = start,
            years = 1,
            months = 2,
            weeks = 1,
            days = 3,
            isAdd = true
        )
        // 2024-01-01 + 1 yr -> 2025-01-01 + 2 mo -> 2025-03-01 + 10 days -> 2025-03-11
        assertEquals(LocalDate.of(2025, 3, 11), added.resultDate)

        val subtracted = DateTimeEngine.addSubtractDate(
            baseDate = start,
            years = 1,
            days = 1,
            isAdd = false
        )
        // 2024-01-01 - 1 yr -> 2023-01-01 - 1 day -> 2022-12-31
        assertEquals(LocalDate.of(2022, 12, 31), subtracted.resultDate)
    }

    @Test
    fun testTimeCalculatorDifference() {
        val t1 = java.time.LocalTime.of(9, 0, 0)
        val t2 = java.time.LocalTime.of(17, 30, 0)
        val diff = DateTimeEngine.calculateTimeDifference(t1, t2)
        assertEquals(8, diff.hours)
        assertEquals(30, diff.minutes)
        assertEquals(0, diff.seconds)
        assertEquals(8.5, diff.totalHours, 0.001)
        assertEquals(510.0, diff.totalMinutes, 0.001)
        assertEquals(false, diff.isNextDay)

        // Overnight: 23:00 to 02:30 next day
        val tNight1 = java.time.LocalTime.of(23, 0, 0)
        val tNight2 = java.time.LocalTime.of(2, 30, 0)
        val nightDiff = DateTimeEngine.calculateTimeDifference(tNight1, tNight2)
        assertEquals(3, nightDiff.hours)
        assertEquals(30, nightDiff.minutes)
        assertEquals(true, nightDiff.isNextDay)
    }

    @Test
    fun testTimeCalculatorAddSubtract() {
        val base = java.time.LocalTime.of(10, 0, 0)
        // +5h 30m -> 15:30 (Same day, offset 0)
        val resAdd = DateTimeEngine.addSubtractTime(base, hours = 5, minutes = 30, seconds = 0, isAdd = true)
        assertEquals(java.time.LocalTime.of(15, 30, 0), resAdd.resultTime)
        assertEquals(0, resAdd.daysOffset)

        // +16h -> 02:00 next day (+1 day, offset 1)
        val resNextDay = DateTimeEngine.addSubtractTime(base, hours = 16, minutes = 0, seconds = 0, isAdd = true)
        assertEquals(java.time.LocalTime.of(2, 0, 0), resNextDay.resultTime)
        assertEquals(1, resNextDay.daysOffset)

        // -12h -> 22:00 previous day (-1 day, offset -1)
        val resPrevDay = DateTimeEngine.addSubtractTime(base, hours = 12, minutes = 0, seconds = 0, isAdd = false)
        assertEquals(java.time.LocalTime.of(22, 0, 0), resPrevDay.resultTime)
        assertEquals(-1, resPrevDay.daysOffset)
    }
}
