package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TransactionCategory
import com.example.data.TransactionEntity
import com.example.data.TransactionType
import com.example.parser.ArabicTextNormalizer

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorSheet(
    editingTransaction: TransactionEntity?,
    knownAccounts: List<String>,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        amount: Double,
        type: TransactionType,
        accountName: String,
        merchant: String,
        category: TransactionCategory,
        remainingBalance: Double?
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var amountText by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.amount?.toString() ?: "")
    }
    var txType by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.type ?: TransactionType.EXPENSE)
    }
    var accountName by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.accountName ?: "Cash")
    }
    var merchant by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.merchant ?: "")
    }
    var category by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.category ?: TransactionCategory.Other)
    }
    var balanceText by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.remainingBalance?.toString() ?: "")
    }
    var amountError by remember { mutableStateOf(false) }

    val quickAccounts = remember(knownAccounts) {
        (listOf("Cash", "InstaPay", "Vodafone Cash", "NBE", "CIB", "Banque Misr") + knownAccounts)
            .distinct()
            .take(8)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(
                    if (editingTransaction == null) R.string.add_transaction_title else R.string.edit_transaction_title
                ),
                style = MaterialTheme.typography.headlineMedium
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = txType == TransactionType.EXPENSE,
                    onClick = { txType = TransactionType.EXPENSE },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("type_expense_btn")
                ) {
                    Text("Expense")
                }
                SegmentedButton(
                    selected = txType == TransactionType.INCOME,
                    onClick = { txType = TransactionType.INCOME },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("type_income_btn")
                ) {
                    Text("Income")
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = ArabicTextNormalizer.normalize(it)
                    amountError = false
                },
                label = { Text(stringResource(R.string.amount_label)) },
                isError = amountError,
                supportingText = if (amountError) {
                    { Text("Enter a valid positive EGP amount") }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("amount_input")
            )

            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text(stringResource(R.string.merchant_label)) },
                placeholder = { Text("e.g., SuperMarket, Coffee, Salary") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("merchant_input")
            )

            Text(
                text = stringResource(R.string.account_label),
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickAccounts.forEach { acc ->
                    FilterChip(
                        selected = accountName.equals(acc, ignoreCase = true),
                        onClick = { accountName = acc },
                        label = { Text(acc) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
            OutlinedTextField(
                value = accountName,
                onValueChange = { accountName = it },
                label = { Text("Custom Account Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_input")
            )

            Text(
                text = stringResource(R.string.category_label),
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TransactionCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.displayName) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }

            OutlinedTextField(
                value = balanceText,
                onValueChange = { balanceText = ArabicTextNormalizer.normalize(it) },
                label = { Text(stringResource(R.string.remaining_balance_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("balance_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (editingTransaction != null && onDelete != null) {
                    OutlinedButton(
                        onClick = {
                            onDelete(editingTransaction.id)
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sheet_delete_button")
                    ) {
                        Text(stringResource(R.string.delete_transaction))
                    }
                }

                Button(
                    onClick = {
                        val parsedAmount = amountText.replace(",", "").toDoubleOrNull()
                        if (parsedAmount == null || parsedAmount <= 0.0) {
                            amountError = true
                            return@Button
                        }
                        val parsedBalance = balanceText.replace(",", "").toDoubleOrNull()
                        onSave(
                            editingTransaction?.id,
                            parsedAmount,
                            txType,
                            accountName,
                            merchant,
                            category,
                            parsedBalance
                        )
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("save_transaction_button")
                ) {
                    Text(stringResource(R.string.save_transaction))
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
