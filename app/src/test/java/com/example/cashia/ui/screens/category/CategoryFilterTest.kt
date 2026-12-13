package com.example.cashia.ui.screens.category

import com.example.cashia.models.CustomCategory
import com.example.cashia.models.ResolvedCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryFilterTest {

    private val customCategories = listOf(
        CustomCategory(
            id = "custom_family",
            label = "Family",
            emoji = "👨‍👩‍👧",
            keywords = "mum,wife,school"
        ),
        CustomCategory(
            id = "custom_side_hustle",
            label = "Side Hustle",
            emoji = "💼",
            keywords = "client,invoice"
        )
    )

    private val allCategories = listOf(
        ResolvedCategory(id = "FOOD", label = "Food & Drinks", emoji = "🍽️", isSystem = true),
        ResolvedCategory(
            id = "GROCERIES",
            label = "Groceries",
            emoji = "🛒",
            isSystem = true,
            parentId = "FOOD"
        ),
        ResolvedCategory(
            id = "FAST_FOOD",
            label = "Fast Food",
            emoji = "🍟",
            isSystem = true,
            parentId = "FOOD"
        ),
        ResolvedCategory(id = "TRANSPORT", label = "Transport", emoji = "🚌", isSystem = true)
    )

    @Test
    fun `filters custom categories by keyword`() {
        val result = filterCategoryManagementContent(
            query = "wife",
            scope = CategoryScope.ALL,
            customCategories = customCategories,
            allCategories = allCategories
        )

        assertEquals(1, result.customCategories.size)
        assertEquals("custom_family", result.customCategories.first().id)
    }

    @Test
    fun `keeps parent and matching child when child query matches`() {
        val result = filterCategoryManagementContent(
            query = "groc",
            scope = CategoryScope.BUILT_IN,
            customCategories = customCategories,
            allCategories = allCategories
        )

        assertEquals(1, result.systemGroups.size)
        assertEquals("FOOD", result.systemGroups.first().parent.id)
        assertEquals(listOf("GROCERIES"), result.systemGroups.first().children.map { it.id })
    }

    @Test
    fun `shows all children when parent matches query`() {
        val result = filterCategoryManagementContent(
            query = "food",
            scope = CategoryScope.BUILT_IN,
            customCategories = customCategories,
            allCategories = allCategories
        )

        assertEquals(1, result.systemGroups.size)
        assertEquals(listOf("GROCERIES", "FAST_FOOD"), result.systemGroups.first().children.map { it.id })
    }

    @Test
    fun `scope custom hides built in`() {
        val result = filterCategoryManagementContent(
            query = "",
            scope = CategoryScope.CUSTOM,
            customCategories = customCategories,
            allCategories = allCategories
        )

        assertTrue(result.systemGroups.isEmpty())
        assertEquals(2, result.customCategories.size)
    }
}
