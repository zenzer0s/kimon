package com.zenzeros.kimon.widget

enum class WidgetStyle(val id: String, val label: String, val subtitle: String) {
    PIXEL_EXPRESSIVE("PIXEL_EXPRESSIVE", "Pixel Expressive", "Tonal cards & wavy shapes"),
    EDITORIAL("EDITORIAL", "Editorial", "Obsidian Swiss minimalism"),
    HEALTH_MODULAR("HEALTH_MODULAR", "Health Rings", "Chunky luminous rings & bars"),
    NOTHING_GEOMETRIC("NOTHING_GEOMETRIC", "Geometric", "Dot-matrix & vermilion pop");

    companion object {
        fun fromId(id: String?): WidgetStyle {
            return entries.firstOrNull { it.id == id } ?: PIXEL_EXPRESSIVE
        }
    }
}
