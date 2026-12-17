package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppThemeMode
import com.example.data.local.CurrencyPreferenceStore
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntity
import com.example.ui.DayExpenseGroup
import com.example.ui.ExpenseUiState
import com.example.ui.components.ExpressiveVoiceBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.AppDate
import com.example.util.FormatUtils
import com.example.voice.SpeechUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpensesScreen(
    uiState: ExpenseUiState,
    speechState: SpeechUiState,
    hasMicPermission: Boolean,
    onMicClick: () -> Unit,
    onSubmitNaturalText: (String) -> Unit,
    onUndoAutoSave: () -> Unit,
    onDismissAutoSave: () -> Unit,
    onDismissSpeechError: () -> Unit,
    onSelectDate: (AppDate) -> Unit,
    onSetShowEntireMonth: (Boolean) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleCategoryFilter: (ExpenseCategory?) -> Unit,
    onOpenAddDialog: () -> Unit,
    onEditExpense: (ExpenseEntity) -> Unit,
    onCurrencySelected: (String) -> Unit,
    isDarkTheme: Boolean,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var currencyMenuExpanded by remember { mutableStateOf(false) }
    var themeMenuExpanded by remember { mutableStateOf(false) }
    val today = remember { AppDate.today() }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.selectedDate.toEpochDay() * 86_400_000L,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onSelectDate(AppDate.fromUtcMillis(millis))
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    val listState = rememberLazyListState()
    val dateRowState = rememberLazyListState()

    val daysWithSpend = remember(uiState.dailyTrends) {
        uiState.dailyTrends.filter { it.total > 0.0 }.map { it.dayOfMonth }.toSet()
    }
    val monthDays = remember(uiState.selectedMonth) {
        (1..uiState.selectedMonth.daysInMonth()).map { dayNum ->
            AppDate(uiState.selectedMonth.year, uiState.selectedMonth.month, dayNum)
        }
    }

    LaunchedEffect(uiState.selectedDate, uiState.selectedMonth) {
        val targetIndex = (uiState.selectedDate.day - 1).coerceIn(0, (monthDays.size - 1).coerceAtLeast(0))
        if (monthDays.isNotEmpty()) {
            dateRowState.animateScrollToItem((targetIndex - 2).coerceAtLeast(0))
        }
    }

    LaunchedEffect(uiState.recentlyCreatedIds, uiState.dayGroups) {
        val recentIds = uiState.recentlyCreatedIds
        if (recentIds.isNotEmpty() && uiState.dayGroups.isNotEmpty()) {
            // 3 header items precede the day groups ("header", "voice_bar", "date_controls")
            var itemIndex = 3
            for (group in uiState.dayGroups) {
                itemIndex += 1 // group header
                val matchOffset = group.items.indexOfFirst { it.id in recentIds }
                if (matchOffset >= 0) {
                    listState.animateScrollToItem(itemIndex + matchOffset)
                    break
                }
                itemIndex += group.items.size
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // --- Top App Bar ---
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OfflineBolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.offline_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box {
                        FilledTonalIconButton(
                            onClick = { themeMenuExpanded = true },
                            modifier = Modifier.testTag("theme_selector_button"),
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) {
                                    Icons.Rounded.DarkMode
                                } else {
                                    Icons.Rounded.LightMode
                                },
                                contentDescription = stringResource(R.string.theme_selector),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = themeMenuExpanded,
                            onDismissRequest = { themeMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.theme_day)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.LightMode,
                                        contentDescription = null,
                                    )
                                },
                                trailingIcon = if (!isDarkTheme) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    onSelectThemeMode(AppThemeMode.DAY)
                                    themeMenuExpanded = false
                                },
                                modifier = Modifier.testTag("theme_option_day"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.theme_night)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DarkMode,
                                        contentDescription = null,
                                    )
                                },
                                trailingIcon = if (isDarkTheme) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    onSelectThemeMode(AppThemeMode.NIGHT)
                                    themeMenuExpanded = false
                                },
                                modifier = Modifier.testTag("theme_option_night"),
                            )
                        }
                    }

                    Box {
                        FilledTonalButton(
                            onClick = { currencyMenuExpanded = true },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("currency_selector_button"),
                        ) {
                            Text(
                                text = uiState.currencySymbol,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        DropdownMenu(
                            expanded = currencyMenuExpanded,
                            onDismissRequest = { currencyMenuExpanded = false },
                        ) {
                            CurrencyPreferenceStore.SUPPORTED_CURRENCIES.forEach { sym ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "$sym Currency",
                                            fontFamily = JetBrainsMonoFontFamily,
                                        )
                                    },
                                    onClick = {
                                        onCurrencySelected(sym)
                                        currencyMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    FilledTonalIconButton(
                        onClick = onOpenAddDialog,
                        modifier = Modifier.testTag("manual_add_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.add_manual_expense),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        // --- Expressive Voice Capture Card ---
        item(key = "voice_bar") {
            ExpressiveVoiceBar(
                speechState = speechState,
                currencySymbol = uiState.currencySymbol,
                lastAutoSaved = uiState.lastAutoSaved,
                hasMicPermission = hasMicPermission,
                onMicClick = onMicClick,
                onSubmitNaturalText = onSubmitNaturalText,
                onUndoAutoSave = onUndoAutoSave,
                onEditAutoSaved = onEditExpense,
                onDismissBanner = onDismissAutoSave,
                onDismissSpeechError = onDismissSpeechError,
            )
        }

        // --- Month Switcher, Scope Toggle & Date Picker ---
        item(key = "date_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onPreviousMonth,
                            modifier = Modifier.testTag("prev_month_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Previous month",
                            )
                        }
                        Text(
                            text = uiState.selectedMonth.formatMonthYear(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(
                            onClick = onNextMonth,
                            modifier = Modifier.testTag("next_month_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Next month",
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ButtonGroup(
                            overflowIndicator = { menuState ->
                                ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                            },
                        ) {
                            toggleableItem(
                                checked = !uiState.showEntireMonth,
                                onCheckedChange = { onSetShowEntireMonth(false) },
                                label = "Day",
                            )
                            toggleableItem(
                                checked = uiState.showEntireMonth,
                                onCheckedChange = { onSetShowEntireMonth(true) },
                                label = "Month",
                            )
                        }

                        IconButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.testTag("open_calendar_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Pick specific date",
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Horizontal scrollable daily date strip
                LazyRow(
                    state = dateRowState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(monthDays, key = { it.toEpochDay() }) { date ->
                        val isSelected = !uiState.showEntireMonth && date == uiState.selectedDate
                        val isToday = date == today
                        val hasExpenses = daysWithSpend.contains(date.day)
                        DatePillItem(
                            date = date,
                            isSelected = isSelected,
                            isToday = isToday,
                            hasExpenses = hasExpenses,
                            onClick = { onSelectDate(date) },
                        )
                    }
                }

                // Category quick filter toggles
                if (uiState.categoryBreakdowns.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ToggleButton(
                            checked = uiState.activeCategoryFilter == null,
                            onCheckedChange = { onToggleCategoryFilter(null) },
                        ) {
                            Text("All", style = MaterialTheme.typography.labelMedium)
                        }
                        uiState.categoryBreakdowns.forEach { breakdown ->
                            val cat = breakdown.category
                            ToggleButton(
                                checked = uiState.activeCategoryFilter == cat,
                                onCheckedChange = { onToggleCategoryFilter(cat) },
                            ) {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(cat.displayName, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // --- Expenses List or Empty State ---
        if (uiState.dayGroups.isEmpty()) {
            item(key = "empty_state") {
                EmptyLedgerCard(
                    selectedDate = uiState.selectedDate,
                    showEntireMonth = uiState.showEntireMonth,
                    selectedMonth = uiState.selectedMonth,
                    onOpenAddDialog = onOpenAddDialog,
                )
            }
        } else {
            uiState.dayGroups.forEach { group ->
                item(key = "group_header_${group.date.toEpochDay()}") {
                    DayGroupHeader(
                        group = group,
                        today = today,
                        currencySymbol = uiState.currencySymbol,
                        modifier = Modifier.animateItem(),
                    )
                }
                itemsIndexed(
                    items = group.items,
                    key = { _, item -> "expense_${item.id}" },
                ) { index, expense ->
                    val shape = segmentedCardShape(index = index, totalCount = group.items.size)
                    ExpenseItemCard(
                        expense = expense,
                        currencySymbol = uiState.currencySymbol,
                        shape = shape,
                        isRecentlyAdded = expense.id in uiState.recentlyCreatedIds,
                        onEdit = { onEditExpense(expense) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun DatePillItem(
    date: AppDate,
    isSelected: Boolean,
    isToday: Boolean,
    hasExpenses: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val fgColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isToday -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        contentColor = fgColor,
        modifier = Modifier
            .width(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = if (isToday) "Today" else date.formatDayOfWeekShort(),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
            Text(
                text = date.day.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            !hasExpenses -> fgColor.copy(alpha = 0f)
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.secondary
                        },
                    ),
            )
        }
    }
}

@Composable
private fun DayGroupHeader(
    group: DayExpenseGroup,
    today: AppDate,
    currencySymbol: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = group.date.relativeLabel(today),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Text(
                text = FormatUtils.formatCurrency(group.total, currencySymbol),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

private fun segmentedCardShape(index: Int, totalCount: Int): RoundedCornerShape {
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

@Composable
private fun ExpenseItemCard(
    expense: ExpenseEntity,
    currencySymbol: String,
    shape: RoundedCornerShape,
    isRecentlyAdded: Boolean,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val qtyText = FormatUtils.formatQuantityUnit(expense.quantity, expense.unit)
    val subtitleText = remember(expense.category, qtyText) {
        if (qtyText != null) {
            "${expense.category.displayName} • $qtyText"
        } else {
            expense.category.displayName
        }
    }
    val timeLabel = remember(expense.createdAtMillis) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(expense.createdAtMillis))
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressedScale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "expense_card_press_scale",
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isPressed -> MaterialTheme.colorScheme.surfaceContainerHigh
            isRecentlyAdded -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "expense_item_highlight",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isRecentlyAdded) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0f)
        },
        label = "expense_item_border",
    )

    Surface(
        onClick = onEdit,
        interactionSource = interactionSource,
        shape = shape,
        color = containerColor,
        tonalElevation = if (isRecentlyAdded) 3.dp else 1.dp,
        border = if (isRecentlyAdded) BorderStroke(1.5.dp, borderColor) else null,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressedScale
                scaleY = pressedScale
            }
            .testTag("expense_item_card_${expense.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Left side icon
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(expense.category.color.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = expense.category.icon,
                    contentDescription = expense.category.displayName,
                    tint = expense.category.color,
                    modifier = Modifier.size(22.dp),
                )
            }

            // Title & subtitle
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = expense.itemName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isRecentlyAdded) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ) {
                            Text(
                                text = "NEW",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }

                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Right side price & time
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = FormatUtils.formatCurrency(expense.cost, currencySymbol),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun EmptyLedgerCard(
    selectedDate: AppDate,
    showEntireMonth: Boolean,
    selectedMonth: AppDate,
    onOpenAddDialog: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_voice_empty),
                contentDescription = "No expenses yet",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(MaterialTheme.shapes.medium),
            )
            Text(
                text = if (showEntireMonth) {
                    "No expenses in ${selectedMonth.formatMonthYear()}"
                } else {
                    "No expenses on ${selectedDate.formatShortMonthDay()}"
                },
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.empty_ledger_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(onClick = onOpenAddDialog) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Add manually")
            }
        }
    }
}
