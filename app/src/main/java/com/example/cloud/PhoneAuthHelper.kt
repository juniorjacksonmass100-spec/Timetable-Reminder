package com.example.cloud

/**
 * Normalizes student phone numbers (no SMS OTP required) and routes Sign In inputs
 * between legacy email accounts and phone-registered accounts.
 */
object PhoneAuthHelper {

    private const val PHONE_ALIAS_DOMAIN = "phone.studysync.app"

    sealed class LoginIdentifier {
        data class Email(val email: String) : LoginIdentifier()
        data class Phone(val normalizedE164: String, val authEmail: String) : LoginIdentifier()
        data class Invalid(val reason: String) : LoginIdentifier()
    }

    /**
     * Normalizes local or international phone numbers to E.164 format (e.g. "+255712345678").
     * Defaults local leading-zero numbers (9–11 digits) to Tanzania "+255" while preserving
     * any explicit "+<countryCode>" prefix.
     */
    fun normalizePhoneNumber(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.contains("@")) return null

        val stripped = trimmed.replace(Regex("[\\s()\\-]+"), "")
        val normalized = when {
            stripped.startsWith("+") -> "+" + stripped.drop(1).filter { it.isDigit() }
            stripped.startsWith("00") -> "+" + stripped.drop(2).filter { it.isDigit() }
            stripped.startsWith("0") -> {
                val localDigits = stripped.drop(1).filter { it.isDigit() }
                if (localDigits.length in 8..10) "+255$localDigits" else "+$localDigits"
            }
            else -> {
                val digits = stripped.filter { it.isDigit() }
                if (digits.length == 9) "+255$digits" else "+$digits"
            }
        }

        // Verify original input didn't contain unexpected letters
        val disallowedChars = stripped.removePrefix("+").any { !it.isDigit() }
        if (disallowedChars) return null

        val digitCount = normalized.removePrefix("+").length
        return if (digitCount in 9..15) normalized else null
    }

    private val TZ_MOBILE_REGEX = Regex("^\\+255[67]\\d{8}$")

    /**
     * Strictly normalizes and validates a Tanzanian mobile number for new registrations.
     * Accepts only local `06x`/`07x` (10 digits), `2556x`/`2557x`, `+2556x`/`+2557x`,
     * or `002556x`/`002557x` formats after stripping spaces, hyphens, and parentheses.
     * Rejects landlines (02x), foreign country codes, letters, and wrong lengths.
     */
    fun normalizeTanzanianMobile(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.contains("@")) return null

        val stripped = trimmed.replace(Regex("[\\s()\\-]+"), "")
        if (stripped.removePrefix("+").any { !it.isDigit() }) return null

        val candidate = when {
            stripped.startsWith("+255") -> stripped
            stripped.startsWith("00255") -> "+${stripped.drop(2)}"
            stripped.startsWith("255") -> "+$stripped"
            stripped.startsWith("0") && stripped.length == 10 -> "+255${stripped.drop(1)}"
            stripped.length == 9 && (stripped.startsWith("6") || stripped.startsWith("7")) -> "+255$stripped"
            else -> return null
        }

        return if (TZ_MOBILE_REGEX.matches(candidate)) candidate else null
    }

    /**
     * Returns a clear, localized error message when [raw] is not a valid Tanzanian mobile number,
     * or null when valid.
     */
    fun tanzanianMobileValidationError(raw: String, isSw: Boolean = false): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return if (isSw) {
                "Weka namba yako ya simu ya Tanzania (mf. 0712 345 678 au +255 712 345 678)."
            } else {
                "Please enter your Tanzanian mobile number (e.g. 0712 345 678 or +255 712 345 678)."
            }
        }
        val stripped = trimmed.replace(Regex("[\\s()\\-]+"), "")
        if (stripped.contains("@") || stripped.removePrefix("+").any { !it.isDigit() }) {
            return if (isSw) {
                "Tumia namba za simu pekee (mf. 0712 345 678 au +255 712 345 678)."
            } else {
                "Only Tanzanian mobile digits are allowed (e.g. 0712 345 678 or +255 712 345 678)."
            }
        }
        if ((stripped.startsWith("+") && !stripped.startsWith("+255")) ||
            (stripped.startsWith("00") && !stripped.startsWith("00255"))
        ) {
            return if (isSw) {
                "Usajili unakubali namba za Tanzania (+255) pekee zinazoanza na 6 au 7."
            } else {
                "Registration only accepts Tanzanian numbers (+255) starting with 6 or 7."
            }
        }
        if (stripped.startsWith("02") || stripped.startsWith("+2552") || stripped.startsWith("2552")) {
            return if (isSw) {
                "Weka namba ya simu ya mkononi (06/07), si namba ya mezani."
            } else {
                "Please enter a Tanzanian mobile number (starting with 06 or 07), not a landline."
            }
        }
        return if (normalizeTanzanianMobile(trimmed) == null) {
            if (isSw) {
                "Namba si sahihi. Tumia mfumo wa Tanzania: 07XX XXX XXX, 06XX XXX XXX au +255 7XX XXX XXX."
            } else {
                "Invalid Tanzanian mobile number. Use 07XX XXX XXX, 06XX XXX XXX, or +255 7XX XXX XXX."
            }
        } else null
    }

    fun toAuthEmail(normalizedPhone: String): String {
        val digits = normalizedPhone.filter { it.isDigit() }
        return "p_${digits}@$PHONE_ALIAS_DOMAIN"
    }

    fun isSyntheticPhoneEmail(email: String): Boolean =
        email.trim().lowercase().endsWith("@$PHONE_ALIAS_DOMAIN")

    fun resolveSignInIdentifier(rawInput: String): LoginIdentifier {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return LoginIdentifier.Invalid("Please enter your phone number or email address.")
        }
        if (trimmed.contains("@")) {
            return if (trimmed.length >= 5 && trimmed.contains(".")) {
                LoginIdentifier.Email(trimmed)
            } else {
                LoginIdentifier.Invalid("Please enter a valid email address.")
            }
        }
        val normalized = normalizePhoneNumber(trimmed)
            ?: return LoginIdentifier.Invalid(
                "Please enter a valid phone number (e.g. 0712 345 678 or +255712345678) or email address."
            )
        return LoginIdentifier.Phone(
            normalizedE164 = normalized,
            authEmail = toAuthEmail(normalized)
        )
    }
}
