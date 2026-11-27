package com.example.capture

import android.app.Notification
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.MasaryApplication
import com.example.data.CaptureSource
import com.example.data.FinanceRepository
import com.example.parser.EgyptianBankParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FinanceNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val packageName = sbn.packageName ?: return

        // Ignore own package and group summary notifications
        if (packageName == applicationContext.packageName) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        // Explicitly ignore default SMS and messaging apps to avoid duplicate entries
        val defaultSmsPkg = runCatching { Telephony.Sms.getDefaultSmsPackage(this) }.getOrNull()
        if (packageName == defaultSmsPkg || ignoredMessagingPackages.contains(packageName)) {
            return
        }

        // Only inspect known Egyptian banking/wallet/InstaPay apps or finance-like packages
        if (!isFinancialAppPackage(packageName)) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val body = bigText.ifBlank { text }
        if (body.isBlank() && title.isBlank()) return

        val parsed = EgyptianBankParser.parse(
            rawBody = body,
            senderOrPackage = packageName,
            title = title
        ) ?: return

        val timestamp = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        val rawCombined = listOf(title, body).filter { it.isNotBlank() }.joinToString(" — ")
        val app = applicationContext as? MasaryApplication ?: return

        serviceScope.launch {
            val hash = FinanceRepository.computeDedupHash(
                sender = packageName,
                timestamp = timestamp,
                body = rawCombined
            )
            // FinanceRepository enforces 10-second deduplication for identical amounts
            app.repository.saveCapturedTransaction(
                parsed = parsed,
                timestamp = timestamp,
                source = CaptureSource.NOTIFICATION,
                rawMessage = rawCombined,
                dedupHash = hash
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private fun isFinancialAppPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        if (knownFinancePackages.contains(lower)) return true
        return financePackageKeywords.any { lower.contains(it) }
    }

    companion object {
        private val ignoredMessagingPackages = setOf(
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.samsung.android.messaging",
            "com.miui.sms",
            "com.oneplus.mms",
            "com.oppo.mms",
            "com.sonyericsson.conversations",
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "org.telegram.plus",
            "com.facebook.orca",
            "com.viber.voip",
            "org.thoughtcrime.securesms"
        )

        private val knownFinancePackages = setOf(
            "com.egyptianbanks.instapay",
            "com.nbe.alahly",
            "com.alahly.mobile",
            "com.banquemisr.bm",
            "com.cibeg.mobile",
            "com.qnbalahli.mobile",
            "com.emeint.android.myservices", // Ana Vodafone / Vodafone Cash
            "com.vodafone.cash",
            "com.orange.cash",
            "com.etisalat.cash",
            "com.te.wepay",
            "com.telda.app",
            "com.klivvr.app",
            "com.nexta.app",
            "com.fawry.myfawry",
            "com.hsbc.hsbcegypt",
            "com.alexbank.mobile",
            "com.aaib.mobile"
        )

        private val financePackageKeywords = listOf(
            "instapay", "bank", "cash", "wallet", "pay", "nbe", "cib", "qnb",
            "misr", "alahly", "telda", "klivvr", "nexta", "fawry", "hsbc", "aaib"
        )
    }
}
