package com.example.cashia.ui.screens.category

import com.example.cashia.models.CustomCategory
import com.example.cashia.models.ResolvedCategory
import java.util.Locale

enum class CategoryScope(val label: String) {
    ALL("All"),
    CUSTOM("Custom"),
    BUILT_IN("Built-in")
}

data class SystemCategoryGroup(
    val parent: ResolvedCategory,
    val children: List<ResolvedCategory>
)

data class FilteredCategoryManagementContent(
    val customCategories: List<CustomCategory>,
    val systemGroups: List<SystemCategoryGroup>
)

fun filterCategoryManagementContent(
    query: String,
    scope: CategoryScope,
    customCategories: List<CustomCategory>,
    allCategories: List<ResolvedCategory>
): FilteredCategoryManagementContent {
    val normalizedQuery = query.trim().lowercase(Locale.getDefault())

    val filteredCustom = when (scope) {
        CategoryScope.BUILT_IN -> emptyList()
        else -> customCategories.filter { category ->
            categoryMatchesQuery(
                label = category.label,
                emoji = category.emoji,
                query = normalizedQuery
            ) || keywordsMatchQuery(category.keywords, normalizedQuery)
        }
    }

    val filteredSystem = when (scope) {
        CategoryScope.CUSTOM -> emptyList()
        else -> filterSystemGroups(allCategories, normalizedQuery)
    }

    return FilteredCategoryManagementContent(
        customCategories = filteredCustom,
        systemGroups = filteredSystem
    )
}

private fun filterSystemGroups(
    allCategories: List<ResolvedCategory>,
    query: String
): List<SystemCategoryGroup> {
    val system = allCategories.filter { it.isSystem }
    val childrenByParent = system.filter { it.parentId != null }
        .groupBy { it.parentId.orEmpty() }
    val parents = system.filter { it.parentId == null }

    return parents.mapNotNull { parent ->
        val children = childrenByParent[parent.id].orEmpty()

        if (query.isBlank()) {
            return@mapNotNull SystemCategoryGroup(parent = parent, children = children)
        }

        val parentMatches = categoryMatchesQuery(parent.label, parent.emoji, query)
        val matchingChildren = children.filter { child ->
            categoryMatchesQuery(child.label, child.emoji, query)
        }

        if (!parentMatches && matchingChildren.isEmpty()) {
            null
        } else {
            SystemCategoryGroup(
                parent = parent,
                children = if (parentMatches) children else matchingChildren
            )
        }
    }
}

private fun categoryMatchesQuery(label: String, emoji: String, query: String): Boolean {
    if (query.isBlank()) return true
    val loweredLabel = label.lowercase(Locale.getDefault())
    return loweredLabel.contains(query) || emoji.contains(query)
}

private fun keywordsMatchQuery(rawKeywords: String, query: String): Boolean {
    if (query.isBlank()) return true
    return rawKeywords.split(",")
        .map { it.trim() }
        .any { it.isNotBlank() && it.contains(query, ignoreCase = true) }
}
