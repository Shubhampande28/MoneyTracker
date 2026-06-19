package com.moneytracker.parser

import com.moneytracker.data.entity.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommerceCoverageTest {

    @Test
    fun expanded_commerce_apps_parse_confirmed_payments() {
        val examples = listOf(
            "in.dmart" to "DMart Ready",
            "com.urbanclap.urbanclap" to "Urban Company",
            "com.theporter.android.customerapp" to "Porter",
            "in.juspay.nammayatri" to "Namma Yatri",
            "com.easemytrip.android" to "EaseMyTrip",
            "com.faasoos.mobile" to "EatSure / Faasos",
            "com.NetmedsMarketplace.Netmeds" to "Netmeds",
        )

        examples.forEach { (packageName, merchant) ->
            val result = TransactionParser.parse(
                packageName,
                "Order confirmed",
                "Payment successful. Order total Rs 321.",
            )
            assertTrue("expected Parsed for $packageName but got $result", result is ParseResult.Parsed)
            val t = (result as ParseResult.Parsed).transaction
            assertEquals(321.0, t.amount, 0.001)
            assertEquals(Direction.DEBIT, t.direction)
            assertEquals(merchant, t.counterparty)
        }
    }
}
