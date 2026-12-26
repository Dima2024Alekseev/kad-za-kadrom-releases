package com.example.kadzakadrom.utils

import java.util.Calendar

fun isUpcomingRelease(yearString: String): Boolean {
    if (yearString.isBlank()) return false
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    val match = Regex("""\b(20\d{2})\b""").find(yearString)
    val parsedYear = match?.groupValues?.get(1)?.toIntOrNull() ?: return false
    return parsedYear > currentYear
}
