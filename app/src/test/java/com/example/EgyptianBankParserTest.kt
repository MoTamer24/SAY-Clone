package com.example

import com.example.data.TransactionCategory
import com.example.data.TransactionType
import com.example.parser.ArabicTextNormalizer
import com.example.parser.EgyptianBankParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class EgyptianBankParserTest {

    @Test
    fun `normalizes eastern arabic numerals and decimal separator`() {
        val raw = "تم خصم ٦٥٠٫٧٥ جم. الرصيد ٤٬٢٠٠٫٢٥"
        assertEquals("تم خصم 650.75 جم. الرصيد 4,200.25", ArabicTextNormalizer.normalize(raw))
    }

    @Test
    fun `discards OTP and security messages immediately`() {
        val otpSamples = listOf(
            "Your OTP for CIB purchase of EGP 500.00 is 482910. Do not share.",
            "رمز التحقق الخاص بك هو 123456 لعملية بمبلغ 200 جم",
            "كود التفعيل 998811 لا تشارك هذا الرقم مع أي شخص",
            "Use verification password 4455 for NBE transaction EGP 100"
        )
        otpSamples.forEach { msg ->
            assertNull("Expected OTP message to be discarded: $msg", EgyptianBankParser.parse(msg, "NBE"))
        }
    }

    @Test
    fun `parses NBE Arabic SMS with Eastern Arabic digits and food merchant`() {
        val msg = "تم خصم مبلغ ٤٥٠٫٥٠ جم من بطاقتك رقم ١٢٣٤ لدى TALABAT بتاريخ ٢٧/١١. الرصيد المتاح ١٢٬٣٤٠٫٧٥ جم"
        val result = EgyptianBankParser.parse(msg, senderOrPackage = "NBE")
        assertNotNull(result)
        assertEquals("NBE", result!!.accountName)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals(450.50, result.amount, 0.01)
        assertEquals(12340.75, result.remainingBalance!!, 0.01)
        assertEquals("TALABAT", result.merchant)
        assertEquals(TransactionCategory.Food, result.category)
    }

    @Test
    fun `parses CIB English purchase and remaining balance`() {
        val msg = "Your CIB card **4321 was used for a purchase of EGP 890.00 at AMAZON EG. Available balance is EGP 14,110.00."
        val result = EgyptianBankParser.parse(msg, senderOrPackage = "CIB-EG")
        assertNotNull(result)
        assertEquals("CIB", result!!.accountName)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals(890.00, result.amount, 0.01)
        assertEquals(14110.00, result.remainingBalance!!, 0.01)
        assertEquals("AMAZON EG", result.merchant)
        assertEquals(TransactionCategory.Shopping, result.category)
    }

    @Test
    fun `parses InstaPay notification from package com_egyptianbanks_instapay`() {
        val msg = "Instant Transfer Successful: You sent EGP 1,200.00 to mahmoud@instapay"
        val result = EgyptianBankParser.parse(
            rawBody = msg,
            senderOrPackage = "com.egyptianbanks.instapay",
            title = "InstaPay"
        )
        assertNotNull(result)
        assertEquals("InstaPay", result!!.accountName)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals(1200.00, result.amount, 0.01)
        assertEquals("mahmoud@instapay", result.merchant)
        assertEquals(TransactionCategory.Transfers, result.category)
        assertNull(result.remainingBalance)
    }

    @Test
    fun `parses Vodafone Cash incoming transfer and ignores service fee`() {
        val msg = "تم تحويل مبلغ 300.00 جم لرقم 01012345678 مصاريف الخدمة 1 جم. رصيدك الحالي 1,199.00 جم"
        val result = EgyptianBankParser.parse(msg, senderOrPackage = "VF-Cash")
        assertNotNull(result)
        assertEquals("Vodafone Cash", result!!.accountName)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals(300.00, result.amount, 0.01)
        assertEquals(1199.00, result.remainingBalance!!, 0.01)
        assertEquals("01012345678", result.merchant)
        assertEquals(TransactionCategory.Transfers, result.category)
    }

    @Test
    fun `parses Banque Misr Arabic income deposit`() {
        val msg = "تم إيداع مبلغ 15,000.00 جم في حسابك. رصيدك الحالي 27,340.50 جم"
        val result = EgyptianBankParser.parse(msg, senderOrPackage = "BanqueMisr")
        assertNotNull(result)
        assertEquals("Banque Misr", result!!.accountName)
        assertEquals(TransactionType.INCOME, result.type)
        assertEquals(15000.00, result.amount, 0.01)
        assertEquals(27340.50, result.remainingBalance!!, 0.01)
    }
}
