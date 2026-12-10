package com.nuvio.app.features.updater

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nuvio.app.core.ui.NuvioTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w411dp-h891dp")
class AppUpdaterBannerTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun whiteUpdateBannerDisplaysVersionAndTriggersActions() {
        var downloadClicks = 0
        var releaseNotesClicks = 0
        var dismissClicks = 0

        val update = AppUpdate(
            tag = "0.8.2",
            title = "Cine Ultimate 0.8.2",
            notes = "Correções e melhorias.",
            releaseUrl = null,
            assetName = "cine-ultimate-0.8.2-universal.apk",
            assetUrl = "https://example.com/app.apk",
            assetSizeBytes = 165L * 1024L * 1024L,
        )

        compose.setContent {
            NuvioTheme {
                AppUpdateBanner(
                    state = AppUpdaterUiState(
                        update = update,
                        isUpdateAvailable = true,
                        showDialog = true,
                    ),
                    update = update,
                    onDownload = { downloadClicks++ },
                    onInstall = {},
                    onShowReleaseNotes = { releaseNotesClicks++ },
                    onDismiss = { dismissClicks++ },
                )
            }
        }

        compose.onNodeWithText("0.8.2 • 165 MB").assertIsDisplayed()
        compose.onNodeWithText("Atualização disponível").assertIsDisplayed()
        compose.onNodeWithText("Atualizar").assertIsDisplayed().performClick()
        assertEquals(1, downloadClicks)

        compose.onNodeWithContentDescription("Notas de lançamento").performClick()
        assertEquals(1, releaseNotesClicks)

        compose.onNodeWithContentDescription("Fechar").performClick()
        assertEquals(1, dismissClicks)
    }
}
