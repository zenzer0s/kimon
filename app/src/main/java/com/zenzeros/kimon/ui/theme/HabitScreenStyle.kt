package com.zenzeros.kimon.ui.theme

enum class HabitScreenStyle(
    val id: String,
    val label: String,
    val subtitle: String
) {
    PIXEL_EXPRESSIVE(
        id = "pixel",
        label = "Pixel Expressive",
        subtitle = "Wavy rings · Tonal cards"
    ),
    EDITORIAL(
        id = "editorial",
        label = "Editorial",
        subtitle = "Swiss type · Hairlines"
    );

    companion object {
        fun fromId(id: String?): HabitScreenStyle =
            entries.firstOrNull { it.id == id } ?: PIXEL_EXPRESSIVE
    }
}
