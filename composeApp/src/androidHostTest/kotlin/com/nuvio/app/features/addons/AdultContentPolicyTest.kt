package com.nuvio.app.features.addons

import com.nuvio.app.core.auth.SavedHostSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdultContentPolicyTest {

    @Test
    fun adultVipUrls_containsExactThreeRequestedAddonsAndNoneInDefaultAddons() {
        assertEquals(3, ADULT_VIP_ADDON_URLS.size)
        assertTrue(ADULT_VIP_ADDON_URLS.any { it == "https://midnight.stravo.site/local:ptbr/manifest.json" })
        assertTrue(ADULT_VIP_ADDON_URLS.any { it == "https://xprn.notorrent2.workers.dev/manifest.json" })
        assertTrue(ADULT_VIP_ADDON_URLS.any { it.startsWith("https://asa.00696900.xyz/OOR66kKK-") && it.endsWith("/manifest.json") })

        ADULT_VIP_ADDON_URLS.forEach { url ->
            assertTrue(AdultContentPolicy.isAdultAddonUrl(url), "Expected adult URL match for $url")
        }
        DEFAULT_ADDON_URLS.forEach { url ->
            assertFalse(AdultContentPolicy.isAdultAddonUrl(url), "Default addon must never be marked adult: $url")
        }
    }

    @Test
    fun brazilianCpfMathValidation_acceptsValidAndRejectsInvalidOrRepeated() {
        assertTrue(AdultContentPolicy.validateBrazilianCpfMath("52998224725").isValid)
        assertTrue(AdultContentPolicy.validateBrazilianCpfMath("529.982.247-25").isValid)

        assertFalse(AdultContentPolicy.validateBrazilianCpfMath("11111111111").isValid)
        assertFalse(AdultContentPolicy.validateBrazilianCpfMath("000.000.000-00").isValid)
        assertFalse(AdultContentPolicy.validateBrazilianCpfMath("52998224724").isValid)
        assertFalse(AdultContentPolicy.validateBrazilianCpfMath("1234567").isValid)
    }

    @Test
    fun birthDateAndAge18Validation_enforcesExactCalendarAnd18YearsBoundary() {
        // Impossible calendar dates
        assertFalse(AdultContentPolicy.validateBirthDateAndAge18(31, 2, 1995, 2026, 12, 13).isValid)
        assertFalse(AdultContentPolicy.validateBirthDateAndAge18(29, 2, 2001, 2026, 12, 13).isValid)
        // Leap year 29/02/2000 is valid and adult
        assertTrue(AdultContentPolicy.validateBirthDateAndAge18(29, 2, 2000, 2026, 12, 13).isValid)

        // 1 day before 18th birthday -> BLOCKED
        val underage = AdultContentPolicy.validateBirthDateAndAge18(14, 12, 2008, 2026, 12, 13)
        assertFalse(underage.isValid)
        assertFalse(underage.isAdult)
        assertEquals(17, underage.age)

        // Exactly 18th birthday -> ALLOWED
        val exactly18 = AdultContentPolicy.validateBirthDateAndAge18(13, 12, 2008, 2026, 12, 13)
        assertTrue(exactly18.isValid)
        assertTrue(exactly18.isAdult)
        assertEquals(18, exactly18.age)

        // Future date -> BLOCKED
        assertFalse(AdultContentPolicy.validateBirthDateAndAge18(1, 1, 2027, 2026, 12, 13).isValid)
    }

    @Test
    fun isAdultUnlocked_requiresVipAndAge18VerifiedAndAdultContentEnabled() {
        assertFalse(AdultContentPolicy.isAdultUnlocked(null))
        assertFalse(
            AdultContentPolicy.isAdultUnlocked(
                SavedHostSession(userId = "u1", email = "a@gmail.com", vipUnlocked = false, age18Verified = true, adultContentEnabled = true),
            ),
        )
        assertFalse(
            AdultContentPolicy.isAdultUnlocked(
                SavedHostSession(userId = "u1", email = "a@gmail.com", vipUnlocked = true, age18Verified = false, adultContentEnabled = true),
            ),
        )
        assertFalse(
            AdultContentPolicy.isAdultUnlocked(
                SavedHostSession(userId = "u1", email = "a@gmail.com", vipUnlocked = true, age18Verified = true, adultContentEnabled = false),
            ),
        )
        assertTrue(
            AdultContentPolicy.isAdultUnlocked(
                SavedHostSession(userId = "u1", email = "a@gmail.com", vipUnlocked = true, age18Verified = true, adultContentEnabled = true),
            ),
        )
    }

    @Test
    fun enabledAddons_filtersOutAdultAddonsWhenUnverified() {
        val regular = ManagedAddon(manifestUrl = DEFAULT_ADDON_URLS.first(), enabled = true)
        val adultByUrl = ManagedAddon(manifestUrl = ADULT_VIP_ADDON_URLS.first(), enabled = true)
        val adultByHint = ManagedAddon(
            manifestUrl = "https://example.com/custom/manifest.json",
            manifest = AddonManifest(
                id = "custom.adult",
                name = "Custom +18",
                description = "Adult",
                version = "1.0.0",
                resources = emptyList(),
                types = listOf("movie"),
                behaviorHints = AddonBehaviorHints(adult = true),
                transportUrl = "https://example.com/custom/manifest.json",
            ),
            enabled = true,
        )

        val visible = listOf(regular, adultByUrl, adultByHint).enabledAddons()
        assertEquals(listOf(regular), visible)
    }
}
