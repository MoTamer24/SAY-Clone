package com.example.capture

import android.content.Context
import android.provider.Telephony
import com.example.data.CaptureSource
import com.example.data.FinanceRepository
import com.example.parser.EgyptianBankParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SmsImportSummary(
    val scannedMessages: Int,
    val importedCount: Int,
    val skippedDuplicates: Int,
    val accountsFound: Set<String>
)

object PastSmsImporter {
    suspend fun importInbox(
        context: Context,
        repository: FinanceRepository,
        maxMessagesToScan: Int = 1500
    ): SmsImportSummary = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )

        var scanned = 0
        var imported = 0
        var duplicates = 0
        val accounts = linkedSetOf<String>()

        val cursor = resolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            projection,
            null,
            null,
            "${Telephony.Sms.DATE} DESC"
        )

        cursor?.use { c ->
            val addressIdx = c.getColumnIndex(Telephony.Sms.ADDRESS)
            val bodyIdx = c.getColumnIndex(Telephony.Sms.BODY)
            val dateIdx = c.getColumnIndex(Telephony.Sms.DATE)

            while (c.moveToNext() && scanned < maxMessagesToScan) {
                scanned++
                val sender = if (addressIdx >= 0) c.getString(addressIdx).orEmpty() else ""
                val body = if (bodyIdx >= 0) c.getString(bodyIdx).orEmpty() else ""
                val date = if (dateIdx >= 0) c.getLong(dateIdx) else System.currentTimeMillis()

                if (body.isBlank()) continue
                val parsed = EgyptianBankParser.parse(
                    rawBody = body,
                    senderOrPackage = sender
                ) ?: continue

                val hash = FinanceRepository.computeDedupHash(sender, date, body)
                val saved = repository.saveCapturedTransaction(
                    parsed = parsed,
                    timestamp = date,
                    source = CaptureSource.SMS_IMPORT,
                    rawMessage = body,
                    dedupHash = hash
                )
                if (saved) {
                    imported++
                    accounts.add(parsed.accountName)
                } else {
                    duplicates++
                }
            }
        }

        SmsImportSummary(
            scannedMessages = scanned,
            importedCount = imported,
            skippedDuplicates = duplicates,
            accountsFound = accounts
        )
    }
}
