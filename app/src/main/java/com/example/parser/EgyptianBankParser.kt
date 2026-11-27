package com.example.parser

import com.example.data.AccountKind
import com.example.data.TransactionCategory
import com.example.data.TransactionType

data class ParsedTransaction(
    val amount: Double,
    val type: TransactionType,
    val accountName: String,
    val accountKind: AccountKind,
    val merchant: String,
    val category: TransactionCategory,
    val remainingBalance: Double?,
    val normalizedMessage: String
)

object EgyptianBankParser {

    // Immediately discard OTP, verification, and security messages
    private val otpExclusionTerms = listOf(
        "otp",
        "رمز",
        "كود",
        "تحقق",
        "password",
        "لا تشارك",
        "do not share",
        "never share",
        "verification",
        "passcode",
        "كلمة المرور",
        "كلمة السر"
    )

    private val otpWordRegex = Regex("\\botp\\b", RegexOption.IGNORE_CASE)

    // Strong Egyptian financial relevance indicators
    private val financialSignalKeywords = listOf(
        "egp", "جم", "ج.م", "جنيه", "instapay", "انستاباي", "إنستاباي",
        "debited", "credited", "purchase", "withdrawn", "withdrawal", "deposited",
        "avail bal", "available balance", "current balance", "new balance",
        "خصم", "شراء", "سحب", "تحويل", "إيداع", "ايداع", "إضافة", "اضافة",
        "استلام", "دفع", "سداد", "رصيد", "بطاقة", "حساب"
    )

    private val knownSenderRules: List<SenderRule> = listOf(
        SenderRule("InstaPay", AccountKind.INSTAPAY, listOf("com.egyptianbanks.instapay", "instapay", "ipn", "انستاباي", "إنستاباي")),
        SenderRule("NBE", AccountKind.BANK, listOf("com.nbe", "com.alahly", "nbe", "al ahly", "alahly", "الأهلي المصري", "البنك الأهلي", "الاهلي المصري")),
        SenderRule("Banque Misr", AccountKind.BANK, listOf("com.banquemisr", "com.bm.", "banquemisr", "banque misr", "bm online", "بنك مصر")),
        SenderRule("CIB", AccountKind.BANK, listOf("com.cibeg", "com.cib", "cib-eg", "cib ", " cib", "التجاري الدولي")),
        SenderRule("QNB", AccountKind.BANK, listOf("com.qnb", "qnb", "qnb alahli", "قطر الوطني")),
        SenderRule("Vodafone Cash", AccountKind.WALLET, listOf("com.vodafone.cash", "vodafone cash", "vf-cash", "vf cash", "فودافون كاش")),
        SenderRule("Orange Cash", AccountKind.WALLET, listOf("com.orange.cash", "orange cash", "orangecash", "اورانج كاش", "أورانج كاش")),
        SenderRule("Etisalat Cash", AccountKind.WALLET, listOf("com.etisalat.cash", "etisalat cash", "e& money", "اتصالات كاش")),
        SenderRule("WE Pay", AccountKind.WALLET, listOf("com.te.wepay", "we pay", "wepay", "وي باي")),
        SenderRule("HSBC Egypt", AccountKind.BANK, listOf("com.hsbc", "hsbc")),
        SenderRule("ALEXBANK", AccountKind.BANK, listOf("com.alexbank", "alexbank", "alex bank", "بنك الإسكندرية", "بنك الاسكندرية")),
        SenderRule("AAIB", AccountKind.BANK, listOf("com.aaib", "aaib", "العربي الأفريقي", "العربي الافريقي")),
        SenderRule("Faisal Islamic", AccountKind.BANK, listOf("faisal", "فيصل الإسلامي", "بنك فيصل")),
        SenderRule("ADIB", AccountKind.BANK, listOf("adib", "مصرف أبوظبي", "ابوظبي الاسلامي")),
        SenderRule("FABMISR", AccountKind.BANK, listOf("fabmisr", "fab misr", "بنك أبوظبي الأول")),
        SenderRule("SAIB", AccountKind.BANK, listOf("saib", "بنك saib")),
        SenderRule("EGBANK", AccountKind.BANK, listOf("egbank", "eg bank", "المصري الخليجي")),
        SenderRule("Telda", AccountKind.WALLET, listOf("com.telda", "telda", "تيلدا")),
        SenderRule("Klivvr", AccountKind.WALLET, listOf("com.klivvr", "klivvr", "كليفر")),
        SenderRule("Nexta", AccountKind.WALLET, listOf("com.nexta", "nexta", "نكستا")),
        SenderRule("Fawry", AccountKind.WALLET, listOf("com.fawry", "fawry", "myfawry", "فوري"))
    )

    // Balance extraction patterns — run BEFORE transaction amount extraction and stripped from working copy
    private val balanceClausePatterns = listOf(
        Regex(
            """(?:avail(?:able)?\.?\s*bal(?:ance)?|current\s*bal(?:ance)?|new\s*bal(?:ance)?|remaining\s*bal(?:ance)?|bal(?:ance)?)\s*(?:is|:|=)?\s*(?:egp|le)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:egp|le|جم|ج\.م|جنيه)?""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """(?:الرصيد\s*(?:المتاح|الحالي|المتبقي|الإجمالي|الاجمالي)?|رصيدك\s*(?:الحالي|المتبقي|المتاح)?|رصيد\s*(?:الحساب|المحفظة|البطاقة)|المتاح)\s*(?:هو|:|=)?\s*(?:مبلغ)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:egp|le|جم|ج\.م|جنيه)?""",
            RegexOption.IGNORE_CASE
        )
    )

    // Fee clause to strip so service fees (e.g. "مصاريف الخدمة 1 جم") don't shadow the transfer amount
    private val feeClausePattern = Regex(
        """(?:مصاريف\s*(?:الخدمة|التحويل)?|رسوم\s*(?:الخدمة)?|service\s*fee|fees?)\s*(?::|is)?\s*(?:egp)?\s*[0-9][0-9,]*(?:\.[0-9]{1,2})?\s*(?:egp|جم|ج\.م|جنيه)?""",
        RegexOption.IGNORE_CASE
    )

    // Transaction amount extraction patterns (ordered from highest specificity to general currency match)
    private val amountPatterns = listOf(
        // Arabic explicit amount phrase: بمبلغ 450.00 جم / مبلغ 1,200 جم / بقيمة 300 جنيه
        Regex("""(?:بمبلغ|مبلغ|بقيمة|قيمة)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:egp|le|جم|ج\.م|جنيه)?""", RegexOption.IGNORE_CASE),
        // English currency prefix: EGP 1,250.50 or LE 500.00
        Regex("""(?:egp|l\.?e\.?)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE),
        // Suffix currency: 1,250.50 EGP / 450.00 جم / 500 ج.م / 500 جنيه
        Regex("""([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:egp|جم|ج\.م|جنيه)""", RegexOption.IGNORE_CASE),
        // English verb + amount without currency token
        Regex("""(?:debited|credited|purchase|spent|withdrawn|deposited|sent|received|paid)\s+(?:by|with|of|for)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
    )

    // Merchant / Counterparty patterns
    private val merchantPatterns = listOf(
        // English: at AMAZON EG / to mahmoud@instapay / from sara@instapay / merchant: CARREFOUR
        Regex("""(?:merchant|at|to|from)\s*:?\s*([A-Za-z0-9@._\-\u0600-\u06FF ]{2,45}?)(?=\s+(?:on|dated|at|via|with|for|bal|avail|available|current|new|remaining|egp|le|بمبلغ|بتاريخ|يوم|الرصيد|رصيدك|مصاريف)|[.,;\n]|$)""", RegexOption.IGNORE_CASE),
        // Arabic explicit merchant / recipient: لدى TALABAT / عند كارفور / لصالح فوري / لرقم 010... / إلى كريم
        Regex("""(?:لدى|عند|لصالح|لـ|لرقم|إلى|الي)\s+([A-Za-z0-9@._\-\u0600-\u06FF ]{2,45}?)(?=\s+(?:بمبلغ|بقيمة|بتاريخ|يوم|في|عبر|من خلال|من بطاقة|من بطاقتك|من حساب|من حسابك|الرصيد|رصيدك|مصاريف|بنجاح)|[.,;\n]|$)""", RegexOption.IGNORE_CASE),
        // Arabic sender fallback: من أحمد علي (stops before لدى/عند/بطاقة/حساب)
        Regex("""(?:من)\s+([A-Za-z0-9@._\-\u0600-\u06FF ]{2,45}?)(?=\s+(?:لدى|عند|بمبلغ|بقيمة|بتاريخ|يوم|في|عبر|من خلال|الرصيد|رصيدك|مصاريف|بنجاح)|[.,;\n]|$)""", RegexOption.IGNORE_CASE)
    )

    private val incomeKeywords = listOf(
        "credited", "deposited", "received", "refund", "cashback", "salary",
        "إيداع", "ايداع", "إضافة", "اضافة", "استلام", "وارد", "تحويل وارد",
        "تم إيداع", "تم ايداع", "تم إضافة", "تم اضافة", "تم استلام", "استرداد", "مرتب"
    )

    private val expenseKeywords = listOf(
        "debited", "purchase", "spent", "withdrawn", "withdrawal", "payment", "paid", "sent",
        "خصم", "شراء", "سحب", "دفع", "سداد", "مدفوعات", "تم خصم", "عملية شراء",
        "تم تنفيذ عملية شراء", "تم سحب", "تم سداد", "تم دفع", "تم ارسال"
    )

    private data class SenderRule(
        val canonicalName: String,
        val kind: AccountKind,
        val matches: List<String>
    )

    fun isOtpOrSecurityMessage(rawOrNormalized: String): Boolean {
        val text = ArabicTextNormalizer.normalize(rawOrNormalized).lowercase()
        if (otpWordRegex.containsMatchIn(text)) return true
        return otpExclusionTerms.any { term ->
            term != "otp" && text.contains(term)
        }
    }

    fun parse(
        rawBody: String,
        senderOrPackage: String = "",
        title: String = ""
    ): ParsedTransaction? {
        val combinedRaw = listOf(title, rawBody).filter { it.isNotBlank() }.joinToString(" ")
        if (combinedRaw.isBlank()) return null

        val normalized = ArabicTextNormalizer.normalize(combinedRaw)
        val normalizedSender = ArabicTextNormalizer.normalize(senderOrPackage)

        // 1. Strict OTP / security discard
        if (isOtpOrSecurityMessage(normalized)) return null

        // 2. Resolve account name & kind from sender/package or body
        val (accountName, accountKind) = resolveAccount(normalizedSender, normalized)

        // 3. Ensure message is actually a financial alert (unless from a known banking package/sender AND has amount)
        val lower = normalized.lowercase()
        val hasFinancialKeyword = financialSignalKeywords.any { lower.contains(it) }
        val isKnownSource = accountName != "Bank / Wallet"
        if (!hasFinancialKeyword && !isKnownSource) return null
        if (!hasFinancialKeyword) return null

        // 4. Extract remaining balance first & strip balance/fee clauses from working text
        var remainingBalance: Double? = null
        var workingText = normalized
        for (pattern in balanceClausePatterns) {
            val match = pattern.find(workingText)
            if (match != null) {
                val parsed = parseNumeric(match.groupValues[1])
                if (parsed != null && parsed >= 0.0) {
                    remainingBalance = parsed
                    workingText = workingText.removeRange(match.range)
                    break
                }
            }
        }
        workingText = feeClausePattern.replace(workingText, " ")

        // 5. Extract transaction amount
        val amount = extractAmount(workingText) ?: return null
        if (amount <= 0.0) return null

        // 6. Determine transaction type (EXPENSE vs INCOME)
        val type = resolveTransactionType(lower)

        // 7. Extract merchant / counterparty
        val merchant = extractMerchant(workingText, accountName, type)

        // 8. Auto-categorize locally
        val category = CategoryClassifier.classify(merchant, normalized, accountName)

        return ParsedTransaction(
            amount = amount,
            type = type,
            accountName = accountName,
            accountKind = accountKind,
            merchant = merchant,
            category = category,
            remainingBalance = remainingBalance,
            normalizedMessage = normalized
        )
    }

    private fun resolveAccount(senderOrPackage: String, normalizedBody: String): Pair<String, AccountKind> {
        val senderLower = senderOrPackage.lowercase()
        val bodyLower = normalizedBody.lowercase()

        // First priority: explicit sender ID or package name match
        for (rule in knownSenderRules) {
            if (rule.matches.any { senderLower.contains(it) }) {
                return rule.canonicalName to rule.kind
            }
        }

        // Second priority: bank/wallet name mentioned inside the message body
        for (rule in knownSenderRules) {
            if (rule.matches.any { bodyLower.contains(it) }) {
                return rule.canonicalName to rule.kind
            }
        }

        // Third priority: clean up raw sender ID if it's an alphabetic bank short code (e.g., "BANKXYZ")
        val cleanedSender = senderOrPackage.trim()
        if (cleanedSender.isNotEmpty() && cleanedSender.any { it.isLetter() } && !cleanedSender.contains(".")) {
            return cleanedSender.take(24) to AccountKind.BANK
        }

        return "Bank / Wallet" to AccountKind.BANK
    }

    private fun extractAmount(workingText: String): Double? {
        for (pattern in amountPatterns) {
            val match = pattern.find(workingText)
            if (match != null) {
                val value = parseNumeric(match.groupValues[1])
                if (value != null && value > 0.0) {
                    return value
                }
            }
        }
        return null
    }

    private fun resolveTransactionType(lowerBody: String): TransactionType {
        // Explicit transfer direction checks first
        if (lowerBody.contains("transfer from") ||
            lowerBody.contains("received") ||
            lowerBody.contains("تحويل وارد") ||
            lowerBody.contains("تحويل من") ||
            lowerBody.contains("استلام")
        ) {
            return TransactionType.INCOME
        }
        if (lowerBody.contains("transfer to") ||
            lowerBody.contains("sent") ||
            lowerBody.contains("تحويل إلى") ||
            lowerBody.contains("تحويل الي") ||
            lowerBody.contains("تحويل لـ") ||
            lowerBody.contains("لرقم")
        ) {
            return TransactionType.EXPENSE
        }

        val hasIncome = incomeKeywords.any { lowerBody.contains(it) }
        val hasExpense = expenseKeywords.any { lowerBody.contains(it) }

        return when {
            hasIncome && !hasExpense -> TransactionType.INCOME
            hasExpense && !hasIncome -> TransactionType.EXPENSE
            hasIncome && hasExpense -> {
                // Compare earliest occurrence
                val firstIncomeIdx = incomeKeywords.mapNotNull {
                    lowerBody.indexOf(it).takeIf { idx -> idx >= 0 }
                }.minOrNull() ?: Int.MAX_VALUE
                val firstExpenseIdx = expenseKeywords.mapNotNull {
                    lowerBody.indexOf(it).takeIf { idx -> idx >= 0 }
                }.minOrNull() ?: Int.MAX_VALUE
                if (firstIncomeIdx < firstExpenseIdx) TransactionType.INCOME else TransactionType.EXPENSE
            }
            else -> TransactionType.EXPENSE
        }
    }

    private fun extractMerchant(
        workingText: String,
        accountName: String,
        type: TransactionType
    ): String {
        val ignoredMerchants = setOf(
            "حسابك", "بطاقتك", "البطاقة", "الحساب", "ماكينة الصراف الآلي", "حساب",
            "your account", "your card", "card", "account", "instapay", "انستاباي", "إنستاباي"
        )

        for (pattern in merchantPatterns) {
            val matches = pattern.findAll(workingText)
            for (match in matches) {
                val candidate = match.groupValues[1]
                    .trim()
                    .trim('-', ':', '*', '.', ' ')
                val isShortMaskDigits = candidate.length <= 6 && candidate.all { it.isDigit() || it == '*' }
                if (candidate.length >= 2 &&
                    !isShortMaskDigits &&
                    ignoredMerchants.none { candidate.equals(it, ignoreCase = true) } &&
                    !candidate.startsWith("بطاقة") &&
                    !candidate.startsWith("بطاقتك") &&
                    !candidate.startsWith("حساب") &&
                    !candidate.startsWith("حسابك") &&
                    !candidate.startsWith("card ", ignoreCase = true)
                ) {
                    return candidate.take(40)
                }
            }
        }

        // Check ATM withdrawal
        val lower = workingText.lowercase()
        if (lower.contains("atm") || lower.contains("الصراف") || lower.contains("سحب")) {
            return "ATM Withdrawal"
        }

        return if (type == TransactionType.INCOME) {
            "$accountName Credit"
        } else {
            "$accountName Transaction"
        }
    }

    private fun parseNumeric(raw: String): Double? {
        return raw.replace(",", "").toDoubleOrNull()
    }
}
