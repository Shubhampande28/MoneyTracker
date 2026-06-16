package com.moneytracker.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MerchantCategorizerTest {

    private fun assertCat(expected: String, vararg merchants: String) {
        merchants.forEach { assertEquals("for '$it'", expected, MerchantCategorizer.categoryNameFor(it)) }
    }

    @Test fun transport() = assertCat(
        MerchantCategorizer.TRANSPORT,
        "Uber", "Uber India", "Ola Cabs", "Rapido", "IRCTC", "RedBus", "MakeMyTrip", "HP Petrol Pump", "FASTag Recharge",
    )

    @Test fun food() = assertCat(
        MerchantCategorizer.FOOD,
        "Swiggy", "Zomato", "Domino's Pizza", "McDonalds", "Blinkit", "Zepto", "BigBasket", "Starbucks Coffee",
    )

    @Test fun shopping() = assertCat(
        MerchantCategorizer.SHOPPING,
        "AMAZON PAY", "Flipkart", "Myntra", "Ajio", "Nykaa", "Croma",
    )

    @Test fun entertainment() = assertCat(
        MerchantCategorizer.ENTERTAINMENT,
        "Netflix", "Spotify", "Disney+ Hotstar", "BookMyShow", "PVR Cinemas",
    )

    @Test fun bills() = assertCat(
        MerchantCategorizer.BILLS,
        "Airtel Postpaid", "Tata Power", "ACT Fibernet", "Electricity Bill", "LIC Premium",
    )

    @Test fun healthcare() = assertCat(
        MerchantCategorizer.HEALTHCARE,
        "Apollo Pharmacy", "PharmEasy", "1mg", "Practo", "Cult.fit",
    )

    /** Jio sub-brands must not all collapse into the telecom "bills" rule. */
    @Test fun jio_subbrands_disambiguated() {
        assertEquals(MerchantCategorizer.ENTERTAINMENT, MerchantCategorizer.categoryNameFor("JioCinema"))
        assertEquals(MerchantCategorizer.FOOD, MerchantCategorizer.categoryNameFor("JioMart"))
        assertEquals(MerchantCategorizer.BILLS, MerchantCategorizer.categoryNameFor("Jio Recharge"))
    }

    @Test fun unknown_returns_null() {
        assertNull(MerchantCategorizer.categoryNameFor("Rohan Sharma"))
        assertNull(MerchantCategorizer.categoryNameFor(""))
        assertNull(MerchantCategorizer.categoryNameFor("Unknown"))
    }
}
