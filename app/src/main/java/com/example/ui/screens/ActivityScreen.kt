package com.example.ui.screens

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.TransactionEntity
import com.example.ui.ActivityFilterType
import com.example.ui.MasaryUiState
import com.example.ui.components.TransactionRowCard

@Composable
fun ActivityScreen(
    uiState: MasaryUiState,
    onSearchChange: (String) -> Unit,
    onFilterTypeChange: (ActivityFilterType) -> Unit,
    onAccountFilterToggle: (String?) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Activity (${uiState.filteredTransactions.size})",
                style = MaterialTheme.typography.headlineMedium
            )

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search merchant, bank, category…") },
                leadingIcon = {
                    Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(imageVector = Icons.Filled.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("activity_search_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.activityFilterType == ActivityFilterType.ALL,
                    onClick = { onFilterTypeChange(ActivityFilterType.ALL) },
                    label = { Text("All") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = uiState.activityFilterType == ActivityFilterType.EXPENSE,
                    onClick = { onFilterTypeChange(ActivityFilterType.EXPENSE) },
                    label = { Text("Expenses") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = uiState.activityFilterType == ActivityFilterType.INCOME,
                    onClick = { onFilterTypeChange(ActivityFilterType.INCOME) },
                    label = { Text("Income") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }

            if (uiState.accounts.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.accounts, key = { it.name }) { acc ->
                        FilterChip(
                            selected = uiState.selectedAccountFilter.equals(acc.name, ignoreCase = true),
                            onClick = { onAccountFilterToggle(acc.name) },
                            label = { Text(acc.name) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
            }

            if (uiState.filteredTransactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No matching transactions.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("activity_transactions_list"),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.filteredTransactions, key = { it.id }) { tx ->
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
}
