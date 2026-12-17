package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntity
import com.example.nlp.ExpenseCategorizer
import com.example.util.AppDate

private val COMMON_UNITS = listOf("None", "kg", "g", "L", "ml", "pcs", "pack", "dozen", "bottle")

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun AddEditExpenseDialog(
    initialExpense: ExpenseEntity?,
    initialDate: AppDate,
    initialItemHint: String = "",
    currencySymbol: String,
    onDismiss: () -> Unit,
    onDelete: ((Long) -> Unit)? = null,
    onSave: (
        existingId: Long?,
        itemName: String,
        quantity: Double?,
        unit: String?,
        cost: Double,
        category: ExpenseCategory,
        date: AppDate,
    ) -> Unit,
) {
    var itemName by remember { mutableStateOf(initialExpense?.itemName ?: initialItemHint) }
    var quantityText by remember {
        mutableStateOf(
            initialExpense?.quantity?.let { q ->
                if (q % 1.0 == 0.0) q.toInt().toString() else q.toString()
            }.orEmpty(),
        )
    }
    var selectedUnit by remember { mutableStateOf(initialExpense?.unit ?: "None") }
    var unitExpanded by remember { mutableStateOf(false) }

    var costText by remember {
        mutableStateOf(
            initialExpense?.cost?.let { c ->
                if (c % 1.0 == 0.0) c.toInt().toString() else c.toString()
            }.orEmpty(),
        )
    }
    var selectedDate by remember {
        mutableStateOf(
            initialExpense?.let { AppDate.fromEpochDay(it.expenseDateEpochDay) } ?: initialDate,
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var userPinnedCategory by remember { mutableStateOf(initialExpense != null) }
    var selectedCategory by remember {
        mutableStateOf(
            initialExpense?.category ?: ExpenseCategorizer.categorize(initialItemHint),
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.toEpochDay() * 86_400_000L,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDate = AppDate.fromUtcMillis(millis)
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
            DatePicker(state = datePickerState)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (initialExpense == null) "Log Expense" else "Edit Expense",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_expense_dialog_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close dialog",
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = itemName,
                    onValueChange = { updated ->
                        itemName = updated
                        validationError = null
                        if (!userPinnedCategory) {
                            selectedCategory = ExpenseCategorizer.categorize(updated)
                        }
                    },
                    label = { Text("Item or description") },
                    placeholder = { Text("e.g., Sugar, Milk, Coffee") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_item_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = { Text("Qty (optional)") },
                        placeholder = { Text("1") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expense_quantity_input"),
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = selectedUnit,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Unit") },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = "Choose unit",
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { unitExpanded = true },
                        )
                        DropdownMenu(
                            expanded = unitExpanded,
                            onDismissRequest = { unitExpanded = false },
                        ) {
                            COMMON_UNITS.forEach { unitOption ->
                                DropdownMenuItem(
                                    text = { Text(unitOption) },
                                    onClick = {
                                        selectedUnit = unitOption
                                        unitExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = {
                            costText = it
                            validationError = null
                        },
                        label = { Text("Cost ($currencySymbol)") },
                        placeholder = { Text("75") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expense_cost_input"),
                    )

                    FilledTonalButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .height(56.dp)
                            .testTag("expense_date_picker_button"),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = "Choose date",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(selectedDate.formatShortMonthDay())
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (userPinnedCategory) "Category" else "Category (Auto-detected)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExpenseCategory.entries.forEach { category ->
                            val isSelected = selectedCategory == category
                            ToggleButton(
                                checked = isSelected,
                                onCheckedChange = {
                                    selectedCategory = category
                                    userPinnedCategory = true
                                },
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = category.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }

                validationError?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (initialExpense != null && onDelete != null) {
                        TextButton(
                            onClick = { onDelete(initialExpense.id) },
                            modifier = Modifier.testTag("dialog_delete_expense_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Delete",
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val cleanName = itemName.trim()
                                val parsedCost = costText.trim().toDoubleOrNull()
                                val parsedQty = quantityText.trim().toDoubleOrNull()
                                when {
                                    cleanName.isEmpty() -> {
                                        validationError = "Please enter an item or description."
                                    }
                                    parsedCost == null || parsedCost <= 0.0 -> {
                                        validationError = "Please enter a valid cost greater than 0."
                                    }
                                    else -> {
                                        val finalUnit = if (selectedUnit == "None" || parsedQty == null) {
                                            null
                                        } else {
                                            selectedUnit
                                        }
                                        onSave(
                                            initialExpense?.id,
                                            cleanName,
                                            parsedQty,
                                            finalUnit,
                                            parsedCost,
                                            selectedCategory,
                                            selectedDate,
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.testTag("save_expense_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (initialExpense == null) "Save" else "Update")
                        }
                    }
                }
            }
        }
    }
}
