package com.example

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import java.io.File
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.performSignOut
import com.example.data.local.BudgetEntity
import com.example.data.local.ParserRuleEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.FinancialProvider
import com.example.ui.ActivityFilter
import com.example.ui.LedgerViewModel
import com.example.ui.components.BudgetEditorDialog
import com.example.ui.components.ManualEntrySheet
import com.example.ui.components.RuleEditorSheet
import com.example.ui.components.TransactionDetailSheet
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.CediLedgerTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class AppDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    OVERVIEW("Overview", Icons.Rounded.Home, Icons.Outlined.Home),
    ACTIVITY("Activity", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    BUDGETS("Budgets", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    TOOLS("Tools", Icons.Rounded.Build, Icons.Outlined.Build)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CediLedgerTheme {
                CediLedgerRoot()
            }
        }
    }
}

@Composable
private fun CediLedgerRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            CediLedgerHome(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CediLedgerHome(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: LedgerViewModel = viewModel(
        key = currentUserId,
        factory = LedgerViewModel.provideFactory(application, currentUserId)
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var destination by remember { mutableStateOf(AppDestination.OVERVIEW) }
    var activityInitialFilter by remember { mutableStateOf(ActivityFilter.ALL) }
    var toolsInitialTab by remember { mutableIntStateOf(0) }

    // Modals & sheets state
    var showManualEntry by remember { mutableStateOf(false) }
    var selectedTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var showRuleEditor by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<ParserRuleEntity?>(null) }
    var prefillRuleProvider by remember { mutableStateOf<FinancialProvider?>(null) }
    var prefillRuleSample by remember { mutableStateOf<String?>(null) }
    var prefillRuleSender by remember { mutableStateOf<String?>(null) }

    // SMS permissions check
    fun hasSmsPermissions(): Boolean {
        val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        val receive = ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        return read && receive
    }
    var smsPermissionGranted by remember { mutableStateOf(hasSmsPermissions()) }
    var pendingScanAfterPermission by remember { mutableStateOf<Int?>(null) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = (results[Manifest.permission.READ_SMS] == true) &&
            (results[Manifest.permission.RECEIVE_SMS] == true)
        smsPermissionGranted = granted
        if (granted && pendingScanAfterPermission != null) {
            viewModel.scanInbox(pendingScanAfterPermission)
            pendingScanAfterPermission = null
        } else if (!granted) {
            pendingScanAfterPermission = null
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.exportEvents.collect { (fileName, payload) ->
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, fileName)
            outFile.writeText(payload, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val mime = when {
                fileName.endsWith(".csv") -> "text/csv"
                fileName.endsWith(".html") -> "text/html"
                else -> "application/json"
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share $fileName"))
        }
    }

    val requestSmsAndScan: (Int?) -> Unit = { days ->
        if (hasSmsPermissions()) {
            smsPermissionGranted = true
            viewModel.scanInbox(days)
        } else {
            pendingScanAfterPermission = days ?: 30
            smsPermissionLauncher.launch(
                arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "CediLedger",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.syncCloud(silent = false) },
                            enabled = !state.isSyncing,
                            modifier = Modifier.testTag("topbar_sync_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (state.pendingSyncCount > 0) {
                                        Badge { Text("${state.pendingSyncCount}") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudSync,
                                    contentDescription = "Sync cloud backup",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            floatingActionButton = {
                if (destination == AppDestination.OVERVIEW || destination == AppDestination.ACTIVITY) {
                    FloatingActionButton(
                        onClick = { showManualEntry = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_manual_entry")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add manual entry")
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppDestination.entries.forEach { dest ->
                            val selected = destination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (dest == AppDestination.ACTIVITY) activityInitialFilter = ActivityFilter.ALL
                                    destination = dest
                                },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest == AppDestination.ACTIVITY && state.needsReviewCount > 0) {
                                                Badge { Text("${state.needsReviewCount}") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        AppDestination.entries.forEach { dest ->
                            val selected = destination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (dest == AppDestination.ACTIVITY) activityInitialFilter = ActivityFilter.ALL
                                    destination = dest
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        when (destination) {
                            AppDestination.OVERVIEW -> OverviewScreen(
                                state = state,
                                smsPermissionGranted = smsPermissionGranted,
                                onPreviousMonth = viewModel::selectPreviousMonth,
                                onNextMonth = viewModel::selectNextMonth,
                                onScanInbox = { requestSmsAndScan(30) },
                                onOpenPasteTester = {
                                    toolsInitialTab = 0
                                    destination = AppDestination.TOOLS
                                },
                                onOpenManualEntry = { showManualEntry = true },
                                onSyncCloud = { viewModel.syncCloud(silent = false) },
                                onOpenReviewQueue = {
                                    activityInitialFilter = ActivityFilter.REVIEW
                                    destination = AppDestination.ACTIVITY
                                },
                                onOpenBudgets = { destination = AppDestination.BUDGETS },
                                onOpenAllActivity = {
                                    activityInitialFilter = ActivityFilter.ALL
                                    destination = AppDestination.ACTIVITY
                                },
                                onSelectTransaction = { selectedTx = it },
                                onDeleteTransactions = viewModel::deleteTransactions
                            )
                            AppDestination.ACTIVITY -> ActivityScreen(
                                state = state,
                                initialFilter = activityInitialFilter,
                                onSelectTransaction = { selectedTx = it },
                                onDeleteTransactions = viewModel::deleteTransactions
                            )
                            AppDestination.BUDGETS -> BudgetsScreen(
                                state = state,
                                onAddBudget = {
                                    editingBudget = null
                                    showBudgetDialog = true
                                },
                                onEditBudget = { b ->
                                    editingBudget = b
                                    showBudgetDialog = true
                                },
                                onDeleteBudget = viewModel::deleteBudget
                            )
                            AppDestination.TOOLS -> ToolsScreen(
                                state = state,
                                userEmail = userEmail,
                                smsPermissionGranted = smsPermissionGranted,
                                initialTab = toolsInitialTab,
                                onRequestSmsPermission = {
                                    smsPermissionLauncher.launch(
                                        arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
                                    )
                                },
                                onScanInbox = requestSmsAndScan,
                                onTestSms = viewModel::testSmsInput,
                                onSaveParsedOutcome = viewModel::saveLastParsedOutcome,
                                onClearParsePreview = viewModel::clearParsePreview,
                                onAddRule = {
                                    editingRule = null
                                    prefillRuleProvider = null
                                    prefillRuleSample = null
                                    prefillRuleSender = null
                                    showRuleEditor = true
                                },
                                onEditRule = { r ->
                                    editingRule = r
                                    prefillRuleProvider = null
                                    prefillRuleSample = null
                                    prefillRuleSender = null
                                    showRuleEditor = true
                                },
                                onToggleRule = viewModel::toggleRule,
                                onDeleteRule = viewModel::deleteRule,
                                onResetDefaultRules = viewModel::resetDefaultRules,
                                onSaveSettings = viewModel::saveSettings,
                                onSyncCloud = { viewModel.syncCloud(silent = false) },
                                onExportCsv = viewModel::exportCsv,
                                onExportJson = viewModel::exportJson,
                                onShareWebDashboard = {
                                    val html = context.assets.open("cediledger-dashboard.html")
                                        .bufferedReader()
                                        .use { it.readText() }
                                    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                                    val outFile = File(exportDir, "cediledger-dashboard.html")
                                    outFile.writeText(html, Charsets.UTF_8)
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        outFile
                                    )
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/html"
                                        putExtra(Intent.EXTRA_SUBJECT, "CediLedger Laptop Dashboard")
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Send Dashboard to Laptop"))
                                },
                                onSignOut = {
                                    performSignOut(credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showManualEntry) {
        ManualEntrySheet(
            onDismiss = { showManualEntry = false },
            onSave = { type, provider, amount, fee, eLevy, counterparty, category, ref, note ->
                viewModel.saveManualTransaction(type, provider, amount, fee, eLevy, counterparty, category, ref, note)
                showManualEntry = false
            }
        )
    }

    selectedTx?.let { tx ->
        val children = state.transactions.filter { it.parentTransactionId == tx.id }
        TransactionDetailSheet(
            tx = tx,
            linkedChildren = children,
            onDismiss = { selectedTx = null },
            onUpdate = { updated ->
                viewModel.updateTransaction(updated)
                selectedTx = null
            },
            onDelete = { id ->
                viewModel.deleteTransaction(id)
                selectedTx = null
            },
            onCreateRuleFromSms = { draft ->
                selectedTx = null
                editingRule = null
                prefillRuleProvider = draft.provider
                prefillRuleSample = draft.sanitizedExcerpt
                prefillRuleSender = draft.smsSender
                toolsInitialTab = 1
                destination = AppDestination.TOOLS
                showRuleEditor = true
            }
        )
    }

    if (showBudgetDialog) {
        BudgetEditorDialog(
            existing = editingBudget,
            onDismiss = { showBudgetDialog = false; editingBudget = null },
            onSave = { cat, limit, threshold ->
                viewModel.saveBudget(cat, limit, threshold)
                showBudgetDialog = false
                editingBudget = null
            }
        )
    }

    if (showRuleEditor) {
        RuleEditorSheet(
            existingRule = editingRule,
            prefillProvider = prefillRuleProvider,
            prefillSample = prefillRuleSample,
            prefillSender = prefillRuleSender,
            onDismiss = { showRuleEditor = false; editingRule = null },
            onSave = viewModel::saveRule
        )
    }
}
