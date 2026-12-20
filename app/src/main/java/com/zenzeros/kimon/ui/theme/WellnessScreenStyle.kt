package com.zenzeros.kimon.ui.theme

enum class WellnessScreenStyle(
    val id: String,
    val label: String,
    val subtitle: String
) {
    PIXEL_EXPRESSIVE(
        id = "pixel",
        label = "Pixel Expressive",
        subtitle = "Wavy rings · Tonal cards"
    ),
    HEALTH_MODULAR(
        id = "health",
        label = "Health Modular",
        subtitle = "Activity rings · Bento cards"
    ),
    EDITORIAL(
        id = "editorial",
        label = "Editorial",
        subtitle = "Swiss type · Hairlines"
    );

    companion object {
        fun fromId(id: String?): WellnessScreenStyle =
            entries.firstOrNull { it.id == id } ?: PIXEL_EXPRESSIVE
    }
}
