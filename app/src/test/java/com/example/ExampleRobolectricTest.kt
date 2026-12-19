package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.BiquoteCalendarService
import com.example.data.remote.FairEconomyCalendarService
import com.example.data.remote.MarketHistoryService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun biquoteCalendarParsesMultiCurrencyFullData() {
    val json = """
        [
          {
            "eventId": "a:840220001",
            "time": "2026-12-16T13:30:00Z",
            "countryCode": "US",
            "currency": "USD",
            "name": "CPI m/m",
            "importance": "high",
            "type": "indicator",
            "unit": "percent",
            "multiplier": "",
            "actual": 0.4,
            "forecast": 0.3,
            "previous": 0.2,
            "revisedPrevious": 0.25,
            "timeMode": "exact"
          },
          {
            "eventId": "a:826110002",
            "time": "2026-12-17T00:00:00Z",
            "countryCode": "GB",
            "currency": "GBP",
            "name": "Bank Holiday",
            "importance": "low",
            "type": "holiday",
            "unit": "",
            "multiplier": "",
            "actual": null,
            "forecast": null,
            "previous": null,
            "revisedPrevious": null,
            "timeMode": "date"
          }
        ]
    """.trimIndent()
    val parsed = BiquoteCalendarService().parseJsonPayload(json, fetchedAt = 1000L)
    assertEquals(2, parsed.size)
    val cpi = parsed[0]
    assertEquals("USD", cpi.currency)
    assertEquals("HIGH", cpi.impactName)
    assertEquals("0.4%", cpi.actualValue)
    assertEquals("0.3%", cpi.forecastValue)
    assertEquals("0.2%", cpi.previousValue)
    assertEquals("0.25%", cpi.previousRevisedValue)
    assertEquals("exact", cpi.timeMode)
    assertTrue(cpi.isLiveVerified)

    val holiday = parsed[1]
    assertEquals("GBP", holiday.currency)
    assertEquals("HOLIDAY", holiday.impactName)
    assertEquals("date", holiday.timeMode)
    assertNull(holiday.actualValue)
  }

  @Test
  fun fairEconomyCalendarParsesWeeklyJsonCorrectly() {
    val json = """
        [
          {
            "title": "ECB Main Refinancing Rate",
            "country": "EUR",
            "date": "2026-12-17T08:15:00-05:00",
            "impact": "High",
            "forecast": "3.15%",
            "previous": "3.40%"
          },
          {
            "title": "Bank Holiday",
            "country": "JPY",
            "date": "2026-12-18T00:00:00-05:00",
            "impact": "Holiday",
            "forecast": "",
            "previous": ""
          }
        ]
    """.trimIndent()
    val parsed = FairEconomyCalendarService().parseJsonPayload(json, fetchedAt = 2000L)
    assertEquals(2, parsed.size)
    val ecb = parsed[0]
    assertEquals("EUR", ecb.currency)
    assertEquals("EU", ecb.countryCode)
    assertEquals("HIGH", ecb.impactName)
    assertEquals("3.15%", ecb.forecastValue)
    assertEquals("3.40%", ecb.previousValue)
    assertNull(ecb.actualValue)

    val jpyHol = parsed[1]
    assertEquals("JPY", jpyHol.currency)
    assertEquals("HOLIDAY", jpyHol.impactName)
    assertNull(jpyHol.forecastValue)
  }

  @Test
  fun yahooChartJsonParsesDailyBarsWithChange() {
    val json = """
        {
          "chart": {
            "result": [
              {
                "timestamp": [1765756800, 1765843200],
                "indicators": {
                  "quote": [
                    {
                      "open": [2640.0, 2650.0],
                      "high": [2660.0, 2690.0],
                      "low": [2635.0, 2645.0],
                      "close": [2650.0, 2680.0]
                    }
                  ]
                }
              }
            ],
            "error": null
          }
        }
    """.trimIndent()
    val bars = MarketHistoryService().parseYahooChartJson(
      json = json,
      symbol = MarketHistoryService.SYMBOL_XAUUSD,
      source = MarketHistoryService.SOURCE_YAHOO_XAU,
      cutoffDate = LocalDate.of(2025, 1, 1),
      fetchedAtMs = 5000L
    )
    assertEquals(2, bars.size)
    assertNull(bars[0].dailyChange)
    assertEquals(30.0, bars[1].dailyChange!!, 0.001)
    assertEquals((30.0 / 2650.0) * 100.0, bars[1].dailyChangePct!!, 0.001)
    assertEquals(45.0, bars[1].high - bars[1].low, 0.001)
  }
}
