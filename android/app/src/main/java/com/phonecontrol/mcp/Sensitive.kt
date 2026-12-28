package com.phonecontrol.mcp

/** Sunucu looksSensitive ile uyumlu sezgisel filtre; parola/OTP/kart benzeri metin. */
object Sensitive {
    fun looksSensitive(text: String): Boolean {
        if (Regex("""^\s*\d{4,8}\s*$""").containsMatchIn(text)) return true
        if (Regex("""(sifre|parola|password|cvv|cvc|otp|dogrulama kodu|verification code)""", RegexOption.IGNORE_CASE)
                .containsMatchIn(text)
        ) return true
        val matches = Regex("""\d(?:[ -]?\d){12,18}""").findAll(text)
        for (m in matches) {
            val digits = m.value.filter { it.isDigit() }.map { it - '0' }.reversed()
            var sum = 0
            digits.forEachIndexed { i, n ->
                sum += if (i % 2 == 1) {
                    val d = n * 2
                    if (d > 9) d - 9 else d
                } else n
            }
            if (sum % 10 == 0) return true
        }
        return false
    }
}
