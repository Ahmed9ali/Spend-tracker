package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CalendarViewMonth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppThemeMode
import com.example.data.local.CurrencyPreferenceStore
import com.example.ui.ExpenseUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    uiState: ExpenseUiState,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onCurrencySelected: (String) -> Unit,
    onToggleContinuousVoiceMode: (Boolean) -> Unit,
    onToggleDefaultMonthView: (Boolean) -> Unit,
    onSetMonthlyBudget: (Double) -> Unit,
    onOpenAddExpense: () -> Unit,
    onExportMonthPdf: () -> Unit,
    onClearAllExpenses: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var showBudgetDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    if (showBudgetDialog) {
        MonthlyBudgetDialog(
            currentBudget = uiState.monthlyBudget,
            currencySymbol = uiState.currencySymbol,
            onDismiss = { showBudgetDialog = false },
            onSave = { amount ->
                onSetMonthlyBudget(amount)
                showBudgetDialog = false
            },
        )
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text("Clear all expenses?") },
            text = {
                Text(
                    "This removes all ${uiState.totalExpenseCount} recorded expenses from the local database. Saved PDF reports will remain untouched.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllExpenses()
                        showClearConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_clear_expenses_button"),
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "settings_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to expenses",
                    )
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // --- Quick Actions ---
        item(key = "section_actions") {
            SettingsSectionLabel("Quick Actions")
        }
        item(key = "action_add_expense") {
            SettingsActionCard(
                icon = Icons.Rounded.AddCircleOutline,
                iconTint = MaterialTheme.colorScheme.primary,
                title = "Add Expense Manually",
                subtitle = "Log an item with quantity, unit, date, and category",
                shape = settingsCardShape(0, 2),
                onClick = onOpenAddExpense,
                testTag = "settings_add_expense_button",
            )
        }
        item(key = "action_export_pdf") {
            SettingsActionCard(
                icon = Icons.Rounded.PictureAsPdf,
                iconTint = MaterialTheme.colorScheme.secondary,
                title = "Export Monthly PDF",
                subtitle = "Generate ${uiState.selectedMonth.formatMonthYear()} statement",
                shape = settingsCardShape(1, 2),
                onClick = onExportMonthPdf,
                testTag = "settings_export_pdf_button",
            )
        }

        // --- Appearance & Currency ---
        item(key = "section_appearance") {
            SettingsSectionLabel("Appearance & Currency")
        }
        item(key = "setting_theme") {
            Surface(
                shape = settingsCardShape(0, 2),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsIconBox(
                        icon = if (isDarkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Theme",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (isDarkTheme) "Night theme active" else "Day theme active",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ButtonGroup(
                        overflowIndicator = { menuState ->
                            ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                        },
                    ) {
                        toggleableItem(
                            checked = !isDarkTheme,
                            onCheckedChange = { onSelectThemeMode(AppThemeMode.DAY) },
                            label = "Day",
                        )
                        toggleableItem(
                            checked = isDarkTheme,
                            onCheckedChange = { onSelectThemeMode(AppThemeMode.NIGHT) },
                            label = "Night",
                        )
                    }
                }
            }
        }
        item(key = "setting_currency") {
            Surface(
                shape = settingsCardShape(1, 2),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SettingsIconBox(
                            icon = Icons.Rounded.Payments,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Currency",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Used across ledger, trends, and PDF statements",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    ButtonGroup(
                        overflowIndicator = { menuState ->
                            ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CurrencyPreferenceStore.SUPPORTED_CURRENCIES.forEach { sym ->
                            toggleableItem(
                                checked = uiState.currencySymbol == sym,
                                onCheckedChange = { onCurrencySelected(sym) },
                                label = sym,
                            )
                        }
                    }
                }
            }
        }

        // --- Voice & Ledger Preferences ---
        item(key = "section_behavior") {
            SettingsSectionLabel("Voice & Ledger")
        }
        item(key = "setting_continuous_loop") {
            SettingsToggleCard(
                icon = Icons.Rounded.Repeat,
                iconTint = MaterialTheme.colorScheme.primary,
                title = "Continuous Voice Loop",
                subtitle = "Automatically keep listening after each logged utterance",
                checked = uiState.continuousVoiceMode,
                onCheckedChange = onToggleContinuousVoiceMode,
                shape = settingsCardShape(0, 3),
                testTag = "settings_continuous_voice_switch",
            )
        }
        item(key = "setting_default_month_view") {
            SettingsToggleCard(
                icon = Icons.Rounded.CalendarViewMonth,
                iconTint = MaterialTheme.colorScheme.secondary,
                title = "Default Month View",
                subtitle = "Open the full monthly ledger instead of daily view",
                checked = uiState.defaultMonthView,
                onCheckedChange = onToggleDefaultMonthView,
                shape = settingsCardShape(1, 3),
                testTag = "settings_default_month_switch",
            )
        }
        item(key = "setting_monthly_budget") {
            val budgetLabel = if (uiState.monthlyBudget > 0.0) {
                FormatUtils.formatCurrency(uiState.monthlyBudget, uiState.currencySymbol)
            } else {
                "Not set — tap to configure"
            }
            SettingsActionCard(
                icon = Icons.Rounded.Savings,
                iconTint = MaterialTheme.colorScheme.tertiary,
                title = "Monthly Budget Target",
                subtitle = budgetLabel,
                shape = settingsCardShape(2, 3),
                onClick = { showBudgetDialog = true },
                testTag = "settings_monthly_budget_button",
            )
        }

        // --- Data & Storage ---
        item(key = "section_data") {
            SettingsSectionLabel("Data & Storage")
        }
        item(key = "setting_storage_summary") {
            Surface(
                shape = settingsCardShape(0, 2),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsIconBox(
                        icon = Icons.Rounded.Storage,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Local Database & Statements",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${uiState.totalExpenseCount} expenses • ${uiState.savedReports.size} PDF reports stored locally",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item(key = "setting_clear_expenses") {
            Surface(
                onClick = {
                    if (uiState.totalExpenseCount > 0) {
                        showClearConfirmDialog = true
                    }
                },
                enabled = uiState.totalExpenseCount > 0,
                shape = settingsCardShape(1, 2),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_clear_expenses_button"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsIconBox(
                        icon = Icons.Rounded.DeleteForever,
                        tint = if (uiState.totalExpenseCount > 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Clear All Expenses",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (uiState.totalExpenseCount > 0) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            text = if (uiState.totalExpenseCount > 0) {
                                "Delete all saved entries from Room storage"
                            } else {
                                "Ledger is already empty"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyBudgetDialog(
    currentBudget: Double,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit,
) {
    var budgetText by remember {
        mutableStateOf(
            if (currentBudget > 0.0) {
                if (currentBudget % 1.0 == 0.0) currentBudget.toInt().toString() else currentBudget.toString()
            } else {
                ""
            },
        )
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Monthly Budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Set a monthly spending target to track your progress in Trends.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = {
                        budgetText = it
                        errorText = null
                    },
                    label = { Text("Monthly limit ($currencySymbol)") },
                    placeholder = { Text("e.g., 15000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_amount_input"),
                )
                errorText?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = budgetText.trim()
                    if (trimmed.isEmpty()) {
                        onSave(0.0)
                    } else {
                        val parsed = trimmed.toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0) {
                            errorText = "Enter an amount greater than 0, or leave empty to clear."
                        } else {
                            onSave(parsed)
                        }
                    }
                },
                modifier = Modifier.testTag("save_budget_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (currentBudget > 0.0) {
                    TextButton(onClick = { onSave(0.0) }) {
                        Text("Clear")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}

@Composable
private fun SettingsSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp),
    )
}

@Composable
private fun SettingsIconBox(
    icon: ImageVector,
    tint: Color,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun SettingsActionCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsIconBox(icon = icon, tint = iconTint)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsToggleCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shape: RoundedCornerShape,
    testTag: String,
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsIconBox(icon = icon, tint = iconTint)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(4.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag),
            )
        }
    }
}

private fun settingsCardShape(index: Int, totalCount: Int): RoundedCornerShape {
    return when {
        totalCount <= 1 -> RoundedCornerShape(22.dp)
        index == 0 -> RoundedCornerShape(
            topStart = 22.dp,
            topEnd = 22.dp,
            bottomStart = 6.dp,
            bottomEnd = 6.dp,
        )
        index == totalCount - 1 -> RoundedCornerShape(
            topStart = 6.dp,
            topEnd = 6.dp,
            bottomStart = 22.dp,
            bottomEnd = 22.dp,
        )
        else -> RoundedCornerShape(6.dp)
    }
}
