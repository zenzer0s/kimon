package com.zenzeros.kimon.ui.theme

enum class FocusScreenStyle(
    val id: String,
    val label: String,
    val subtitle: String
) {
    PIXEL_EXPRESSIVE(
        id = "pixel",
        label = "Pixel Expressive",
        subtitle = "Expressive clocks · Tonal cards"
    ),
    EDITORIAL(
        id = "editorial",
        label = "Editorial",
        subtitle = "Swiss dial · Hairlines"
    );

    companion object {
        fun fromId(id: String?): FocusScreenStyle =
            entries.firstOrNull { it.id == id } ?: PIXEL_EXPRESSIVE
    }
}
