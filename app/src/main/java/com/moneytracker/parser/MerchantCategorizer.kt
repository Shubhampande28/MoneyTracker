package com.moneytracker.parser

/**
 * A built-in "knowledge engine" that guesses a spending category from a merchant/payee name —
 * e.g. Uber → Transport, Zomato → Food, Netflix → Entertainment. Pure Kotlin (no Android), so
 * it is fully unit-testable.
 *
 * It returns a category NAME that matches the seeded categories (Food, Shopping, Transport,
 * Bills & Utilities, Entertainment, Healthcare, Transfers, Other). The caller resolves that
 * name to a category id; if the user renamed/deleted that category, the guess is simply ignored.
 *
 * Matching strategy: lowercase the merchant, then check curated keyword lists in PRIORITY order.
 * More specific brands (e.g. "jiocinema", "jiomart") are listed in their own category BEFORE the
 * generic telecom rule so "jio…" doesn't get mis-filed as a bill. Short/ambiguous keywords are
 * avoided to prevent false positives.
 */
object MerchantCategorizer {

    const val FOOD = "Food"
    const val SHOPPING = "Shopping"
    const val TRANSPORT = "Transport"
    const val BILLS = "Bills & Utilities"
    const val ENTERTAINMENT = "Entertainment"
    const val HEALTHCARE = "Healthcare"

    /** Ordered rules — first match wins. */
    private val rules: List<Pair<String, List<String>>> = listOf(
        // Entertainment first so "jiocinema" beats the telecom "jio…" rule.
        ENTERTAINMENT to listOf(
            "netflix", "spotify", "hotstar", "disney", "prime video", "primevideo", "bookmyshow",
            "book my show", "pvr", "inox", "cinepolis", "sony liv", "sonyliv", "zee5", "jiocinema",
            "jio cinema", "youtube premium", "ytmusic", "gaana", "wynk", "jiosaavn", "saavn",
            "audible", "kindle", "steam", "playstation", "xbox", "nintendo", "dream11", "mpl",
            "rummy", "hoichoi", "altbalaji", "apple music", "apple tv", "crunchyroll", "twitch",
        ),
        // Grocery + food delivery + eateries.
        FOOD to listOf(
            "swiggy", "zomato", "eatfit", "faasos", "box8", "behrouz", "freshmenu", "domino",
            "pizza", "mcdonald", "kfc", "burger king", "burgerking", "subway", "dunkin",
            "starbucks", "cafe coffee", "ccd", "chaayos", "chai point", "haldiram", "bikaner",
            "biryani", "restaurant", "kitchen", "bakery", "sweets", "dhaba", "wow momo",
            "theobroma", "baskin", "instamart", "blinkit", "zepto", "bigbasket", "grofers",
            "jiomart", "jio mart", "dmart", "d-mart", "licious", "milkbasket", "country delight",
            "zomato gold", "eatsure", "rebel foods", "naturals ice", "more supermarket",
        ),
        // Cabs, autos, flights, trains, buses, fuel, tolls.
        TRANSPORT to listOf(
            "uber", "ola", "rapido", "meru", "blusmart", "namma yatri", "nammayatri", "irctc",
            "redbus", "abhibus", "makemytrip", "make my trip", "goibibo", "yatra", "ixigo",
            "cleartrip", "indigo", "air india", "airindia", "vistara", "spicejet", "akasa",
            "go air", "goair", "metro", "bmtc", "dmrc", "fastag", "fasttag", "petrol", "diesel",
            "fuel", "hpcl", "iocl", "bpcl", "indian oil", "bharat petroleum", "hp petrol", "shell",
            "parking", "toll", "railway", "uber india", "ola cabs", "travels", "rentals", "cab",
        ),
        // E-commerce + retail.
        SHOPPING to listOf(
            "amazon", "flipkart", "myntra", "ajio", "meesho", "nykaa", "snapdeal", "tatacliq",
            "tata cliq", "croma", "reliance digital", "vijay sales", "lenskart", "decathlon",
            "ikea", "urban ladder", "pepperfry", "firstcry", "boat-lifestyle", "lifestyle",
            "westside", "pantaloons", "zudio", "h&m", "zara", "uniqlo", "shoppers stop",
            "reliance trends", "fabindia", "titan", "tanishq", "mall", "fashion",
        ),
        // Telecom, electricity, gas, DTH, recharges, insurance, rent. Listed after the more
        // specific Jio* brands above.
        BILLS to listOf(
            "airtel", "vodafone", "vi recharge", "bsnl", "act fibernet", "act broadband",
            "hathway", "tata power", "adani electricity", "adani power", "bescom", "mseb",
            "torrent power", "electricity", "indane", "gail gas", "water bill", "broadband",
            "recharge", "postpaid", "dth", "tata sky", "tatasky", "tata play", "d2h", "sun direct",
            "jio fiber", "jiofiber", "jio recharge", "jio prepaid", "jio postpaid", "billdesk",
            "bbps", "bill payment", "lic", "insurance", "premium", "rent", "maintenance", "society",
            "broadband bill", "gas bill", "electricity bill",
        ),
        // Pharmacies, hospitals, diagnostics, fitness.
        HEALTHCARE to listOf(
            "apollo", "pharmeasy", "netmeds", "1mg", "tata 1mg", "practo", "medplus", "hospital",
            "clinic", "pharmacy", "medical", "diagnostic", "healthians", "cult.fit", "cultfit",
            "curefit", "gym", "fitness", "wellness", "dental", "apollo247", "truemeds", "lab test",
            "thyrocare", "max hospital", "fortis", "manipal",
        ),
    )

    /** Best-guess category name for [merchant], or null if nothing matches confidently. */
    fun categoryNameFor(merchant: String): String? {
        if (merchant.isBlank()) return null
        val m = merchant.lowercase().trim()
        for ((category, keywords) in rules) {
            if (keywords.any { m.contains(it) }) return category
        }
        return null
    }
}
