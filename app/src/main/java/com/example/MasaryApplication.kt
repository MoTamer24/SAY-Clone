package com.example

import android.app.Application
import com.example.data.FinanceRepository
import com.example.data.MasaryDatabase

class MasaryApplication : Application() {
    val database: MasaryDatabase by lazy { MasaryDatabase.getInstance(this) }
    val repository: FinanceRepository by lazy { FinanceRepository(database) }
}
