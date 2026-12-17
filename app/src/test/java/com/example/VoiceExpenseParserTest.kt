package com.example

import com.example.data.model.ExpenseCategory
import com.example.nlp.VoiceExpenseParser
import com.example.util.AppDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceExpenseParserTest {

    private val fixedDate = AppDate(2026, 12, 17)

    @Test
    fun parsesItemQuantityUnitAndPrice() {
        val results = VoiceExpenseParser.parse("1 kg sugar with price 75", fixedDate)
        assertEquals(1, results.size)
        val item = results.first()
        assertEquals("Sugar", item.itemName)
        assertEquals(1.0, item.quantity!!, 0.001)
        assertEquals("kg", item.unit)
        assertEquals(75.0, item.cost, 0.001)
        assertEquals(ExpenseCategory.GROCERIES, item.category)
        assertEquals(fixedDate, item.expenseDate)
    }

    @Test
    fun parsesItemWithoutQuantityLogsJustCost() {
        val results = VoiceExpenseParser.parse("buying milk for 50", fixedDate)
        assertEquals(1, results.size)
        val item = results.first()
        assertEquals("Milk", item.itemName)
        assertNull(item.quantity)
        assertNull(item.unit)
        assertEquals(50.0, item.cost, 0.001)
        assertEquals(ExpenseCategory.GROCERIES, item.category)
    }

    @Test
    fun parsesWordNumbersAndFractions() {
        val results = VoiceExpenseParser.parse("half kg tomatoes price thirty", fixedDate)
        assertEquals(1, results.size)
        val item = results.first()
        assertEquals("Tomatoes", item.itemName)
        assertEquals(0.5, item.quantity!!, 0.001)
        assertEquals("kg", item.unit)
        assertEquals(30.0, item.cost, 0.001)
        assertEquals(ExpenseCategory.GROCERIES, item.category)
    }

    @Test
    fun categorizesTransportAndUtilities() {
        val uber = VoiceExpenseParser.parse("uber ride to office 240", fixedDate).first()
        assertEquals(ExpenseCategory.TRANSPORT, uber.category)
        assertEquals(240.0, uber.cost, 0.001)
        assertNull(uber.quantity)

        val electric = VoiceExpenseParser.parse("spent 1200 on electricity bill yesterday", fixedDate).first()
        assertEquals(ExpenseCategory.UTILITIES, electric.category)
        assertEquals(1200.0, electric.cost, 0.001)
        assertEquals(AppDate.today().minusDays(1), electric.expenseDate)
    }

    @Test
    fun parsesMultiItemUtterance() {
        val results = VoiceExpenseParser.parse("1 kg sugar for 75 and milk for 50", fixedDate)
        assertEquals(2, results.size)
        assertEquals("Sugar", results[0].itemName)
        assertEquals(1.0, results[0].quantity!!, 0.001)
        assertEquals("kg", results[0].unit)
        assertEquals(75.0, results[0].cost, 0.001)

        assertEquals("Milk", results[1].itemName)
        assertNull(results[1].quantity)
        assertEquals(50.0, results[1].cost, 0.001)
    }

    @Test
    fun returnsEmptyWhenNoPricePresent() {
        val results = VoiceExpenseParser.parse("just talking about groceries", fixedDate)
        assertTrue(results.isEmpty())
    }

    @Test
    fun parsesDecimalQuantityWithLiters() {
        val item = VoiceExpenseParser.parse("2.5 liters cooking oil at 450", fixedDate).firstOrNull()
        assertNotNull(item)
        assertEquals("Cooking Oil", item!!.itemName)
        assertEquals(2.5, item.quantity!!, 0.001)
        assertEquals("L", item.unit)
        assertEquals(450.0, item.cost, 0.001)
    }
}
