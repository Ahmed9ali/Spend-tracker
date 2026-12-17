package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AppThemeMode
import com.example.data.model.ExpenseEntity
import com.example.ui.AppTab
import com.example.ui.ExpenseViewModel
import com.example.ui.components.AddEditExpenseDialog
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrendsScreen
import com.example.ui.theme.SpeakSpendTheme
import com.example.voice.OnDeviceSpeechController
import com.example.voice.SpeechUiState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: ExpenseViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val isDarkTheme = when (uiState.themeMode) {
                AppThemeMode.DAY -> false
                AppThemeMode.NIGHT -> true
                null -> isSystemInDarkTheme()
            }
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? Activity)?.window
                    if (window != null) {
                        WindowCompat.getInsetsController(window, view).apply {
                            isAppearanceLightStatusBars = !isDarkTheme
                            isAppearanceLightNavigationBars = !isDarkTheme
                        }
                    }
                }
            }
            SpeakSpendTheme(darkTheme = isDarkTheme) {
                SpeakSpendApp(
                    viewModel = viewModel,
                    isDarkTheme = isDarkTheme,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpeakSpendApp(
    viewModel: ExpenseViewModel = viewModel(),
    isDarkTheme: Boolean = isSystemInDarkTheme(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showSettings by remember { mutableStateOf(false) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var manualItemHint by remember { mutableStateOf("") }

    val speechController = remember(context) {
        OnDeviceSpeechController(
            context = context,
            onFinalTranscript = { spokenText ->
                viewModel.processNaturalInput(
                    transcript = spokenText,
                    onUnparseable = { unparsed ->
                        editingExpense = null
                        manualItemHint = unparsed
                        showAddEditDialog = true
                    },
                )
            },
        )
    }

    DisposableEffect(speechController) {
        onDispose { speechController.stopAndDestroy() }
    }

    val speechState by speechController.state.collectAsStateWithLifecycle()
    val isListening = speechState is SpeechUiState.Listening

    LaunchedEffect(uiState.continuousVoiceMode) {
        speechController.setContinuousMode(uiState.continuousVoiceMode)
    }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            viewModel.selectTab(AppTab.EXPENSES)
            speechController.startListening()
        } else {
            viewModel.showStatusMessage("Microphone denied. You can still type natural phrases anytime.")
        }
    }

    fun handleMicTrigger() {
        if (isListening) {
            speechController.stopListening()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        hasMicPermission = granted
        if (granted) {
            viewModel.selectTab(AppTab.EXPENSES)
            speechController.startListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    BackHandler(enabled = !showSettings && uiState.currentTab != AppTab.EXPENSES) {
        viewModel.selectTab(AppTab.EXPENSES)
    }

    if (showAddEditDialog) {
        AddEditExpenseDialog(
            initialExpense = editingExpense,
            initialDate = uiState.selectedDate,
            initialItemHint = manualItemHint,
            currencySymbol = uiState.currencySymbol,
            onDismiss = {
                showAddEditDialog = false
                editingExpense = null
                manualItemHint = ""
            },
            onDelete = { id ->
                viewModel.deleteExpense(id)
                showAddEditDialog = false
                editingExpense = null
                manualItemHint = ""
            },
            onSave = { id, itemName, qty, unit, cost, category, date ->
                viewModel.saveExpense(
                    existingId = id,
                    itemName = itemName,
                    quantity = qty,
                    unit = unit,
                    cost = cost,
                    category = category,
                    date = date,
                )
                showAddEditDialog = false
                editingExpense = null
                manualItemHint = ""
            },
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 84.dp),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.statusBars),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
            ) {
                if (showSettings) {
                    SettingsScreen(
                        uiState = uiState,
                        isDarkTheme = isDarkTheme,
                        onBack = { showSettings = false },
                        onSelectThemeMode = viewModel::setThemeMode,
                        onCurrencySelected = viewModel::setCurrencySymbol,
                        onToggleContinuousVoiceMode = viewModel::setContinuousVoiceMode,
                        onToggleDefaultMonthView = viewModel::setDefaultMonthView,
                        onSetMonthlyBudget = viewModel::setMonthlyBudget,
                        onOpenAddExpense = {
                            editingExpense = null
                            manualItemHint = ""
                            showAddEditDialog = true
                        },
                        onExportMonthPdf = {
                            showSettings = false
                            viewModel.exportMonthPdf()
                        },
                        onClearAllExpenses = viewModel::clearAllExpenses,
                    )
                } else {
                    Crossfade(
                        targetState = uiState.currentTab,
                        label = "tab_crossfade",
                    ) { activeTab ->
                        when (activeTab) {
                            AppTab.EXPENSES -> {
                                ExpensesScreen(
                                    uiState = uiState,
                                    speechState = speechState,
                                    continuousMode = uiState.continuousVoiceMode,
                                    hasMicPermission = hasMicPermission,
                                    onMicClick = ::handleMicTrigger,
                                    onToggleContinuousMode = viewModel::setContinuousVoiceMode,
                                    onSubmitNaturalText = { input ->
                                        viewModel.processNaturalInput(
                                            transcript = input,
                                            onUnparseable = { unparsed ->
                                                editingExpense = null
                                                manualItemHint = unparsed
                                                showAddEditDialog = true
                                            },
                                        )
                                    },
                                    onUndoAutoSave = viewModel::undoLastAutoSave,
                                    onDismissAutoSave = viewModel::dismissAutoSavedBanner,
                                    onDismissSpeechError = speechController::clearError,
                                    onSelectDate = viewModel::selectDate,
                                    onSetShowEntireMonth = viewModel::setShowEntireMonth,
                                    onPreviousMonth = viewModel::previousMonth,
                                    onNextMonth = viewModel::nextMonth,
                                    onToggleCategoryFilter = viewModel::toggleCategoryFilter,
                                    onOpenAddDialog = {
                                        editingExpense = null
                                        manualItemHint = ""
                                        showAddEditDialog = true
                                    },
                                    onEditExpense = { expense ->
                                        editingExpense = expense
                                        manualItemHint = ""
                                        showAddEditDialog = true
                                    },
                                    onOpenSettings = { showSettings = true },
                                )
                            }

                            AppTab.TRENDS -> {
                                TrendsScreen(
                                    uiState = uiState,
                                    onPreviousMonth = viewModel::previousMonth,
                                    onNextMonth = viewModel::nextMonth,
                                    onExportMonthPdf = viewModel::exportMonthPdf,
                                    onJumpToDate = { date ->
                                        viewModel.selectDate(date)
                                        viewModel.selectTab(AppTab.EXPENSES)
                                    },
                                )
                            }

                            AppTab.REPORTS -> {
                                ReportsScreen(
                                    uiState = uiState,
                                    onExportMonthPdf = viewModel::exportMonthPdf,
                                    onExportDayPdf = viewModel::exportSelectedDayPdf,
                                    onExportAllPdf = viewModel::exportAllHistoryPdf,
                                    onDeleteReport = viewModel::deletePdfReport,
                                    onNotify = viewModel::showStatusMessage,
                                )
                            }
                        }
                    }

                    // --- Expressive Bottom Floating Toolbar + Voice Mic FAB ---
                HorizontalFloatingToolbar(
                    expanded = true,
                    colors = FloatingToolbarDefaults.standardFloatingToolbarColors(),
                    floatingActionButton = {
                        ToggleFloatingActionButton(
                            checked = isListening,
                            onCheckedChange = { handleMicTrigger() },
                            containerColor = ToggleFloatingActionButtonDefaults.containerColor(
                                initialColor = MaterialTheme.colorScheme.primary,
                                finalColor = MaterialTheme.colorScheme.secondary,
                            ),
                            modifier = Modifier.testTag("floating_mic_fab"),
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (isListening) "Stop voice capture" else "Speak expense",
                                tint = if (isListening) {
                                    MaterialTheme.colorScheme.onSecondary
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                },
                            )
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ToolbarTabButton(
                            selected = uiState.currentTab == AppTab.EXPENSES,
                            onClick = { viewModel.selectTab(AppTab.EXPENSES) },
                            icon = Icons.Rounded.ReceiptLong,
                            label = stringResource(R.string.tab_expenses),
                            testTag = "nav_tab_expenses",
                        )
                        ToolbarTabButton(
                            selected = uiState.currentTab == AppTab.TRENDS,
                            onClick = { viewModel.selectTab(AppTab.TRENDS) },
                            icon = Icons.Rounded.AutoGraph,
                            label = stringResource(R.string.tab_trends),
                            testTag = "nav_tab_trends",
                        )
                        ToolbarTabButton(
                            selected = uiState.currentTab == AppTab.REPORTS,
                            onClick = { viewModel.selectTab(AppTab.REPORTS) },
                            icon = Icons.Rounded.PictureAsPdf,
                            label = stringResource(R.string.tab_reports),
                            testTag = "nav_tab_reports",
                        )
                    }
                }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolbarTabButton(
    selected: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
) {
    ToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        modifier = Modifier.testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(18.dp),
        )
        if (selected) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}
