package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.CaptureSource
import com.example.data.FinanceRepository
import com.example.data.MasaryDatabase
import com.example.data.TransactionType
import com.example.parser.EgyptianBankParser
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var database: MasaryDatabase
    private lateinit var repository: FinanceRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MasaryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = FinanceRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name matches Masary and INTERNET permission is absent`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Masary", appName)

        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertFalse("INTERNET permission must not exist", requested.contains(Manifest.permission.INTERNET))
    }

    @Test
    fun `ten second deduplication blocks duplicate SMS and notification for same amount`() = runTest {
        val parsedSms = EgyptianBankParser.parse(
            rawBody = "تم خصم مبلغ 450.00 جم لدى TALABAT. الرصيد المتاح 12,000.00 جم",
            senderOrPackage = "NBE"
        )!!
        val parsedNotif = EgyptianBankParser.parse(
            rawBody = "Purchase of EGP 450.00 at TALABAT",
            senderOrPackage = "com.nbe.alahly"
        )!!

        val t0 = 1_700_000_000_000L
        val firstSaved = repository.saveCapturedTransaction(
            parsed = parsedSms,
            timestamp = t0,
            source = CaptureSource.SMS_LIVE,
            rawMessage = parsedSms.normalizedMessage,
            dedupHash = "sms-1"
        )
        val duplicateSaved = repository.saveCapturedTransaction(
            parsed = parsedNotif,
            timestamp = t0 + 4_000L, // within 10s window
            source = CaptureSource.NOTIFICATION,
            rawMessage = parsedNotif.normalizedMessage,
            dedupHash = "notif-1"
        )
        val laterSaved = repository.saveCapturedTransaction(
            parsed = parsedNotif,
            timestamp = t0 + 15_000L, // outside 10s window
            source = CaptureSource.NOTIFICATION,
            rawMessage = parsedNotif.normalizedMessage,
            dedupHash = "notif-2"
        )

        assertTrue(firstSaved)
        assertFalse(duplicateSaved)
        assertTrue(laterSaved)
        assertEquals(2, repository.getAllTransactionsSnapshot().size)
        assertEquals(TransactionType.EXPENSE, repository.getAllTransactionsSnapshot().first().type)
    }
}
