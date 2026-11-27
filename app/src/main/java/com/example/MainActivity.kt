package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.capture.PermissionUtils
import com.example.data.TransactionEntity
import com.example.ui.MasaryViewModel
import com.example.ui.components.TransactionEditorSheet
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MasaryTheme

enum class MasaryTab {
    DASHBOARD,
    ACTIVITY,
    SETTINGS
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MasaryTheme {
                MasaryAppRoot()
            }
        }
    }
}

@Composable
fun MasaryAppRoot(
    viewModel: MasaryViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val parserTestResult by viewModel.parserTestResult.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MasaryTab.DASHBOARD) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    // Refresh permissions whenever returning from Android System Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    val backupOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackup(uri)
        }
    }

    val requestSmsPermissions = {
        smsPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.RECEIVE_SMS,
                Manifest.permission.READ_SMS
            )
        )
    }

    // Back navigation from secondary tabs returns to Dashboard
    BackHandler(enabled = currentTab != MasaryTab.DASHBOARD) {
        currentTab = MasaryTab.DASHBOARD
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (currentTab != MasaryTab.SETTINGS) {
                FloatingActionButton(
                    onClick = {
                        editingTransaction = null
                        showEditorSheet = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_cash_fab")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.add_transaction_title)
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(
                windowInsets = WindowInsets.navigationBars
            ) {
                NavigationBarItem(
                    selected = currentTab == MasaryTab.DASHBOARD,
                    onClick = { currentTab = MasaryTab.DASHBOARD },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == MasaryTab.DASHBOARD) {
                                Icons.Filled.Dashboard
                            } else {
                                Icons.Outlined.Dashboard
                            },
                            contentDescription = stringResource(R.string.nav_dashboard)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_dashboard)) },
                    modifier = Modifier.testTag("nav_dashboard")
                )
                NavigationBarItem(
                    selected = currentTab == MasaryTab.ACTIVITY,
                    onClick = { currentTab = MasaryTab.ACTIVITY },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == MasaryTab.ACTIVITY) {
                                Icons.Filled.ReceiptLong
                            } else {
                                Icons.Outlined.ReceiptLong
                            },
                            contentDescription = stringResource(R.string.nav_activity)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_activity)) },
                    modifier = Modifier.testTag("nav_activity")
                )
                NavigationBarItem(
                    selected = currentTab == MasaryTab.SETTINGS,
                    onClick = { currentTab = MasaryTab.SETTINGS },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == MasaryTab.SETTINGS) {
                                Icons.Filled.Settings
                            } else {
                                Icons.Outlined.Settings
                            },
                            contentDescription = stringResource(R.string.nav_settings)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_settings)) },
                    modifier = Modifier.testTag("nav_settings")
                )
            }
        }
    ) { innerPadding ->
        val screenModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(top = 8.dp)

        when (currentTab) {
            MasaryTab.DASHBOARD -> {
                DashboardScreen(
                    uiState = uiState,
                    onGrantSmsClick = requestSmsPermissions,
                    onOpenNotificationSettingsClick = {
                        PermissionUtils.openNotificationListenerSettings(context)
                    },
                    onOpenAppInfoClick = {
                        PermissionUtils.openAppInfoSettings(context)
                    },
                    onImportPastSmsClick = {
                        if (uiState.permissions.smsReadGranted) {
                            viewModel.importPastSms()
                        } else {
                            requestSmsPermissions()
                        }
                    },
                    onAccountClick = { accountName ->
                        viewModel.toggleAccountFilter(accountName)
                    },
                    onViewAllTransactions = { currentTab = MasaryTab.ACTIVITY },
                    onEditTransaction = { tx ->
                        editingTransaction = tx
                        showEditorSheet = true
                    },
                    onDeleteTransaction = { id ->
                        viewModel.deleteTransaction(id)
                    },
                    modifier = screenModifier
                )
            }

            MasaryTab.ACTIVITY -> {
                ActivityScreen(
                    uiState = uiState,
                    onSearchChange = viewModel::setSearchQuery,
                    onFilterTypeChange = viewModel::setActivityFilterType,
                    onAccountFilterToggle = viewModel::toggleAccountFilter,
                    onEditTransaction = { tx ->
                        editingTransaction = tx
                        showEditorSheet = true
                    },
                    onDeleteTransaction = viewModel::deleteTransaction,
                    modifier = screenModifier
                )
            }

            MasaryTab.SETTINGS -> {
                SettingsScreen(
                    uiState = uiState,
                    parserTestResult = parserTestResult,
                    onGrantSmsClick = requestSmsPermissions,
                    onOpenNotificationSettingsClick = {
                        PermissionUtils.openNotificationListenerSettings(context)
                    },
                    onOpenAppInfoClick = {
                        PermissionUtils.openAppInfoSettings(context)
                    },
                    onImportPastSmsClick = {
                        if (uiState.permissions.smsReadGranted) {
                            viewModel.importPastSms()
                        } else {
                            requestSmsPermissions()
                        }
                    },
                    onExportJsonClick = viewModel::exportJson,
                    onExportCsvClick = viewModel::exportCsv,
                    onImportBackupClick = {
                        backupOpenLauncher.launch(
                            arrayOf("application/json", "text/csv", "text/comma-separated-values", "*/*")
                        )
                    },
                    onTestParserClick = viewModel::testOfflineParser,
                    modifier = screenModifier
                )
            }
        }
    }

    if (showEditorSheet) {
        TransactionEditorSheet(
            editingTransaction = editingTransaction,
            knownAccounts = uiState.accounts.map { it.name },
            onDismiss = { showEditorSheet = false },
            onSave = { existingId, amount, type, account, merchant, category, balance ->
                viewModel.saveTransaction(
                    existingId = existingId,
                    amount = amount,
                    type = type,
                    accountName = account,
                    merchant = merchant,
                    category = category,
                    remainingBalance = balance
                )
            },
            onDelete = { id -> viewModel.deleteTransaction(id) }
        )
    }
}
