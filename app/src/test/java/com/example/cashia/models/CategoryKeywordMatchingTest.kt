package com.example.cashia.models

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryKeywordMatchingTest {

    @Test
    fun `custom keyword matching is case insensitive`() {
        val custom = CustomCategory(
            id = "custom_family",
            label = "Family",
            emoji = "👨‍👩‍👧",
            keywords = "MUM,School"
        )

        val categoryId = guessCategory(
            recipient = "Paid to mum grocery",
            type = "expense",
            customCategories = listOf(custom)
        )

        assertEquals("custom_family", categoryId)
    }

    @Test
    fun `uppercase recipient still matches lowercase keyword`() {
        val custom = CustomCategory(
            id = "custom_family",
            label = "Family",
            emoji = "👨‍👩‍👧",
            keywords = "wife"
        )

        val categoryId = guessCategory(
            recipient = "SENT TO WIFE ALLOWANCE",
            type = "expense",
            customCategories = listOf(custom)
        )

        assertEquals("custom_family", categoryId)
    }
}
