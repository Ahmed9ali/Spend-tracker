package com.example.nlp

import com.example.data.model.ExpenseCategory
import com.example.util.AppDate

data class ParsedExpense(
    val itemName: String,
    val quantity: Double?,
    val unit: String?,
    val cost: Double,
    val category: ExpenseCategory,
    val expenseDate: AppDate,
    val rawTranscript: String,
)

object VoiceExpenseParser {

    private val unitAliases: Map<String, String> = mapOf(
        "kg" to "kg",
        "kgs" to "kg",
        "kilo" to "kg",
        "kilos" to "kg",
        "kilogram" to "kg",
        "kilograms" to "kg",
        "g" to "g",
        "gm" to "g",
        "gms" to "g",
        "gram" to "g",
        "grams" to "g",
        "mg" to "mg",
        "l" to "L",
        "ltr" to "L",
        "ltrs" to "L",
        "liter" to "L",
        "liters" to "L",
        "litre" to "L",
        "litres" to "L",
        "ml" to "ml",
        "milliliter" to "ml",
        "milliliters" to "ml",
        "millilitre" to "ml",
        "millilitres" to "ml",
        "pc" to "pcs",
        "pcs" to "pcs",
        "piece" to "pcs",
        "pieces" to "pcs",
        "pack" to "pack",
        "packs" to "pack",
        "packet" to "pack",
        "packets" to "pack",
        "dozen" to "dozen",
        "dozens" to "dozen",
        "bottle" to "bottle",
        "bottles" to "bottle",
        "box" to "box",
        "boxes" to "box",
        "bag" to "bag",
        "bags" to "bag",
        "cup" to "cup",
        "cups" to "cup",
        "lb" to "lb",
        "lbs" to "lb",
        "pound" to "lb",
        "pounds" to "lb",
    )

    private val wordNumbers: Map<String, Double> = mapOf(
        "a" to 1.0,
        "an" to 1.0,
        "one" to 1.0,
        "two" to 2.0,
        "three" to 3.0,
        "four" to 4.0,
        "five" to 5.0,
        "six" to 6.0,
        "seven" to 7.0,
        "eight" to 8.0,
        "nine" to 9.0,
        "ten" to 10.0,
        "eleven" to 11.0,
        "twelve" to 12.0,
        "thirteen" to 13.0,
        "fourteen" to 14.0,
        "fifteen" to 15.0,
        "sixteen" to 16.0,
        "seventeen" to 17.0,
        "eighteen" to 18.0,
        "nineteen" to 19.0,
        "twenty" to 20.0,
        "thirty" to 30.0,
        "forty" to 40.0,
        "fifty" to 50.0,
        "sixty" to 60.0,
        "seventy" to 70.0,
        "eighty" to 80.0,
        "ninety" to 90.0,
        "hundred" to 100.0,
        "half" to 0.5,
        "quarter" to 0.25,
    )

    private val tensWords: Map<String, Int> = mapOf(
        "twenty" to 20,
        "thirty" to 30,
        "forty" to 40,
        "fifty" to 50,
        "sixty" to 60,
        "seventy" to 70,
        "eighty" to 80,
        "ninety" to 90,
    )

    private val onesWords: Map<String, Int> = mapOf(
        "one" to 1,
        "two" to 2,
        "three" to 3,
        "four" to 4,
        "five" to 5,
        "six" to 6,
        "seven" to 7,
        "eight" to 8,
        "nine" to 9,
    )

    private val currencyWords: Set<String> = setOf(
        "rs", "rupee", "rupees", "inr",
        "dollar", "dollars", "usd",
        "euro", "euros",
        "pound", "pounds", "bucks", "buck",
    )

    private val nonItemConnectorWords: Set<String> = setOf(
        "with", "price", "cost", "costing", "amount", "worth", "at", "for", "of",
        "only", "on", "the", "my", "is", "a", "an", "to", "in",
        "i", "just", "buying", "bought", "buy", "purchased", "purchase",
        "getting", "got", "get", "adding", "added", "add", "logging", "logged", "log",
        "spent", "paid", "pay", "ordered", "order", "taking", "took", "had",
        "and", "then", "also", "plus", "next",
    )

    private val leadingFillerRegex = Regex(
        "^(?:i\\s+)?(?:just\\s+)?(?:buying|bought|buy|purchased|purchase|getting|got|get|adding|added|add|logging|logged|log|spent|paid|pay|ordered|order|taking|took|had)\\b\\s*",
        RegexOption.IGNORE_CASE,
    )

    private val connectorNoiseRegex = Regex(
        "\\b(?:with|price|cost|costing|amount|worth|at|for|of|rupees|rupee|rs\\.?|inr|dollars|dollar|usd|euros|euro|pounds|pound|bucks|buck|only|on|the|my)\\b",
        RegexOption.IGNORE_CASE,
    )

    fun parse(transcript: String, defaultDate: AppDate = AppDate.today()): List<ParsedExpense> {
        val cleanedInput = transcript.trim()
        if (cleanedInput.isEmpty()) return emptyList()

        // Extract date hint across the whole utterance first
        val (dateResolved, textWithoutDate) = extractDateHint(cleanedInput, defaultDate)
        val normalized = normalizeAttachedUnits(normalizeWordNumbers(textWithoutDate))

        // Split multi-item utterances (explicit connectors like "and"/commas AND continuous streams like "1 kg sugar 45 2 litre milk 60")
        val segments = splitMultiItems(normalized)
        return segments.mapNotNull { segment ->
            parseSingleSegment(
                segment = segment,
                expenseDate = dateResolved,
            )
        }
    }

    private fun splitMultiItems(input: String): List<String> {
        val explicitChunks = splitOnExplicitConnectors(input)
        return explicitChunks.flatMap { chunk ->
            splitContinuousSegment(chunk)
        }.map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun splitOnExplicitConnectors(input: String): List<String> {
        val delimiterRegex = Regex(
            "\\s+(?:and|then|also|plus|next)\\s+|\\s*&\\s*|\\s*[,;|\\n]+\\s*",
            RegexOption.IGNORE_CASE,
        )
        val matches = delimiterRegex.findAll(input).toList()
        if (matches.isEmpty()) return listOf(input)

        val numberRegex = Regex("\\d+(?:\\.\\d+)?")
        val chunks = mutableListOf<String>()
        var chunkStart = 0

        for (match in matches) {
            val leftPart = input.substring(chunkStart, match.range.first).trim()
            val rightRest = input.substring(match.range.last + 1).trim()
            if (numberRegex.containsMatchIn(leftPart) && numberRegex.containsMatchIn(rightRest)) {
                chunks.add(leftPart)
                chunkStart = match.range.last + 1
            }
        }
        val tail = input.substring(chunkStart).trim()
        if (tail.isNotEmpty()) {
            chunks.add(tail)
        }
        return if (chunks.isEmpty()) listOf(input) else chunks
    }

    private fun splitContinuousSegment(segment: String): List<String> {
        val tokens = segment.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.size < 4) return listOf(segment)

        val chunks = mutableListOf<String>()
        val currentTokens = mutableListOf<String>()
        var hasItemWord = false
        var i = 0

        while (i < tokens.size) {
            val token = tokens[i]
            val nextToken = tokens.getOrNull(i + 1)

            if (isPriceSplitCandidate(token, nextToken, hasItemWord)) {
                currentTokens.add(token)
                var nextStart = i + 1

                // Attach trailing currency word (e.g., "45 rs" or "60 rupees") to the current item
                if (nextToken != null && cleanAlphaWord(nextToken) in currencyWords) {
                    currentTokens.add(nextToken)
                    nextStart += 1
                }

                val remaining = tokens.subList(nextStart, tokens.size)
                if (containsAnotherExpense(remaining)) {
                    chunks.add(currentTokens.joinToString(" "))
                    currentTokens.clear()
                    hasItemWord = false
                    i = nextStart
                    continue
                } else {
                    // Undo consuming extra currency word manually and let normal loop finish
                    if (nextStart == i + 2) {
                        currentTokens.removeAt(currentTokens.lastIndex)
                    }
                }
            } else {
                currentTokens.add(token)
                if (isMeaningfulItemWord(token)) {
                    hasItemWord = true
                }
            }
            i += 1
        }

        if (currentTokens.isNotEmpty()) {
            chunks.add(currentTokens.joinToString(" "))
        }
        return if (chunks.isEmpty()) listOf(segment) else chunks
    }

    private fun isPriceSplitCandidate(
        token: String,
        nextToken: String?,
        hasItemWord: Boolean,
    ): Boolean {
        if (!hasItemWord) return false
        if (!isNumericOrCurrencyNumber(token)) return false
        if (nextToken != null) {
            val nextClean = cleanAlphaWord(nextToken)
            if (unitAliases.containsKey(nextClean)) return false
        }
        return true
    }

    private fun containsAnotherExpense(remainingTokens: List<String>): Boolean {
        if (remainingTokens.size < 2) return false
        val hasWord = remainingTokens.any { isMeaningfulItemWord(it) }
        val hasNumber = remainingTokens.any { isNumericOrCurrencyNumber(it) }
        return hasWord && hasNumber
    }

    private fun isNumericOrCurrencyNumber(token: String): Boolean {
        val trimmed = token.trim(',', '.', ':', ';')
        return Regex("^[₹\$€£]?\\d+(?:,\\d{3})*(?:\\.\\d{1,2})?$").matches(trimmed)
    }

    private fun cleanAlphaWord(token: String): String {
        return token.lowercase().trim(',', '.', ':', ';', '-', '!')
    }

    private fun isMeaningfulItemWord(token: String): Boolean {
        if (!token.any { it.isLetter() }) return false
        if (isNumericOrCurrencyNumber(token)) return false
        val word = cleanAlphaWord(token)
        if (word.isEmpty()) return false
        return word !in unitAliases && word !in currencyWords && word !in nonItemConnectorWords
    }

    private fun parseSingleSegment(
        segment: String,
        expenseDate: AppDate,
    ): ParsedExpense? {
        var working = normalizeAttachedUnits(normalizeWordNumbers(segment))

        // 1. Extract explicit or implicit cost
        val priceResult = extractPrice(working) ?: return null
        val cost = priceResult.first
        if (cost <= 0.0) return null
        working = priceResult.second

        // 2. Extract optional quantity + unit (e.g., "1 kg", "2.5 liters", "half kg")
        val (quantity, unit, afterQty) = extractQuantityAndUnit(working)
        working = afterQty

        // 3. Clean up remaining text into a crisp item name
        val itemName = cleanItemName(working).ifBlank {
            "Expense"
        }

        val category = ExpenseCategorizer.categorize("$itemName $segment")

        return ParsedExpense(
            itemName = itemName,
            quantity = quantity,
            unit = unit,
            cost = cost,
            category = category,
            expenseDate = expenseDate,
            rawTranscript = segment.trim(),
        )
    }

    private fun extractDateHint(input: String, defaultDate: AppDate): Pair<AppDate, String> {
        var text = input
        var date = defaultDate

        val daysAgoMatch = Regex("\\b(\\d+)\\s+days?\\s+ago\\b", RegexOption.IGNORE_CASE).find(text)
        if (daysAgoMatch != null) {
            val days = daysAgoMatch.groupValues[1].toIntOrNull()
            if (days != null && days in 1..365) {
                date = AppDate.today().minusDays(days)
                text = text.removeRange(daysAgoMatch.range).trim()
                return date to text
            }
        }

        val yesterdayRegex = Regex("\\byesterday\\b", RegexOption.IGNORE_CASE)
        if (yesterdayRegex.containsMatchIn(text)) {
            date = AppDate.today().minusDays(1)
            text = text.replace(yesterdayRegex, " ").trim()
            return date to text
        }

        val todayRegex = Regex("\\btoday\\b", RegexOption.IGNORE_CASE)
        if (todayRegex.containsMatchIn(text)) {
            date = AppDate.today()
            text = text.replace(todayRegex, " ").trim()
            return date to text
        }

        return date to text
    }

    private fun normalizeAttachedUnits(input: String): String {
        val unitKeysPattern = unitAliases.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
        val attachedRegex = Regex("\\b(\\d+(?:\\.\\d+)?)($unitKeysPattern)\\b", RegexOption.IGNORE_CASE)
        return attachedRegex.replace(input) { match ->
            "${match.groupValues[1]} ${match.groupValues[2]}"
        }
    }

    private fun normalizeWordNumbers(input: String): String {
        var result = " $input "

        // Normalize compound spoken numbers first, e.g. "forty five" or "forty-five" -> "45"
        val tensPattern = tensWords.keys.joinToString("|")
        val onesPattern = onesWords.keys.joinToString("|")
        val compoundRegex = Regex("\\b($tensPattern)[\\s-]+($onesPattern)\\b", RegexOption.IGNORE_CASE)
        result = compoundRegex.replace(result) { match ->
            val tens = tensWords[match.groupValues[1].lowercase()] ?: 0
            val ones = onesWords[match.groupValues[2].lowercase()] ?: 0
            (tens + ones).toString()
        }

        // Replace single-word numbers (except "a"/"an" so phrases like "a litre milk" stay intact)
        val sortedKeys = wordNumbers.keys.sortedByDescending { it.length }
        for (word in sortedKeys) {
            if (word == "a" || word == "an") continue
            val value = wordNumbers[word] ?: continue
            val formatted = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
            result = result.replace(Regex("\\b${Regex.escape(word)}\\b", RegexOption.IGNORE_CASE), formatted)
        }
        return result.replace(Regex("\\s+"), " ").trim()
    }

    private fun extractPrice(input: String): Pair<Double, String>? {
        // Pattern 1: explicit price keyword before number: "with price 75", "price 75", "for 50", "at 120", "cost 200", "spent 200", "paid 50"
        val keywordPriceRegex = Regex(
            "(?:with\\s+price(?:\\s+of)?|price(?:\\s+is|\\s+of)?|cost(?:ing)?(?:\\s+of)?|amount(?:\\s+of)?|spent|paid|for|at)\\s*[₹\$€£]?(?:rs\\.?|inr|usd)?\\s*(\\d+(?:,\\d{3})*(?:\\.\\d{1,2})?)\\s*(?:rs\\.?|rupees?|inr|dollars?|usd|euros?|pounds?|bucks?|buck)?",
            RegexOption.IGNORE_CASE,
        )
        val keywordMatches = keywordPriceRegex.findAll(input).toList()
        if (keywordMatches.isNotEmpty()) {
            // Prefer explicit price/cost/for/at match (usually the last price phrase if multiple, e.g., "for 2 kg ... for 50")
            val chosen = keywordMatches.lastOrNull { match ->
                val raw = match.value.lowercase()
                raw.contains("price") || raw.contains("cost") || raw.contains("amount") ||
                    raw.contains("spent") || raw.contains("paid") || !isFollowedByUnit(input, match.range.last)
            } ?: keywordMatches.last()

            val amount = chosen.groupValues[1].replace(",", "").toDoubleOrNull()
            if (amount != null) {
                val remaining = input.removeRange(chosen.range).replace(Regex("\\s+"), " ").trim()
                return amount to remaining
            }
        }

        // Pattern 2: number with currency symbol or currency word: "₹75", "$12.50", "75 rupees", "rs 75"
        val currencyRegex = Regex(
            "(?:[₹\$€£]\\s*(\\d+(?:,\\d{3})*(?:\\.\\d{1,2})?))|(?:(\\d+(?:,\\d{3})*(?:\\.\\d{1,2})?)\\s*(?:rs\\.?|rupees?|inr|dollars?|usd|euros?|pounds?|bucks?|buck)\\b)",
            RegexOption.IGNORE_CASE,
        )
        val currencyMatch = currencyRegex.findAll(input).lastOrNull()
        if (currencyMatch != null) {
            val numStr = currencyMatch.groupValues[1].ifBlank { currencyMatch.groupValues[2] }
            val amount = numStr.replace(",", "").toDoubleOrNull()
            if (amount != null) {
                val remaining = input.removeRange(currencyMatch.range).replace(Regex("\\s+"), " ").trim()
                return amount to remaining
            }
        }

        // Pattern 3: fallback — trailing or standalone number NOT immediately followed by a measurement unit
        val numberRegex = Regex("\\b(\\d+(?:,\\d{3})*(?:\\.\\d{1,2})?)\\b")
        val candidates = numberRegex.findAll(input).toList()
        val nonUnitCandidate = candidates.lastOrNull { !isFollowedByUnit(input, it.range.last) }
            ?: candidates.lastOrNull()
        if (nonUnitCandidate != null) {
            val amount = nonUnitCandidate.groupValues[1].replace(",", "").toDoubleOrNull()
            if (amount != null) {
                val remaining = input.removeRange(nonUnitCandidate.range).replace(Regex("\\s+"), " ").trim()
                return amount to remaining
            }
        }

        return null
    }

    private fun isFollowedByUnit(text: String, numberEndIndex: Int): Boolean {
        if (numberEndIndex + 1 >= text.length) return false
        val after = text.substring(numberEndIndex + 1).trimStart()
        val nextWord = after.split(Regex("\\s+")).firstOrNull()?.lowercase()?.trim(',', '.') ?: return false
        return unitAliases.containsKey(nextWord)
    }

    private data class QuantityExtraction(
        val quantity: Double?,
        val unit: String?,
        val remainingText: String,
    )

    private fun extractQuantityAndUnit(input: String): QuantityExtraction {
        val unitKeysPattern = unitAliases.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
        val qtyWithUnitRegex = Regex(
            "\\b(\\d+(?:\\.\\d+)?|a|an)\\s*($unitKeysPattern)\\b(?:\\s+of\\b)?",
            RegexOption.IGNORE_CASE,
        )
        val match = qtyWithUnitRegex.find(input)
        if (match != null) {
            val rawNum = match.groupValues[1].lowercase()
            val qty = if (rawNum == "a" || rawNum == "an") 1.0 else rawNum.toDoubleOrNull()
            val rawUnit = match.groupValues[2].lowercase()
            val canonicalUnit = unitAliases[rawUnit] ?: rawUnit
            val remaining = input.removeRange(match.range).replace(Regex("\\s+"), " ").trim()
            return QuantityExtraction(qty, canonicalUnit, remaining)
        }

        // Check if there's a standalone leading count like "3 apples" or "2 coffees" (without a weight/volume unit)
        val cleaned = input.replace(leadingFillerRegex, "").trim()
        val leadingCountRegex = Regex("^(\\d+(?:\\.\\d+)?)\\s+([a-zA-Z].*)$")
        val countMatch = leadingCountRegex.find(cleaned)
        if (countMatch != null) {
            val qty = countMatch.groupValues[1].toDoubleOrNull()
            val rest = countMatch.groupValues[2]
            if (qty != null && qty > 0.0 && qty <= 99.0) {
                return QuantityExtraction(qty, "pcs", rest)
            }
        }

        return QuantityExtraction(null, null, input)
    }

    private fun cleanItemName(input: String): String {
        var text = input.trim()
        // Strip leading action verbs repeatedly ("buying", "bought", "paid", "spent")
        var previous: String
        do {
            previous = text
            text = text.replace(leadingFillerRegex, "").trim()
        } while (text != previous)

        text = text.replace(connectorNoiseRegex, " ")
        text = text.replace(Regex("[₹\$€£,]"), " ")
        text = text.replace(Regex("\\s+"), " ").trim()

        // Strip trailing/leading punctuation
        text = text.trim('-', '.', ':', ';', ' ')

        if (text.isBlank()) return ""
        return text.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase() else ch.toString()
                }
            }
    }
}
