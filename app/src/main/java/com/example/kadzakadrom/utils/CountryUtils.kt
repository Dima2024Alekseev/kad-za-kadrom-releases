package com.example.kadzakadrom.utils

object CountryUtils {

    private val countryNamesMap = mapOf(
        "US" to "США", "RU" to "Россия", "GB" to "Великобритания", "FR" to "Франция",
        "DE" to "Германия", "KR" to "Южная Корея", "JP" to "Япония", "CN" to "Китай",
        "IT" to "Италия", "ES" to "Испания", "CA" to "Канада", "AU" to "Австралия",
        "IN" to "Индия", "MX" to "Мексика", "BR" to "Бразилия", "SE" to "Швеция",
        "NO" to "Норвегия", "DK" to "Дания", "FI" to "Финляндия", "PL" to "Польша",
        "UA" to "Украина", "BY" to "Беларусь", "KZ" to "Казахстан", "TR" to "Турция",
        "NZ" to "Новая Зеландия", "IE" to "Ирландия", "BE" to "Бельгия", "NL" to "Нидерланды",
        "AT" to "Австрия", "CH" to "Швейцария", "CZ" to "Чехия", "HU" to "Венгрия",
        "HK" to "Гонконг", "TW" to "Тайвань", "AR" to "Аргентина", "CL" to "Чили"
    )

    fun getCountryFlag(isoCode: String): String {
        val uppercase = isoCode.uppercase().trim()
        if (uppercase.length != 2) return ""
        return try {
            val firstLetter = Character.codePointAt(uppercase, 0) - 0x41 + 0x1F1E6
            val secondLetter = Character.codePointAt(uppercase, 1) - 0x41 + 0x1F1E6
            String(Character.toChars(firstLetter)) + String(Character.toChars(secondLetter))
        } catch (_: Exception) {
            ""
        }
    }

    fun getCountryName(isoCode: String): String {
        val uppercase = isoCode.uppercase().trim()
        return countryNamesMap[uppercase] ?: uppercase
    }

    fun formatCountriesWithFlags(isoCodes: List<String>): String {
        if (isoCodes.isEmpty()) return ""
        val flags = isoCodes.mapNotNull { getCountryFlag(it).ifBlank { null } }.distinct().joinToString(" ")
        val names = isoCodes.map { getCountryName(it) }.distinct().joinToString(", ")
        return if (flags.isNotBlank()) "$flags $names" else names
    }
}
