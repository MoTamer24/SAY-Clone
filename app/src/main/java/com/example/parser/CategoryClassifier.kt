package com.example.parser

import com.example.data.TransactionCategory

object CategoryClassifier {
    private val foodKeywords = listOf(
        "talabat", "طلبات", "breadfast", "بريدفاست", "elmenus", "المنيوز",
        "mrsool", "مرسول", "kfc", "mcdonald", "ماكدونالدز", "burger king",
        "hardees", "pizza", "starbucks", "ستاربكس", "costa", "cilantro", "tbs",
        "dunkin", "krispy", "seoudi", "سعودي", "carrefour", "كارفور", "spinneys",
        "سبينيس", "hyperone", "هايبر", "kazyon", "كازيون", "bim", "بيم",
        "metro market", "مترو", "oscar", "أوسكار", "fathalla", "فتح الله",
        "gourmet", "جورميه", "restaurant", "cafe", "coffee", "bakery", "bistro",
        "مطعم", "كافيه", "قهوة", "مخبز", "حلواني", "سوبرماركت", "سوبر ماركت",
        "el abd", "العبد", "tseppas", "تسيباس", "cook door", "gad", "جاد",
        "zooba", "abo tarek", "kazaz", "قزاز", "buffalo", "mori sushi"
    )

    private val transportKeywords = listOf(
        "uber", "أوبر", "اوبر", "careem", "كريم", "indrive", "ان درايف",
        "didi", "swvl", "سويفل", "chillout", "شيل اوت", "wataniya", "وطنية",
        "totalenergies", "total ", "mobil", "موبيل", "shell", "شل", "taqa", "طاقة",
        "coop", "misr petroleum", "مصر للبترول", "benzin", "بنزين", "وقود",
        "fuel", "gas station", "parking", "باركنج", "go bus", "جو باص",
        "egyptair", "مصر للطيران", "train", "سكك حديد", "مواصلات", "تذكرة", "metro"
    )

    private val billsKeywords = listOf(
        "fawry", "فوري", "aman", "أمان", "امان", "khales", "خالص", "masary",
        "vodafone", "فودافون", "orange", "اورانج", "أورانج", "etisalat", "اتصالات",
        "e&", "we ", "telecom egypt", "المصرية للاتصالات", "adsl", "internet",
        "انترنت", "electricity", "كهرباء", "water", "مياه", "natgas", "غاز",
        "petrotrade", "بتروتريد", "taqa gas", "فاتورة", "فواتير", "شحن", "باقة",
        "recharge", "bill", "utility", "utilities", "maintenance", "اشتراك",
        "bein", "shahid", "netflix", "spotify", "apple", "google play"
    )

    private val shoppingKeywords = listOf(
        "amazon", "أمازون", "امازون", "noon", "نون", "jumia", "جوميا",
        "zara", "زارا", "h&m", "lc waikiki", "defacto", "ديفاكتو", "pull&bear",
        "bershka", "nike", "adidas", "ikea", "ايكيا", "btech", "b.tech", "بي تك",
        "2b", "dream 2000", "tradeline", "تريدلاين", "switch plus", "raya", "راية",
        "pharmacy", "صيدلية", "el ezaby", "العزبي", "seif", "سيف", "19011",
        "mall", "مول", "citystars", "سيتي ستارز", "cairo festival", "mall of egypt",
        "store", "shop", "متجر", "تسوق", "ملابس", "أجهزة"
    )

    private val transferKeywords = listOf(
        "instapay", "انستاباي", "إنستاباي", "ipn", "transfer", "تحويل", "حوالة",
        "vodafone cash", "فودافون كاش", "orange cash", "اورانج كاش",
        "etisalat cash", "اتصالات كاش", "we pay", "atm", "صراف", "ماكينة",
        "سحب نقدي", "إيداع", "ايداع", "deposit", "wallet", "محفظة", "lرقم", "لرقم"
    )

    fun classify(merchant: String, rawMessage: String, accountName: String): TransactionCategory {
        val haystack = "$merchant $rawMessage".lowercase()

        if (foodKeywords.any { haystack.contains(it) }) return TransactionCategory.Food
        if (transportKeywords.any { haystack.contains(it) }) return TransactionCategory.Transport
        if (shoppingKeywords.any { haystack.contains(it) }) return TransactionCategory.Shopping
        if (billsKeywords.any { haystack.contains(it) }) {
            // If it's a wallet transfer ("فودافون كاش تحويل") without bill/recharge keywords, treat as Transfers
            val isWalletTransfer = (haystack.contains("فودافون كاش") || haystack.contains("vodafone cash") ||
                haystack.contains("orange cash") || haystack.contains("etisalat cash")) &&
                (haystack.contains("تحويل") || haystack.contains("transfer") || haystack.contains("استلام"))
            if (!isWalletTransfer) {
                return TransactionCategory.Bills
            }
        }
        if (transferKeywords.any { haystack.contains(it) } ||
            accountName.equals("InstaPay", ignoreCase = true)
        ) {
            return TransactionCategory.Transfers
        }
        return TransactionCategory.Other
    }
}
