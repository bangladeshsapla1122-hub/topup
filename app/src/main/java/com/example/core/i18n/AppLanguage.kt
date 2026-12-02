package com.example.core.i18n

enum class AppLanguage(val code: String, val label: String) {
    BN("bn", "বাংলা"),
    EN("en", "EN");

    fun toggled(): AppLanguage = if (this == BN) EN else BN

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: BN
    }
}
