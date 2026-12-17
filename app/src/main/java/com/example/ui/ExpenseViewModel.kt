package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppThemeMode
import com.example.data.local.CurrencyPreferenceStore
import com.example.data.local.ExpenseDatabase
import com.example.data.local.ExpenseRepository
import com.example.data.local.UserPreferences
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntity
import com.example.nlp.VoiceExpenseParser
import com.example.pdf.ExpensePdfGenerator
import com.example.pdf.PdfReportInfo
import com.example.util.AppDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class AppTab {
    EXPENSES,
    TRENDS,
    REPORTS,
}

data class DayExpenseGroup(
    val date: AppDate,
    val total: Double,
    val items: List<ExpenseEntity>,
)

data class DailyTrendPoint(
    val dayOfMonth: Int,
    val date: AppDate,
    val total: Double,
    val count: Int,
)

data class CategoryBreakdown(
    val category: ExpenseCategory,
    val total: Double,
    val percentage: Float,
    val count: Int,
)

data class AutoSavedBanner(
    val savedIds: List<Long>,
    val summaryText: String,
    val primaryItem: ExpenseEntity,
    val totalCost: Double,
)

data class ExpenseUiState(
    val currentTab: AppTab = AppTab.EXPENSES,
    val selectedMonth: AppDate = AppDate.today().firstDayOfMonth(),
    val selectedDate: AppDate = AppDate.today(),
    val showEntireMonth: Boolean = false,
    val currencySymbol: String = "₹",
    val themeMode: AppThemeMode? = null,
    val continuousVoiceMode: Boolean = false,
    val defaultMonthView: Boolean = false,
    val monthlyBudget: Double = 0.0,
    val totalExpenseCount: Int = 0,
    val dayGroups: List<DayExpenseGroup> = emptyList(),
    val selectedDayTotal: Double = 0.0,
    val monthlyTotal: Double = 0.0,
    val previousMonthTotal: Double = 0.0,
    val monthDeltaPercent: Double? = null,
    val monthlyCount: Int = 0,
    val dailyAverage: Double = 0.0,
    val dailyTrends: List<DailyTrendPoint> = emptyList(),
    val categoryBreakdowns: List<CategoryBreakdown> = emptyList(),
    val highestExpense: ExpenseEntity? = null,
    val activeCategoryFilter: ExpenseCategory? = null,
    val recentlyCreatedIds: Set<Long> = emptySet(),
    val lastAutoSaved: AutoSavedBanner? = null,
    val isGeneratingPdf: Boolean = false,
    val latestPdfReport: PdfReportInfo? = null,
    val savedReports: List<PdfReportInfo> = emptyList(),
    val statusMessage: String? = null,
)

class ExpenseViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ExpenseDatabase.getInstance(application)
    private val repository = ExpenseRepository(database.expenseDao())
    private val currencyStore = CurrencyPreferenceStore(application)

    private val currentTabFlow = MutableStateFlow(AppTab.EXPENSES)
    private val selectedMonthFlow = MutableStateFlow(AppDate.today().firstDayOfMonth())
    private val selectedDateFlow = MutableStateFlow(AppDate.today())
    private val showEntireMonthFlow = MutableStateFlow(false)
    private val activeCategoryFilterFlow = MutableStateFlow<ExpenseCategory?>(null)
    private val recentlyCreatedIdsFlow = MutableStateFlow<Set<Long>>(emptySet())
    private val lastAutoSavedFlow = MutableStateFlow<AutoSavedBanner?>(null)
    private val isGeneratingPdfFlow = MutableStateFlow(false)
    private val latestPdfReportFlow = MutableStateFlow<PdfReportInfo?>(null)
    private val savedReportsFlow = MutableStateFlow(ExpensePdfGenerator.listReports(application))
    private val statusMessageFlow = MutableStateFlow<String?>(null)

    private val filtersFlow = combine(
        currentTabFlow,
        selectedMonthFlow,
        selectedDateFlow,
        showEntireMonthFlow,
        activeCategoryFilterFlow,
    ) { tab, month, date, entireMonth, categoryFilter ->
        FilterParams(tab, month, date, entireMonth, categoryFilter)
    }

    private val metaFlow = combine(
        recentlyCreatedIdsFlow,
        lastAutoSavedFlow,
        isGeneratingPdfFlow,
        latestPdfReportFlow,
        savedReportsFlow,
        statusMessageFlow,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        MetaParams(
            recentlyCreatedIds = values[0] as Set<Long>,
            autoSaved = values[1] as AutoSavedBanner?,
            isGeneratingPdf = values[2] as Boolean,
            latestPdf = values[3] as PdfReportInfo?,
            savedReports = values[4] as List<PdfReportInfo>,
            statusMessage = values[5] as String?,
        )
    }

    init {
        viewModelScope.launch {
            val initialPrefs = currencyStore.userPreferences.first()
            showEntireMonthFlow.value = initialPrefs.defaultMonthView
        }
    }

    val uiState: StateFlow<ExpenseUiState> = combine(
        repository.observeAllExpenses(),
        currencyStore.userPreferences,
        filtersFlow,
        metaFlow,
    ) { allExpenses, prefs, filters, meta ->
        buildUiState(allExpenses, prefs, filters, meta)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExpenseUiState(savedReports = savedReportsFlow.value),
    )

    fun selectTab(tab: AppTab) {
        currentTabFlow.value = tab
    }

    fun selectDate(date: AppDate) {
        selectedDateFlow.value = date
        selectedMonthFlow.value = date.firstDayOfMonth()
        showEntireMonthFlow.value = false
    }

    fun setShowEntireMonth(entireMonth: Boolean) {
        showEntireMonthFlow.value = entireMonth
    }

    fun previousMonth() {
        val prev = selectedMonthFlow.value.previousMonth()
        selectedMonthFlow.value = prev
        val today = AppDate.today()
        selectedDateFlow.value = if (prev.year == today.year && prev.month == today.month) {
            today
        } else {
            prev.firstDayOfMonth()
        }
    }

    fun nextMonth() {
        val next = selectedMonthFlow.value.nextMonth()
        selectedMonthFlow.value = next
        val today = AppDate.today()
        selectedDateFlow.value = if (next.year == today.year && next.month == today.month) {
            today
        } else {
            next.firstDayOfMonth()
        }
    }

    fun toggleCategoryFilter(category: ExpenseCategory?) {
        activeCategoryFilterFlow.value =
            if (activeCategoryFilterFlow.value == category) null else category
    }

    fun setCurrencySymbol(symbol: String) {
        viewModelScope.launch {
            currencyStore.setCurrencySymbol(symbol)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            currencyStore.setThemeMode(mode)
        }
    }

    fun setContinuousVoiceMode(enabled: Boolean) {
        viewModelScope.launch {
            currencyStore.setContinuousVoiceMode(enabled)
        }
    }

    fun setDefaultMonthView(enabled: Boolean) {
        showEntireMonthFlow.value = enabled
        viewModelScope.launch {
            currencyStore.setDefaultMonthView(enabled)
        }
    }

    fun setMonthlyBudget(budget: Double) {
        viewModelScope.launch {
            currencyStore.setMonthlyBudget(budget)
            statusMessageFlow.value = if (budget > 0.0) {
                "Monthly budget updated"
            } else {
                "Monthly budget cleared"
            }
        }
    }

    fun clearAllExpenses() {
        viewModelScope.launch {
            repository.deleteAllExpenses()
            lastAutoSavedFlow.value = null
            recentlyCreatedIdsFlow.value = emptySet()
            activeCategoryFilterFlow.value = null
            statusMessageFlow.value = "All expenses cleared"
        }
    }

    fun processNaturalInput(
        transcript: String,
        onUnparseable: (String) -> Unit = {},
    ) {
        val trimmed = transcript.trim()
        if (trimmed.isEmpty()) return

        val parsedItems = VoiceExpenseParser.parse(trimmed, defaultDate = selectedDateFlow.value)
        if (parsedItems.isEmpty()) {
            statusMessageFlow.value = "Couldn't detect a price in \"$trimmed\". You can enter it manually."
            onUnparseable(trimmed)
            return
        }

        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val entities = parsedItems.mapIndexed { index, parsed ->
                ExpenseEntity(
                    itemName = parsed.itemName,
                    quantity = parsed.quantity,
                    unit = parsed.unit,
                    cost = parsed.cost,
                    category = parsed.category,
                    rawTranscript = parsed.rawTranscript,
                    expenseDateEpochDay = parsed.expenseDate.toEpochDay(),
                    createdAtMillis = now + index,
                )
            }
            val insertedIds = repository.insertExpenses(entities)
            val savedFirst = entities.first().copy(id = insertedIds.firstOrNull() ?: 0L)
            val targetDate = parsedItems.first().expenseDate
            selectedDateFlow.value = targetDate
            selectedMonthFlow.value = targetDate.firstDayOfMonth()
            val activeFilter = activeCategoryFilterFlow.value
            if (activeFilter != null && entities.none { it.category == activeFilter }) {
                activeCategoryFilterFlow.value = null
            }

            val totalCost = entities.sumOf { it.cost }
            val summary = if (entities.size == 1) {
                val e = entities.first()
                "${e.itemName} • ${e.category.displayName}"
            } else {
                val itemList = entities.take(3).joinToString(", ") { it.itemName }
                val more = if (entities.size > 3) " +${entities.size - 3} more" else ""
                "${entities.size} items ($itemList$more)"
            }
            lastAutoSavedFlow.value = AutoSavedBanner(
                savedIds = insertedIds,
                summaryText = summary,
                primaryItem = savedFirst,
                totalCost = totalCost,
            )
            highlightRecentlyCreated(insertedIds.toSet())
        }
    }

    fun saveExpense(
        existingId: Long? = null,
        itemName: String,
        quantity: Double?,
        unit: String?,
        cost: Double,
        category: ExpenseCategory,
        date: AppDate,
    ) {
        viewModelScope.launch {
            val entity = ExpenseEntity(
                id = existingId ?: 0L,
                itemName = itemName.trim(),
                quantity = quantity,
                unit = unit?.takeIf { it.isNotBlank() && quantity != null },
                cost = cost,
                category = category,
                expenseDateEpochDay = date.toEpochDay(),
            )
            if (existingId != null && existingId > 0L) {
                repository.updateExpense(entity)
                val activeFilter = activeCategoryFilterFlow.value
                if (activeFilter != null && activeFilter != entity.category) {
                    activeCategoryFilterFlow.value = null
                }
                highlightRecentlyCreated(setOf(existingId))
                statusMessageFlow.value = "Updated ${entity.itemName}"
            } else {
                val insertedId = repository.insertExpense(entity)
                selectedDateFlow.value = date
                selectedMonthFlow.value = date.firstDayOfMonth()
                val activeFilter = activeCategoryFilterFlow.value
                if (activeFilter != null && activeFilter != entity.category) {
                    activeCategoryFilterFlow.value = null
                }
                highlightRecentlyCreated(setOf(insertedId))
                statusMessageFlow.value = "Saved ${entity.itemName}"
            }
        }
    }

    private fun highlightRecentlyCreated(ids: Set<Long>) {
        recentlyCreatedIdsFlow.value = ids
        viewModelScope.launch {
            delay(4_000)
            if (recentlyCreatedIdsFlow.value == ids) {
                recentlyCreatedIdsFlow.value = emptySet()
            }
        }
    }

    fun deleteExpense(id: Long) {
        viewModelScope.launch {
            repository.deleteExpenseById(id)
            if (lastAutoSavedFlow.value?.savedIds?.contains(id) == true) {
                lastAutoSavedFlow.value = null
            }
        }
    }

    fun undoLastAutoSave() {
        val banner = lastAutoSavedFlow.value ?: return
        viewModelScope.launch {
            banner.savedIds.forEach { repository.deleteExpenseById(it) }
            lastAutoSavedFlow.value = null
            statusMessageFlow.value = "Removed last voice entry"
        }
    }

    fun dismissAutoSavedBanner() {
        lastAutoSavedFlow.value = null
    }

    fun showStatusMessage(message: String) {
        statusMessageFlow.value = message
    }

    fun clearStatusMessage() {
        statusMessageFlow.value = null
    }

    fun exportMonthPdf() {
        val month = selectedMonthFlow.value
        val start = month.firstDayOfMonth().toEpochDay()
        val end = month.lastDayOfMonth().toEpochDay()
        generatePdf(
            reportTitle = month.formatMonthYear(),
            filePrefix = "SpeakSpend_${month.year}_${month.month.toString().padStart(2, '0')}",
            daysInPeriod = month.daysInMonth(),
            loader = { repository.getExpensesBetweenSync(start, end) },
        )
    }

    fun exportSelectedDayPdf() {
        val day = selectedDateFlow.value
        val epoch = day.toEpochDay()
        generatePdf(
            reportTitle = day.formatFullDate(),
            filePrefix = "SpeakSpend_${day.year}_${day.month}_${day.day}",
            daysInPeriod = 1,
            loader = { repository.getExpensesBetweenSync(epoch, epoch) },
        )
    }

    fun exportAllHistoryPdf() {
        generatePdf(
            reportTitle = "Complete Expense History",
            filePrefix = "SpeakSpend_All_History",
            daysInPeriod = 0,
            loader = { repository.getAllExpensesSync() },
        )
    }

    private fun generatePdf(
        reportTitle: String,
        filePrefix: String,
        daysInPeriod: Int,
        loader: suspend () -> List<ExpenseEntity>,
    ) {
        if (isGeneratingPdfFlow.value) return
        viewModelScope.launch {
            isGeneratingPdfFlow.value = true
            try {
                val context = getApplication<Application>()
                val expenses = loader()
                val file = ExpensePdfGenerator.generateReport(
                    context = context,
                    reportTitle = reportTitle,
                    filePrefix = filePrefix,
                    expenses = expenses,
                    currencySymbol = uiState.value.currencySymbol,
                    daysInPeriod = daysInPeriod,
                )
                val info = PdfReportInfo(
                    file = file,
                    fileName = file.name,
                    createdAtMillis = file.lastModified(),
                    sizeBytes = file.length(),
                )
                latestPdfReportFlow.value = info
                savedReportsFlow.value = ExpensePdfGenerator.listReports(context)
                currentTabFlow.value = AppTab.REPORTS
                statusMessageFlow.value = "PDF ready: ${file.name}"
            } catch (e: Exception) {
                statusMessageFlow.value = "Failed to generate PDF: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                isGeneratingPdfFlow.value = false
            }
        }
    }

    fun deletePdfReport(file: File) {
        ExpensePdfGenerator.deleteReport(file)
        val context = getApplication<Application>()
        savedReportsFlow.value = ExpensePdfGenerator.listReports(context)
        if (latestPdfReportFlow.value?.file?.absolutePath == file.absolutePath) {
            latestPdfReportFlow.value = savedReportsFlow.value.firstOrNull()
        }
        statusMessageFlow.value = "Deleted ${file.name}"
    }

    private fun buildUiState(
        allExpenses: List<ExpenseEntity>,
        prefs: UserPreferences,
        filters: FilterParams,
        meta: MetaParams,
    ): ExpenseUiState {
        val currency = prefs.currencySymbol
        val monthStart = filters.month.firstDayOfMonth().toEpochDay()
        val monthEnd = filters.month.lastDayOfMonth().toEpochDay()
        val monthExpenses = allExpenses.filter {
            it.expenseDateEpochDay in monthStart..monthEnd
        }

        val prevMonth = filters.month.previousMonth()
        val prevStart = prevMonth.firstDayOfMonth().toEpochDay()
        val prevEnd = prevMonth.lastDayOfMonth().toEpochDay()
        val prevMonthTotal = allExpenses
            .filter { it.expenseDateEpochDay in prevStart..prevEnd }
            .sumOf { it.cost }

        val monthlyTotal = monthExpenses.sumOf { it.cost }
        val monthDeltaPercent = if (prevMonthTotal > 0.0) {
            ((monthlyTotal - prevMonthTotal) / prevMonthTotal) * 100.0
        } else {
            null
        }

        val today = AppDate.today()
        val elapsedDaysInMonth = when {
            filters.month.year == today.year && filters.month.month == today.month -> today.day
            else -> filters.month.daysInMonth()
        }.coerceAtLeast(1)
        val dailyAverage = monthlyTotal / elapsedDaysInMonth

        // Daily trends across all days in selected month
        val totalsByEpochDay = monthExpenses.groupBy { it.expenseDateEpochDay }
        val daysCount = filters.month.daysInMonth()
        val dailyTrends = (1..daysCount).map { dayNum ->
            val d = AppDate(filters.month.year, filters.month.month, dayNum)
            val list = totalsByEpochDay[d.toEpochDay()].orEmpty()
            DailyTrendPoint(
                dayOfMonth = dayNum,
                date = d,
                total = list.sumOf { it.cost },
                count = list.size,
            )
        }

        // Category breakdowns for selected month
        val categoryBreakdowns = monthExpenses
            .groupBy { it.category }
            .map { (cat, list) ->
                val sum = list.sumOf { it.cost }
                val pct = if (monthlyTotal > 0.0) (sum / monthlyTotal).toFloat() else 0f
                CategoryBreakdown(
                    category = cat,
                    total = sum,
                    percentage = pct,
                    count = list.size,
                )
            }
            .sortedByDescending { it.total }

        // Filtered ledger items for Expenses screen
        val selectedDayEpoch = filters.date.toEpochDay()
        val baseLedger = if (filters.showEntireMonth) {
            monthExpenses
        } else {
            allExpenses.filter { it.expenseDateEpochDay == selectedDayEpoch }
        }
        val filteredLedger = if (filters.categoryFilter != null) {
            baseLedger.filter { it.category == filters.categoryFilter }
        } else {
            baseLedger
        }

        val dayGroups = filteredLedger
            .groupBy { it.expenseDateEpochDay }
            .entries
            .sortedByDescending { it.key }
            .map { (epochDay, items) ->
                DayExpenseGroup(
                    date = AppDate.fromEpochDay(epochDay),
                    total = items.sumOf { it.cost },
                    items = items.sortedByDescending { it.createdAtMillis },
                )
            }

        val selectedDayTotal = allExpenses
            .filter { it.expenseDateEpochDay == selectedDayEpoch }
            .sumOf { it.cost }

        return ExpenseUiState(
            currentTab = filters.tab,
            selectedMonth = filters.month,
            selectedDate = filters.date,
            showEntireMonth = filters.showEntireMonth,
            currencySymbol = currency,
            themeMode = prefs.themeMode,
            continuousVoiceMode = prefs.continuousVoiceMode,
            defaultMonthView = prefs.defaultMonthView,
            monthlyBudget = prefs.monthlyBudget,
            totalExpenseCount = allExpenses.size,
            dayGroups = dayGroups,
            selectedDayTotal = selectedDayTotal,
            monthlyTotal = monthlyTotal,
            previousMonthTotal = prevMonthTotal,
            monthDeltaPercent = monthDeltaPercent,
            monthlyCount = monthExpenses.size,
            dailyAverage = dailyAverage,
            dailyTrends = dailyTrends,
            categoryBreakdowns = categoryBreakdowns,
            highestExpense = monthExpenses.maxByOrNull { it.cost },
            activeCategoryFilter = filters.categoryFilter,
            recentlyCreatedIds = meta.recentlyCreatedIds,
            lastAutoSaved = meta.autoSaved,
            isGeneratingPdf = meta.isGeneratingPdf,
            latestPdfReport = meta.latestPdf,
            savedReports = meta.savedReports,
            statusMessage = meta.statusMessage,
        )
    }

    private data class FilterParams(
        val tab: AppTab,
        val month: AppDate,
        val date: AppDate,
        val showEntireMonth: Boolean,
        val categoryFilter: ExpenseCategory?,
    )

    private data class MetaParams(
        val recentlyCreatedIds: Set<Long>,
        val autoSaved: AutoSavedBanner?,
        val isGeneratingPdf: Boolean,
        val latestPdf: PdfReportInfo?,
        val savedReports: List<PdfReportInfo>,
        val statusMessage: String?,
    )
}
