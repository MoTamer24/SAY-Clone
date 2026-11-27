package com.example.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.MasaryApplication
import com.example.data.CaptureSource
import com.example.data.FinanceRepository
import com.example.parser.EgyptianBankParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmsTransactionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Group multi-part SMS by originating address
        val grouped = linkedMapOf<String, Pair<Long, StringBuilder>>()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: "SMS"
            val body = sms.messageBody ?: continue
            val ts = sms.timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
            val entry = grouped.getOrPut(sender) { ts to StringBuilder() }
            entry.second.append(body)
        }

        if (grouped.isEmpty()) return

        val pendingResult = goAsync()
        val app = context.applicationContext as? MasaryApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                for ((sender, pair) in grouped) {
                    val (timestamp, bodyBuilder) = pair
                    val fullBody = bodyBuilder.toString()
                    val parsed = EgyptianBankParser.parse(
                        rawBody = fullBody,
                        senderOrPackage = sender
                    ) ?: continue

                    val hash = FinanceRepository.computeDedupHash(sender, timestamp, fullBody)
                    app.repository.saveCapturedTransaction(
                        parsed = parsed,
                        timestamp = timestamp,
                        source = CaptureSource.SMS_LIVE,
                        rawMessage = fullBody,
                        dedupHash = hash
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
