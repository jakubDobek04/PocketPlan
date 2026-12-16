package com.example.pocketplan

data class SavingsGoal(
    val id: Int = 0,
    val name: String = "",
    val target: Double = 0.0,
    val saved: Double = 0.0
) {
    val isAchieved: Boolean
        get() = target > 0.0 && saved >= target

    val progress: Float
        get() = if (target > 0.0) (saved / target * 100.0).toFloat().coerceIn(0f, 100f) else 0f

    val remaining: Double
        get() = (target - saved).coerceAtLeast(0.0)
}
