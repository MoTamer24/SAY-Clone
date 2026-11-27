package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["dedupHash"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val amount: Double,
    val type: TransactionType,
    val accountName: String,
    val merchant: String,
    val category: TransactionCategory,
    val remainingBalance: Double? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val rawMessage: String? = null,
    val source: CaptureSource = CaptureSource.MANUAL,
    val dedupHash: String? = null
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val name: String,
    val latestBalance: Double? = null,
    val lastUpdated: Long = System.currentTimeMillis(),
    val accountKind: AccountKind = AccountKind.BANK
)
