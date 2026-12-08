package com.zenzeros.kimon.ui.habit

import androidx.annotation.DrawableRes
import com.zenzeros.kimon.R

data class HabitIconOption(
    val key: String,
    @DrawableRes val resId: Int,
    val label: String
)

object HabitIcons {
    val options: List<HabitIconOption> = listOf(
        HabitIconOption("ic_habit_streak", R.drawable.ic_habit_streak, "Streak"),
        HabitIconOption("ic_habit_water", R.drawable.ic_habit_water, "Water"),
        HabitIconOption("ic_habit_read", R.drawable.ic_habit_read, "Read"),
        HabitIconOption("ic_habit_workout", R.drawable.ic_habit_workout, "Workout"),
        HabitIconOption("ic_habit_run", R.drawable.ic_habit_run, "Run"),
        HabitIconOption("ic_habit_meditate", R.drawable.ic_habit_meditate, "Meditate"),
        HabitIconOption("ic_habit_sleep", R.drawable.ic_habit_sleep, "Sleep"),
        HabitIconOption("ic_habit_nutrition", R.drawable.ic_habit_nutrition, "Eat well"),
        HabitIconOption("ic_habit_journal", R.drawable.ic_habit_journal, "Journal"),
        HabitIconOption("ic_habit_code", R.drawable.ic_habit_code, "Code"),
        HabitIconOption("ic_habit_vitamins", R.drawable.ic_habit_vitamins, "Vitamins"),
        HabitIconOption("ic_habit_music", R.drawable.ic_habit_music, "Music"),
        HabitIconOption("ic_habit_creative", R.drawable.ic_habit_creative, "Create"),
        HabitIconOption("ic_habit_finance", R.drawable.ic_habit_finance, "Save"),
        HabitIconOption("ic_habit_clean", R.drawable.ic_habit_clean, "Tidy"),
        HabitIconOption("ic_habit_wellness", R.drawable.ic_habit_wellness, "Wellness")
    )

    @DrawableRes
    fun resolve(key: String): Int = when (key) {
        "ic_streak" -> R.drawable.ic_habit_streak
        "ic_steps" -> R.drawable.ic_habit_run
        "ic_moon" -> R.drawable.ic_habit_sleep
        "ic_sparkles" -> R.drawable.ic_habit_wellness
        "ic_star" -> R.drawable.ic_habit_meditate
        "ic_bolt" -> R.drawable.ic_habit_workout
        "ic_target" -> R.drawable.ic_habit_read
        "ic_focus" -> R.drawable.ic_habit_code
        else -> options.firstOrNull { it.key == key }?.resId ?: R.drawable.ic_habit_streak
    }
}
