package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.CategoryBreakdown
import com.example.ui.DailyTrendPoint
import com.example.ui.ExpenseUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.AppDate
import com.example.util.FormatUtils
import java.util.Locale
import kotlin.math.abs

private enum class TrendChartMode {
    DAILY,
    CATEGORY,
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TrendsScreen(
    uiState: ExpenseUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onExportMonthPdf: () -> Unit,
    onJumpToDate: (AppDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    var chartMode by remember { mutableIntStateOf(0) }
    var inspectedDayIndex by remember { mutableIntStateOf(-1) }

    val animProgress = remember(uiState.selectedMonth, uiState.monthlyTotal, chartMode) {
        Animatable(0f)
    }
    LaunchedEffect(uiState.selectedMonth, uiState.monthlyTotal, chartMode) {
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // --- Header & Month Selector ---
        item(key = "trends_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Monthly Summary",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = "Spending trends & category insights",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                FilledTonalButton(
                    onClick = onExportMonthPdf,
                    modifier = Modifier.testTag("trends_export_pdf_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("PDF")
                }
            }
        }

        // --- Month Switcher ---
        item(key = "trends_month_switcher") {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onPreviousMonth) {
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
                    IconButton(onClick = onNextMonth) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next month",
                        )
                    }
                }
            }
        }

        // --- Atmospheric Hero KPI Card ---
        item(key = "trends_hero") {
            MonthlyHeroCard(uiState = uiState)
        }

        if (uiState.monthlyCount == 0) {
            item(key = "trends_empty") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoGraph,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = "No spending data for ${uiState.selectedMonth.formatMonthYear()}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Log expenses by voice or text on the Expenses tab to unlock daily trends and category analytics.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            // --- Chart Mode Switcher (M3 Expressive ButtonGroup) ---
            item(key = "chart_mode_toggle") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (chartMode == 0) "Daily Spending Trend" else "Category Mix",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    ButtonGroup(
                        overflowIndicator = { menuState ->
                            ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                        },
                    ) {
                        toggleableItem(
                            checked = chartMode == 0,
                            onCheckedChange = { chartMode = 0 },
                            label = "Daily",
                        )
                        toggleableItem(
                            checked = chartMode == 1,
                            onCheckedChange = { chartMode = 1 },
                            label = "Donut",
                        )
                    }
                }
            }

            // --- Interactive Canvas Chart ---
            item(key = "trend_chart_card") {
                ElevatedCard(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    if (chartMode == 0) {
                        DailyTrendCanvasChart(
                            points = uiState.dailyTrends,
                            dailyAverage = uiState.dailyAverage,
                            currencySymbol = uiState.currencySymbol,
                            progress = animProgress.value,
                            inspectedIndex = inspectedDayIndex,
                            onSelectDayIndex = { idx -> inspectedDayIndex = idx },
                            onJumpToDate = onJumpToDate,
                        )
                    } else {
                        CategoryDonutCanvasChart(
                            breakdowns = uiState.categoryBreakdowns,
                            monthlyTotal = uiState.monthlyTotal,
                            currencySymbol = uiState.currencySymbol,
                            progress = animProgress.value,
                        )
                    }
                }
            }

            // --- Top Expense Highlight ---
            uiState.highestExpense?.let { top ->
                item(key = "highest_expense") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Largest Single Expense",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Text(
                                    text = "${top.itemName} • ${AppDate.fromEpochDay(top.expenseDateEpochDay).formatShortMonthDay()}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = FormatUtils.formatCurrency(top.cost, uiState.currencySymbol),
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // --- Category Breakdown List ---
            item(key = "category_breakdown_title") {
                Text(
                    text = "Spending by Category",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            itemsIndexed(
                items = uiState.categoryBreakdowns,
                key = { _, item -> "cat_row_${item.category.name}" },
            ) { index, breakdown ->
                val shape = when {
                    uiState.categoryBreakdowns.size <= 1 -> RoundedCornerShape(22.dp)
                    index == 0 -> RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                    index == uiState.categoryBreakdowns.lastIndex -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
                    else -> RoundedCornerShape(8.dp)
                }
                CategoryBreakdownRow(
                    breakdown = breakdown,
                    currencySymbol = uiState.currencySymbol,
                    shape = shape,
                )
            }
        }
    }
}

@Composable
private fun MonthlyHeroCard(uiState: ExpenseUiState) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val container = MaterialTheme.colorScheme.primaryContainer

    Surface(
        shape = MaterialTheme.shapes.large,
        color = primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            primary,
                            primary.copy(alpha = 0.88f),
                            tertiary,
                        ),
                    ),
                ),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = container.copy(alpha = 0.14f),
                    radius = size.height * 0.65f,
                    center = Offset(size.width * 0.92f, size.height * 0.15f),
                )
                drawCircle(
                    color = secondary.copy(alpha = 0.16f),
                    radius = size.height * 0.45f,
                    center = Offset(size.width * 0.10f, size.height * 1.05f),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Total Monthly Spend",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                    )
                    uiState.monthDeltaPercent?.let { delta ->
                        val isUp = delta >= 0
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = if (isUp) {
                                        Icons.AutoMirrored.Rounded.TrendingUp
                                    } else {
                                        Icons.AutoMirrored.Rounded.TrendingDown
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = String.format(
                                        Locale.getDefault(),
                                        "%s%.0f%% vs last mo",
                                        if (isUp) "+" else "-",
                                        abs(delta),
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = FormatUtils.formatCurrency(uiState.monthlyTotal, uiState.currencySymbol),
                    style = MaterialTheme.typography.displayMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HeroMetricPill(
                        label = "Daily Average",
                        value = FormatUtils.formatCurrency(uiState.dailyAverage, uiState.currencySymbol),
                        modifier = Modifier.weight(1f),
                    )
                    HeroMetricPill(
                        label = "Transactions",
                        value = "${uiState.monthlyCount} logged",
                        modifier = Modifier.weight(1f),
                    )
                }

                if (uiState.monthlyBudget > 0.0) {
                    val ratio = (uiState.monthlyTotal / uiState.monthlyBudget).toFloat().coerceIn(0f, 1f)
                    val overBudget = uiState.monthlyTotal > uiState.monthlyBudget
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (overBudget) "Over Monthly Budget" else "Monthly Budget",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            )
                            Text(
                                text = "${FormatUtils.formatCurrency(uiState.monthlyTotal, uiState.currencySymbol)} / ${
                                    FormatUtils.formatCurrency(uiState.monthlyBudget, uiState.currencySymbol)
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = if (overBudget) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimary
                            },
                            trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.24f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun DailyTrendCanvasChart(
    points: List<DailyTrendPoint>,
    dailyAverage: Double,
    currencySymbol: String,
    progress: Float,
    inspectedIndex: Int,
    onSelectDayIndex: (Int) -> Unit,
    onJumpToDate: (AppDate) -> Unit,
) {
    val maxSpend = (points.maxOfOrNull { it.total } ?: 0.0).coerceAtLeast(dailyAverage).coerceAtLeast(1.0)
    val barColor = MaterialTheme.colorScheme.primary
    val activeBarColor = MaterialTheme.colorScheme.secondary
    val lineColor = MaterialTheme.colorScheme.tertiary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    val activePoint = points.getOrNull(inspectedIndex) ?: points.maxByOrNull { it.total }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            activePoint?.let { point ->
                Column {
                    Text(
                        text = if (inspectedIndex >= 0) {
                            "Selected: ${point.date.formatShortMonthDay()}"
                        } else {
                            "Peak Day: ${point.date.formatShortMonthDay()}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${FormatUtils.formatCurrency(point.total, currencySymbol)} (${point.count} items)",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    )
                }
                FilledTonalButton(onClick = { onJumpToDate(point.date) }) {
                    Text("View Day")
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isNotEmpty()) {
                            val idx = ((offset.x / size.width) * points.size)
                                .toInt()
                                .coerceIn(0, points.lastIndex)
                            onSelectDayIndex(idx)
                        }
                    }
                },
        ) {
            if (points.isEmpty()) return@Canvas
            val chartTop = 12.dp.toPx()
            val chartBottom = size.height - 14.dp.toPx()
            val chartHeight = (chartBottom - chartTop).coerceAtLeast(1f)
            val count = points.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.56f).coerceIn(3.dp.toPx(), 14.dp.toPx())

            // Dashed daily average line
            val avgY = chartBottom - ((dailyAverage / maxSpend).toFloat().coerceIn(0f, 1f) * chartHeight)
            drawLine(
                color = lineColor.copy(alpha = 0.55f),
                start = Offset(0f, avgY),
                end = Offset(size.width, avgY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
            )

            // Daily bars
            val splinePoints = mutableListOf<Offset>()
            points.forEachIndexed { idx, point ->
                val centerX = slotWidth * idx + slotWidth / 2f
                val ratio = (point.total / maxSpend).toFloat().coerceIn(0f, 1f) * progress
                val barH = (ratio * chartHeight).coerceAtLeast(if (point.total > 0) 4.dp.toPx() else 2.dp.toPx())
                val topY = chartBottom - barH

                drawRoundRect(
                    color = trackColor.copy(alpha = 0.45f),
                    topLeft = Offset(centerX - barWidth / 2f, chartTop),
                    size = Size(barWidth, chartHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )

                val isSelected = idx == inspectedIndex
                drawRoundRect(
                    color = when {
                        isSelected -> activeBarColor
                        point.total > dailyAverage -> activeBarColor.copy(alpha = 0.85f)
                        point.total > 0.0 -> barColor
                        else -> trackColor
                    },
                    topLeft = Offset(centerX - barWidth / 2f, topY),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )

                splinePoints.add(Offset(centerX, topY))
            }

            // Smooth trend overlay line
            if (splinePoints.size >= 2) {
                val path = Path().apply {
                    moveTo(splinePoints.first().x, splinePoints.first().y)
                    for (i in 1 until splinePoints.size) {
                        val prev = splinePoints[i - 1]
                        val curr = splinePoints[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }
                drawPath(
                    path = path,
                    color = lineColor.copy(alpha = 0.7f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Day 1",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Dashed line = Daily Avg (${FormatUtils.formatCurrency(dailyAverage, currencySymbol)})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
                text = "Day ${points.size}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CategoryDonutCanvasChart(
    breakdowns: List<CategoryBreakdown>,
    monthlyTotal: Double,
    currencySymbol: String,
    progress: Float,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier.size(196.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 26.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth),
                )

                var startAngle = -90f
                val gapDegrees = if (breakdowns.size > 1) 3.5f else 0f
                breakdowns.forEach { item ->
                    val sweep = (item.percentage * 360f * progress - gapDegrees).coerceAtLeast(0f)
                    if (sweep > 0f) {
                        drawArc(
                            color = item.category.color,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                    }
                    startAngle += item.percentage * 360f * progress
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Total",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = FormatUtils.formatCurrency(monthlyTotal, currencySymbol),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdownRow(
    breakdown: CategoryBreakdown,
    currencySymbol: String,
    shape: RoundedCornerShape,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(breakdown.category.color.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = breakdown.category.icon,
                        contentDescription = null,
                        tint = breakdown.category.color,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = breakdown.category.displayName,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "${breakdown.count} ${if (breakdown.count == 1) "entry" else "entries"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FormatUtils.formatCurrency(breakdown.total, currencySymbol),
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = String.format(Locale.getDefault(), "%.0f%%", breakdown.percentage * 100f),
                        style = MaterialTheme.typography.labelSmall,
                        color = breakdown.category.color,
                    )
                }
            }

            LinearProgressIndicator(
                progress = { breakdown.percentage.coerceIn(0f, 1f) },
                color = breakdown.category.color,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
            )
        }
    }
}
