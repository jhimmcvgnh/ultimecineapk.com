package com.nuvio.app.features.addons

import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.CineSessionPersistence
import com.nuvio.app.core.auth.SavedHostSession
import kotlin.time.Clock

internal val ADULT_VIP_ADDON_URLS: List<String> = listOf(
    "https://midnight.stravo.site/local:ptbr/manifest.json",
    "https://xprn.notorrent2.workers.dev/manifest.json",
    "https://asa.00696900.xyz/OOR66kKK-E9wy7jg5lAcsWH4N01WVd6vwziEq1al5nlUp84gTkbvQ7Z23OttOfl-Qx8r7N_zOXACk6wQ22OBNW0iPZZefEQQe2mvaLvdbQDaOFlQa_sOc2geSdlRToSz0J3XUVq7EFtiV4pC2IEbhPT-4Luyovdj71gGm4Nx3qLk6DNPdhHFFCYZxt5DkzDQ2e8SILzg5Elnv-pt2obQj4jR_LeE-cllV5g6PZfukKi_fjh-PhfN5CxeN3ruILtB1_la_DsiZnaaTBltpgJd-2ixKcstYJeHC1YWp015FBaANl2sfEC1LvfXvZlsrMsMYMu113S-8HlZgorEpzaoTbRiiZ84wGTMFEj5Ls4Jhq0zC7ab/manifest.json",
)

private val ADULT_ADDON_HOSTS: Set<String> = setOf(
    "midnight.stravo.site",
    "xprn.notorrent2.workers.dev",
    "asa.00696900.xyz",
)

internal data class CpfValidationResult(
    val isValid: Boolean,
    val digits: String = "",
    val errorMessage: String? = null,
)

internal data class BirthDateValidationResult(
    val isValid: Boolean,
    val isAdult: Boolean = false,
    val age: Int = 0,
    val errorMessage: String? = null,
)

internal object AdultContentPolicy {

    fun isAdultUnlocked(
        session: SavedHostSession? = AuthRepository.hostSession.value ?: CineSessionPersistence.loadHostSession(),
    ): Boolean = session?.vipUnlocked == true && session.age18Verified && session.adultContentEnabled

    fun isAdultAddonUrl(rawUrl: String): Boolean {
        val cleaned = rawUrl.trim().lowercase()
        if (cleaned.isEmpty()) return false
        if (ADULT_VIP_ADDON_URLS.any { it.equals(cleaned, ignoreCase = true) }) {
            return true
        }
        val withoutScheme = cleaned
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("stremio://")
        val host = withoutScheme.substringBefore("/").substringBefore("?").substringBefore(":")
        return host in ADULT_ADDON_HOSTS
    }

    fun isAdultManifest(manifest: AddonManifest?): Boolean =
        manifest != null && (manifest.behaviorHints.adult || isAdultAddonUrl(manifest.transportUrl))

    fun isAdultAddon(addon: ManagedAddon): Boolean =
        isAdultAddonUrl(addon.manifestUrl) || isAdultManifest(addon.manifest)

    fun sanitizeCpfDigits(rawCpf: String): String = rawCpf.filter(Char::isDigit)

    fun formatCpfDisplay(rawCpf: String): String {
        val d = sanitizeCpfDigits(rawCpf).take(11)
        return buildString {
            d.forEachIndexed { index, ch ->
                if (index == 3 || index == 6) append('.')
                if (index == 9) append('-')
                append(ch)
            }
        }
    }

    /**
     * Strict Brazilian CPF mathematical validation (11 digits, rejects repeated sequences, checks both mod-11 digits).
     * Never persists or logs the raw CPF.
     */
    fun validateBrazilianCpfMath(rawCpf: String): CpfValidationResult {
        val digits = sanitizeCpfDigits(rawCpf)
        if (digits.length != 11) {
            return CpfValidationResult(
                isValid = false,
                errorMessage = "Informe um CPF válido com 11 números.",
            )
        }
        if (digits.all { it == digits[0] }) {
            return CpfValidationResult(
                isValid = false,
                errorMessage = "CPF inválido. Informe um CPF real.",
            )
        }
        var sum1 = 0
        for (i in 0 until 9) {
            sum1 += (digits[i] - '0') * (10 - i)
        }
        val rem1 = (sum1 * 10) % 11
        val d1 = if (rem1 == 10) 0 else rem1
        if (d1 != (digits[9] - '0')) {
            return CpfValidationResult(
                isValid = false,
                errorMessage = "CPF inválido. Confira os números digitados.",
            )
        }
        var sum2 = 0
        for (i in 0 until 10) {
            sum2 += (digits[i] - '0') * (11 - i)
        }
        val rem2 = (sum2 * 10) % 11
        val d2 = if (rem2 == 10) 0 else rem2
        if (d2 != (digits[10] - '0')) {
            return CpfValidationResult(
                isValid = false,
                errorMessage = "CPF inválido. Confira os números digitados.",
            )
        }
        return CpfValidationResult(isValid = true, digits = digits)
    }

    fun validateBirthDateAndAge18(
        day: Int,
        month: Int,
        year: Int,
        nowEpochMs: Long = Clock.System.now().toEpochMilliseconds(),
    ): BirthDateValidationResult {
        val (currentYear, currentMonth, currentDay) = utcDateFromEpochMs(nowEpochMs)
        return validateBirthDateAndAge18(
            day = day,
            month = month,
            year = year,
            currentYear = currentYear,
            currentMonth = currentMonth,
            currentDay = currentDay,
        )
    }

    fun validateBirthDateAndAge18(
        day: Int,
        month: Int,
        year: Int,
        currentYear: Int,
        currentMonth: Int,
        currentDay: Int,
    ): BirthDateValidationResult {
        if (year < 1900 || year > currentYear || month !in 1..12 || day < 1 || day > 31) {
            return BirthDateValidationResult(
                isValid = false,
                errorMessage = "Informe dia, mês e ano de nascimento válidos.",
            )
        }
        val maxDay = daysInMonth(year, month)
        if (day > maxDay) {
            return BirthDateValidationResult(
                isValid = false,
                errorMessage = "A data de nascimento informada não existe no calendário.",
            )
        }
        val isFuture = year > currentYear ||
            (year == currentYear && month > currentMonth) ||
            (year == currentYear && month == currentMonth && day > currentDay)
        if (isFuture) {
            return BirthDateValidationResult(
                isValid = false,
                errorMessage = "A data de nascimento não pode estar no futuro.",
            )
        }
        var age = currentYear - year
        if (currentMonth < month || (currentMonth == month && currentDay < day)) {
            age -= 1
        }
        if (age < 18) {
            return BirthDateValidationResult(
                isValid = false,
                isAdult = false,
                age = age,
                errorMessage = "Conteúdo +18 bloqueado: é obrigatório ter 18 anos completos ou mais.",
            )
        }
        return BirthDateValidationResult(
            isValid = true,
            isAdult = true,
            age = age,
        )
    }

    private fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    private fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeapYear(year)) 29 else 28
        else -> 0
    }

    /**
     * Exact Gregorian calendar conversion from UTC epoch milliseconds (Howard Hinnant algorithm).
     */
    internal fun utcDateFromEpochMs(epochMs: Long): Triple<Int, Int, Int> {
        val millisPerDay = 86_400_000L
        val z = (if (epochMs >= 0L) epochMs / millisPerDay else (epochMs - millisPerDay + 1L) / millisPerDay) + 719_468L
        val era = (if (z >= 0L) z else z - 146_096L) / 146_097L
        val doe = (z - era * 146_097L) // [0, 146096]
        val yoe = (doe - doe / 1460L + doe / 36_524L - doe / 146_096L) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = (doy - (153L * mp + 2L) / 5L + 1L).toInt()
        val m = (mp + (if (mp < 10L) 3L else -9L)).toInt()
        val year = (y + (if (m <= 2) 1L else 0L)).toInt()
        return Triple(year, m, d)
    }
}
