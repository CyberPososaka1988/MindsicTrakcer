package com.mindsictrakcer.app.data.settings

enum class DashboardWidget(val id: String, val title: String) {
    WELCOME("welcome", "Приветствие и импорт"),
    SUMMARY("summary", "Сводные показатели"),
    TIMELINE("timeline", "Динамика эмоций"),
    LATEST_ENTRY("latest_entry", "Последняя эмоциональная запись"),
    SOURCES("sources", "Статус источников данных"),
    LAST_IMPORT("last_import", "Результат последнего CSV-импорта"),
    INSIGHTS("insights", "Сохранённые наблюдения")
}

/**
 * Small, version-tolerant preference codec for the existing Home dashboard.
 * Only the enabled widget order is persisted; no database schema change is needed.
 */
object DashboardWidgetConfig {
    val DEFAULTS: List<DashboardWidget> = listOf(
        DashboardWidget.WELCOME,
        DashboardWidget.SUMMARY,
        DashboardWidget.TIMELINE,
        DashboardWidget.LATEST_ENTRY,
        DashboardWidget.SOURCES,
        DashboardWidget.LAST_IMPORT,
        DashboardWidget.INSIGHTS
    )

    fun decode(serialized: String?): List<DashboardWidget> {
        if (serialized.isNullOrBlank()) return DEFAULTS
        val decoded = serialized.split(',')
            .mapNotNull { id -> DashboardWidget.entries.firstOrNull { it.id == id.trim() } }
            .distinct()
        return decoded.ifEmpty { DEFAULTS }
    }

    fun encode(widgets: List<DashboardWidget>): String {
        val unique = widgets.distinct()
        require(unique.isNotEmpty()) { "At least one dashboard widget must remain enabled." }
        return unique.joinToString(",") { it.id }
    }

    fun toggle(
        widgets: List<DashboardWidget>,
        widget: DashboardWidget,
        enabled: Boolean
    ): List<DashboardWidget> {
        val current = widgets.distinct()
        return when {
            enabled && widget !in current -> current + widget
            !enabled && widget in current && current.size > 1 -> current.filterNot { it == widget }
            else -> current
        }
    }

    fun move(
        widgets: List<DashboardWidget>,
        widget: DashboardWidget,
        direction: Int
    ): List<DashboardWidget> {
        require(direction == -1 || direction == 1) { "Direction must be -1 or 1." }
        val result = widgets.distinct().toMutableList()
        val index = result.indexOf(widget)
        val target = index + direction
        if (index < 0 || target !in result.indices) return result
        val moved = result.removeAt(index)
        result.add(target, moved)
        return result
    }
}
