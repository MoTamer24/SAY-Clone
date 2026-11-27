package com.example.parser

import com.example.data.AccountKind

object AccountKindResolver {
    fun resolve(accountName: String): AccountKind {
        val lower = accountName.lowercase()
        return when {
            lower == "cash" || lower == "كاش" -> AccountKind.CASH
            lower.contains("instapay") -> AccountKind.INSTAPAY
            lower.contains("cash") ||
                lower.contains("telda") ||
                lower.contains("klivvr") ||
                lower.contains("nexta") ||
                lower.contains("fawry") ||
                lower.contains("we pay") ||
                lower.contains("wallet") -> AccountKind.WALLET
            else -> AccountKind.BANK
        }
    }
}
