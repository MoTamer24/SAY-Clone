package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CatBills
import com.example.ui.theme.CatFood
import com.example.ui.theme.CatOther
import com.example.ui.theme.CatShopping
import com.example.ui.theme.CatTransfers
import com.example.ui.theme.CatTransport

enum class TransactionType {
    EXPENSE,
    INCOME
}

enum class TransactionCategory(
    val displayName: String,
    val color: Color
) {
    Food("Food", CatFood),
    Transport("Transport", CatTransport),
    Bills("Bills", CatBills),
    Transfers("Transfers", CatTransfers),
    Shopping("Shopping", CatShopping),
    Other("Other", CatOther)
}

enum class CaptureSource(val label: String) {
    SMS_LIVE("SMS"),
    SMS_IMPORT("Imported SMS"),
    NOTIFICATION("Notification"),
    MANUAL("Manual")
}

enum class AccountKind(val label: String) {
    BANK("Bank"),
    WALLET("E-Wallet"),
    INSTAPAY("InstaPay"),
    CASH("Cash")
}
