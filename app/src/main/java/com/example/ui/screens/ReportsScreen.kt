package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pdf.ExpensePdfGenerator
import com.example.pdf.PdfReportInfo
import com.example.ui.ExpenseUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.FormatUtils
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReportsScreen(
    uiState: ExpenseUiState,
    onExportMonthPdf: () -> Unit,
    onExportDayPdf: () -> Unit,
    onExportAllPdf: () -> Unit,
    onDeleteReport: (File) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var splitMenuExpanded by remember { mutableStateOf(false) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { targetUri ->
        val srcFile = pendingSaveFile
        pendingSaveFile = null
        if (targetUri != null && srcFile != null) {
            scope.launch {
                val ok = ExpensePdfGenerator.copyToUri(context, srcFile, targetUri)
                onNotify(if (ok) "Saved PDF to selected location" else "Could not save PDF")
            }
        }
    }

    fun openPdf(file: File) {
        val intent = ExpensePdfGenerator.buildViewIntent(context, file)
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Open PDF Report"))
        }.onFailure {
            onNotify("No PDF viewer installed; try Share or Save.")
        }
    }

    fun sharePdf(file: File) {
        val intent = ExpensePdfGenerator.buildShareIntent(context, file)
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Expense Report"))
        }.onFailure {
            onNotify("Unable to open share sheet.")
        }
    }

    fun savePdfCopy(file: File) {
        pendingSaveFile = file
        saveDocumentLauncher.launch(file.name)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "reports_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "PDF Reports",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Generate itemized offline A4 statements anytime",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // --- Primary Export Card with M3 Expressive SplitButtonLayout ---
        item(key = "export_card") {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.selectedMonth.formatMonthYear(),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = "${uiState.monthlyCount} entries • ${
                                    FormatUtils.formatCurrency(uiState.monthlyTotal, uiState.currencySymbol)
                                }",
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Text(
                        text = "Includes weekly amounts, daily spend totals, category bars, and an itemized table with date, day, item, qty, unit, and price.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box {
                            SplitButtonLayout(
                                leadingButton = {
                                    SplitButtonDefaults.LeadingButton(
                                        onClick = onExportMonthPdf,
                                        enabled = !uiState.isGeneratingPdf,
                                        modifier = Modifier.testTag("export_month_pdf_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PictureAsPdf,
                                            contentDescription = null,
                                            modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.export_month_pdf))
                                    }
                                },
                                trailingButton = {
                                    SplitButtonDefaults.TrailingButton(
                                        checked = splitMenuExpanded,
                                        onCheckedChange = { splitMenuExpanded = it },
                                        enabled = !uiState.isGeneratingPdf,
                                        modifier = Modifier.testTag("export_options_dropdown_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "More export scopes",
                                        )
                                    }
                                },
                            )

                            DropdownMenu(
                                expanded = splitMenuExpanded,
                                onDismissRequest = { splitMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Export Selected Day (${uiState.selectedDate.formatShortMonthDay()})") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.CalendarToday, contentDescription = null)
                                    },
                                    onClick = {
                                        splitMenuExpanded = false
                                        onExportDayPdf()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.export_all_pdf)) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.History, contentDescription = null)
                                    },
                                    onClick = {
                                        splitMenuExpanded = false
                                        onExportAllPdf()
                                    },
                                )
                            }
                        }

                        AnimatedVisibility(visible = uiState.isGeneratingPdf) {
                            ContainedLoadingIndicator(
                                modifier = Modifier.size(42.dp),
                            )
                        }
                    }
                }
            }
        }

        // --- Latest Generated PDF Highlight ---
        uiState.latestPdfReport?.let { latest ->
            item(key = "latest_pdf") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Ready to Share or Save",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = latest.fileName,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = { openPdf(latest.file) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.open_pdf), maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { sharePdf(latest.file) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.share_pdf), maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { savePdfCopy(latest.file) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_pdf_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.save_to_device), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // --- Saved Reports List ---
        item(key = "saved_reports_heading") {
            Text(
                text = "Saved Reports (${uiState.savedReports.size})",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        if (uiState.savedReports.isEmpty()) {
            item(key = "no_reports") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No PDF statements generated yet. Tap \"Export Month PDF\" above to create your first report offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        } else {
            itemsIndexed(
                items = uiState.savedReports,
                key = { _, report -> report.file.absolutePath },
            ) { index, report ->
                val shape = when {
                    uiState.savedReports.size <= 1 -> RoundedCornerShape(22.dp)
                    index == 0 -> RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                    index == uiState.savedReports.lastIndex -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
                    else -> RoundedCornerShape(6.dp)
                }
                SavedReportRow(
                    report = report,
                    shape = shape,
                    onOpen = { openPdf(report.file) },
                    onShare = { sharePdf(report.file) },
                    onSaveCopy = { savePdfCopy(report.file) },
                    onDelete = { onDeleteReport(report.file) },
                )
            }
        }
    }
}

@Composable
private fun SavedReportRow(
    report: PdfReportInfo,
    shape: RoundedCornerShape,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onSaveCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateStr = remember(report.createdAtMillis) {
        SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()).format(Date(report.createdAtMillis))
    }
    val sizeKb = (report.sizeBytes / 1024L).coerceAtLeast(1L)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = report.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$dateStr • ${sizeKb} KB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onOpen) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open ${report.fileName}",
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onShare) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Share ${report.fileName}",
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onSaveCopy) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = "Save ${report.fileName}",
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete ${report.fileName}",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
