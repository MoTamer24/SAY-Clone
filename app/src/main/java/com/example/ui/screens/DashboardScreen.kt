package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TransactionEntity
import com.example.ui.MasaryUiState
import com.example.ui.components.AccountBalanceCard
import com.example.ui.components.NetBalanceHeroCard
import com.example.ui.components.OfflinePrivacyPill
import com.example.ui.components.PermissionsSetupBanner
import com.example.ui.components.SpendingBreakdownCard
import com.example.ui.components.TransactionRowCard

@Composable
fun DashboardScreen(
    uiState: MasaryUiState,
    onGrantSmsClick: () -> Unit,
    onOpenNotificationSettingsClick: () -> Unit,
    onOpenAppInfoClick: () -> Unit,
    onImportPastSmsClick: () -> Unit,
    onAccountClick: (String) -> Unit,
    onViewAllTransactions: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val recentTransactions = uiState.filteredTransactions.take(10)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("dashboard_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header with Brand + Offline Pill + Quick Import Past SMS
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        OfflinePrivacyPill()
                    }

                    FilledTonalButton(
                        onClick = onImportPastSmsClick,
                        enabled = !uiState.isImportingSms,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("import_past_sms_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        if (uiState.isImportingSms) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.DownloadForOffline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (uiState.isImportingSms) R.string.importing_sms else R.string.import_past_sms
                            ),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Permissions Setup Banner
            item {
                PermissionsSetupBanner(
                    permissions = uiState.permissions,
                    onGrantSmsClick = onGrantSmsClick,
                    onOpenNotificationSettingsClick = onOpenNotificationSettingsClick,
                    onOpenAppInfoClick = onOpenAppInfoClick
                )
            }

            // Total Net Balance Hero Card
            item {
                NetBalanceHeroCard(
                    totalNetBalance = uiState.totalNetBalance,
                    monthlyIncome = uiState.monthlyIncome,
                    monthlyExpense = uiState.monthlyExpense,
                    accountCount = uiState.accounts.size
                )
            }

            // Horizontal Bank / Wallet Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.accounts_section_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (uiState.selectedAccountFilter != null) {
                            TextButton(
                                onClick = { onAccountClick(uiState.selectedAccountFilter) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Clear filter (${uiState.selectedAccountFilter})")
                            }
                        }
                    }

                    if (uiState.accounts.isEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.AccountBalance,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.empty_accounts_title),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = stringResource(R.string.empty_accounts_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.accounts, key = { it.name }) { account ->
                                AccountBalanceCard(
                                    account = account,
                                    isSelected = uiState.selectedAccountFilter.equals(account.name, ignoreCase = true),
                                    onClick = { onAccountClick(account.name) }
                                )
                            }
                        }
                    }
                }
            }

            // Monthly Spending Breakdown
            item {
                SpendingBreakdownCard(
                    breakdown = uiState.categoryBreakdown,
                    totalMonthlyExpense = uiState.monthlyExpense
                )
            }

            // Recent Transactions Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.recent_transactions_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (uiState.allTransactions.isNotEmpty()) {
                        TextButton(
                            onClick = onViewAllTransactions,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("view_all_transactions_button")
                        ) {
                            Text(stringResource(R.string.view_all))
                        }
                    }
                }
            }

            if (recentTransactions.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = stringResource(R.string.empty_transactions_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = stringResource(R.string.empty_transactions_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            FilledTonalButton(
                                onClick = onImportPastSmsClick,
                                enabled = !uiState.isImportingSms,
                                colors = ButtonDefaults.filledTonalButtonColors(),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(stringResource(R.string.import_past_sms))
                            }
                        }
                    }
                }
            } else {
                items(recentTransactions, key = { it.id }) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        isDarkTheme = isDark,
                        onEditClick = { onEditTransaction(tx) },
                        onDeleteClick = { onDeleteTransaction(tx.id) }
                    )
                }
            }
        }
    }
}
