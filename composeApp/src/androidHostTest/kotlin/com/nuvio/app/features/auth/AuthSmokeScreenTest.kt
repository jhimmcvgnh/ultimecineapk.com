package com.nuvio.app.features.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.nuvio.app.AppScreenTab
import com.nuvio.app.CINE_3D_APK_URL
import com.nuvio.app.buildMainFloatingNavigationItems
import com.nuvio.app.core.auth.CinePlanInfo
import com.nuvio.app.core.auth.SavedHostSession
import com.nuvio.app.core.ui.AppTheme
import com.nuvio.app.core.ui.FloatingNavigationBar
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.hasCine3dNavUnlock
import com.nuvio.app.features.referral.AdultCpfVerificationDialog
import com.nuvio.app.features.referral.ReferralHubContent
import com.nuvio.app.features.settings.AppIconOption
import com.nuvio.app.features.settings.AppIconPicker
import com.nuvio.app.features.settings.AppIconSettingsState
import com.nuvio.app.features.settings.AppearanceThemePicker
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 34], qualifiers = "w600dp-h1120dp")
class AuthSmokeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun smokePaperCard_rendersWithoutCrashAcrossApiLevels() {
        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.size(600.dp, 680.dp)) {
                    SmokePaperCard(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                        ) {
                            Text(
                                text = "Cine Ultimate Smoke Hero",
                                modifier = Modifier.align(Alignment.BottomStart),
                            )
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithText("Cine Ultimate Smoke Hero").assertIsDisplayed()
    }

    @Test
    fun paywallPreCheckoutSection_preservesPaymentAndProfileLoginActions() {
        var checkoutClicked = false
        var trialClicked = false
        var loginClicked = false

        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.size(440.dp, 980.dp)) {
                    AppPaywallPreCheckoutSection(
                        metrics = LargeAuthFormMetrics,
                        scale = 1f,
                        primaryHeight = 52.dp,
                        priceLabel = "R$ 29,00",
                        isWaitingPayment = false,
                        confirmedPaidEmail = null,
                        manualCheckEmail = "",
                        showManualEmailFallback = false,
                        isConfirmingPayment = false,
                        authError = null,
                        onGoToCheckout = { checkoutClicked = true },
                        onStartFreeTrial = { trialClicked = true },
                        onManualCheckEmailChange = {},
                        onProceedPaid = {},
                        onOpenExistingAccountLogin = { loginClicked = true },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Libere o Acesso ao Cine Ultimate").assertIsDisplayed()
        composeRule.onNodeWithText("Pagamento Único de R$ 29,00 (Sem mensalidade)").assertIsDisplayed()
        composeRule.onNodeWithText("⚡ Pagar R$ 29,00 no Site e Liberar").assertIsDisplayed().performClick()
        assertTrue(checkoutClicked)

        composeRule.onNodeWithText("🎁 Teste Grátis de 30 Dias (Criar Conta)").assertIsDisplayed().performClick()
        assertTrue(trialClicked)

        composeRule.onNodeWithText(
            "💡 Dica: inicie o teste grátis de 30 dias e recomende 1 amigo dentro do app para pagar metade do preço (R$ 50,00 no lugar de R$ 29,00) + VIP e brinde grátis quando for assinar.",
        ).assertIsDisplayed()

        composeRule.onNodeWithText("Já possui conta e senha cadastradas? Fazer Login").assertIsDisplayed().performClick()
        assertTrue(loginClicked)
    }

    @Test
    fun paywallPreCheckoutSection_locksFreeTrialWhen20DaysExpiredAndRequiresSameGmail() {
        var checkoutClicked = false

        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.size(440.dp, 980.dp)) {
                    AppPaywallPreCheckoutSection(
                        metrics = LargeAuthFormMetrics,
                        scale = 1f,
                        primaryHeight = 52.dp,
                        priceLabel = "R$ 29,00",
                        isWaitingPayment = false,
                        confirmedPaidEmail = null,
                        manualCheckEmail = "teste20dias@gmail.com",
                        showManualEmailFallback = false,
                        isConfirmingPayment = false,
                        lockedTrialEmail = "teste20dias@gmail.com",
                        isTrialExpired = true,
                        authError = null,
                        onGoToCheckout = { checkoutClicked = true },
                        onManualCheckEmailChange = {},
                        onProceedPaid = {},
                        onOpenExistingAccountLogin = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("⏳ TESTE GRÁTIS DE 30 DIAS ENCERRADO").assertIsDisplayed()
        composeRule.onNodeWithText("⚡ Pagar R$ 29,00 no Site e Liberar").assertIsDisplayed().performClick()
        assertTrue(checkoutClicked)
    }

    @Test
    fun paywallPreCheckoutSection_displaysManualVerificationAndProceedButtonWhenWaiting() {
        var proceedClicked = false
        var emailValue = ""

        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.size(440.dp, 820.dp)) {
                    AppPaywallPreCheckoutSection(
                        metrics = LargeAuthFormMetrics,
                        scale = 1f,
                        primaryHeight = 52.dp,
                        priceLabel = "R$ 29,00",
                        isWaitingPayment = true,
                        confirmedPaidEmail = null,
                        manualCheckEmail = emailValue,
                        showManualEmailFallback = true,
                        isConfirmingPayment = false,
                        authError = null,
                        onGoToCheckout = {},
                        onManualCheckEmailChange = { emailValue = it },
                        onProceedPaid = { proceedClicked = true },
                        onOpenExistingAccountLogin = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Gmail usado no PIX do site").assertIsDisplayed()
        composeRule.onNodeWithText("✓ Já fiz o pagamento • Prosseguir →").assertIsDisplayed().performClick()
        assertTrue(proceedClicked)
        assertEquals("", emailValue)
    }

    @Test
    fun animatedSignInCard_rendersLoginAndVerifiedSignUpAndTriggersCallbacks() {
        var submitCount = 0
        var toggleCount = 0
        var backCount = 0

        composeRule.setContent {
            MaterialTheme {
                AnimatedLoginAtmosphere(modifier = Modifier.size(440.dp, 860.dp)) {
                    AnimatedSignInCard(
                        priceLabel = "R$ 29,00",
                        verifiedPaidEmail = "cliente@gmail.com",
                        isSignUp = true,
                        email = "cliente@gmail.com",
                        password = "secret123",
                        passwordVisible = false,
                        isLoading = false,
                        authError = null,
                        metrics = LargeAuthFormMetrics,
                        scale = 1f,
                        headingStyle = MaterialTheme.typography.headlineSmall,
                        subtitleStyle = MaterialTheme.typography.bodyMedium,
                        onEmailChange = {},
                        onPasswordChange = {},
                        onPasswordVisibilityToggle = {},
                        onSubmit = { submitCount++ },
                        onToggleAuthMode = { toggleCount++ },
                        onReturnToPaywall = { backCount++ },
                        onEmailBoundsChange = {},
                        onPasswordBoundsChange = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Criar Conta Principal (Host)").assertIsDisplayed().performClick()
        assertEquals(1, submitCount)
        composeRule.onNodeWithText("← Voltar para a Tela de Pagamento PIX (R$ 29,00)").assertIsDisplayed().performClick()
        assertEquals(1, backCount)
        assertEquals(0, toggleCount)
    }

    @Test
    fun animatedSignInCard_renders20DayFreeTrialSignUpMode() {
        var trialSubmitted = 0

        composeRule.setContent {
            MaterialTheme {
                AnimatedLoginAtmosphere(modifier = Modifier.size(440.dp, 880.dp)) {
                    AnimatedSignInCard(
                        priceLabel = "R$ 29,00",
                        verifiedPaidEmail = null,
                        isSignUp = true,
                        isTrialSignUp = true,
                        email = "novo@gmail.com",
                        password = "secret123",
                        passwordVisible = false,
                        isLoading = false,
                        authError = null,
                        metrics = LargeAuthFormMetrics,
                        scale = 1f,
                        headingStyle = MaterialTheme.typography.headlineSmall,
                        subtitleStyle = MaterialTheme.typography.bodyMedium,
                        onEmailChange = {},
                        onPasswordChange = {},
                        onPasswordVisibilityToggle = {},
                        onSubmit = { trialSubmitted++ },
                        onToggleAuthMode = {},
                        onReturnToPaywall = {},
                        onEmailBoundsChange = {},
                        onPasswordBoundsChange = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Teste Grátis • 30 Dias").assertIsDisplayed()
        composeRule.onNodeWithText("Ativar Teste Grátis de 30 Dias").assertIsDisplayed().performClick()
        assertEquals(1, trialSubmitted)
    }

    @Test
    fun paywallPreCheckoutSection_shows50PercentReferralDiscountAndAppliedBanner() {
        var applyClicked = 0
        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.size(440.dp, 920.dp)) {
                    AppPaywallPreCheckoutSection(
                        metrics = LargeAuthFormMetrics,
                        scale = 1f,
                        primaryHeight = 52.dp,
                        priceLabel = "R$ 50,00",
                        anchorPriceLabel = "R$ 100,00",
                        discountedPriceLabel = "R$ 50,00",
                        hasReferralDiscount = true,
                        isWaitingPayment = false,
                        confirmedPaidEmail = null,
                        manualCheckEmail = "",
                        showManualEmailFallback = false,
                        isConfirmingPayment = false,
                        authError = null,
                        onGoToCheckout = {},
                        onManualCheckEmailChange = {},
                        onProceedPaid = {},
                        onOpenExistingAccountLogin = {},
                        onValidateReferralCode = { applyClicked++ },
                    )
                }
            }
        }

        composeRule.onNodeWithText("🎉 Desconto 50% OFF + VIP Ativado! De R$ 100,00 por R$ 50,00 (pagamento único).").assertIsDisplayed()
        composeRule.onNodeWithText("⚡ Pagar R$ 50,00 no Site e Liberar").assertIsDisplayed()
        assertEquals(0, applyClicked)
    }

    @Test
    fun animatedSignInCard_allowsTypingEmailPasswordAndReferralWithoutBlockingInput() {
        var latestEmail = ""
        var latestPassword = ""
        var latestReferral = ""

        composeRule.setContent {
            MaterialTheme {
                var email by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                var referral by remember { mutableStateOf("") }
                AnimatedLoginAtmosphere(modifier = Modifier.size(440.dp, 880.dp)) {
                    AnimatedSignInCard(
                        priceLabel = "R$ 100,00",
                        verifiedPaidEmail = null,
                        isSignUp = true,
                        isTrialSignUp = true,
                        email = email,
                        password = password,
                        passwordVisible = true,
                        isLoading = false,
                        authError = null,
                        metrics = LargeAuthFormMetrics,
                        scale = 1f,
                        headingStyle = MaterialTheme.typography.headlineSmall,
                        subtitleStyle = MaterialTheme.typography.bodyMedium,
                        onEmailChange = { email = it; latestEmail = it },
                        onPasswordChange = { password = it; latestPassword = it },
                        onPasswordVisibilityToggle = {},
                        onSubmit = {},
                        onToggleAuthMode = {},
                        onReturnToPaywall = {},
                        onEmailBoundsChange = {},
                        onPasswordBoundsChange = {},
                        referralCode = referral,
                        onReferralCodeChange = { referral = it; latestReferral = it },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Seu Gmail (@gmail.com) para o Teste Grátis")
            .performClick()
            .performTextInput("usuario@gmail.com")
        composeRule.onNodeWithText("Password")
            .performClick()
            .performTextInput("minhasenha123")
        composeRule.onNodeWithText("Código de indicação (opcional • 50% OFF)")
            .performClick()
            .performTextInput("cine-7k4m9")

        assertEquals("usuario@gmail.com", latestEmail)
        assertEquals("minhasenha123", latestPassword)
        assertEquals("cine-7k4m9", latestReferral)
    }

    @Test
    fun animatedSignInCard_allowsEditingEmailInExistingLoginModeEvenWithLockedTrialEmail() {
        var latestEmail = "trial@gmail.com"

        composeRule.setContent {
            MaterialTheme {
                var email by remember { mutableStateOf("") }
                AnimatedLoginAtmosphere(modifier = Modifier.size(440.dp, 880.dp)) {
                    AnimatedSignInCard(
                        priceLabel = "R$ 100,00",
                        verifiedPaidEmail = null,
                        lockedTrialEmail = "trial@gmail.com",
                        isSignUp = false,
                        isTrialSignUp = false,
                        email = email,
                        password = "",
                        passwordVisible = false,
                        isLoading = false,
                        authError = null,
                        metrics = LargeAuthFormMetrics,
                        scale = 1f,
                        headingStyle = MaterialTheme.typography.headlineSmall,
                        subtitleStyle = MaterialTheme.typography.bodyMedium,
                        onEmailChange = { email = it; latestEmail = it },
                        onPasswordChange = {},
                        onPasswordVisibilityToggle = {},
                        onSubmit = {},
                        onToggleAuthMode = {},
                        onReturnToPaywall = {},
                        onEmailBoundsChange = {},
                        onPasswordBoundsChange = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Email", ignoreCase = true)
            .performClick()
            .performTextInput("pagante@gmail.com")

        assertEquals("pagante@gmail.com", latestEmail)
    }

    @Test
    fun paywallPreCheckoutSection_allowsTypingReferralCodeWithoutDroppingFocus() {
        var latestCode = ""
        var applyCount = 0

        composeRule.setContent {
            MaterialTheme {
                var code by remember { mutableStateOf("") }
                Box(modifier = Modifier.size(440.dp, 920.dp)) {
                    AppPaywallPreCheckoutSection(
                        metrics = LargeAuthFormMetrics,
                        scale = 1f,
                        primaryHeight = 52.dp,
                        priceLabel = "R$ 100,00",
                        anchorPriceLabel = "R$ 100,00",
                        discountedPriceLabel = "R$ 50,00",
                        hasReferralDiscount = false,
                        referralCode = code,
                        isWaitingPayment = false,
                        confirmedPaidEmail = null,
                        manualCheckEmail = "",
                        showManualEmailFallback = false,
                        isConfirmingPayment = false,
                        authError = null,
                        onGoToCheckout = {},
                        onManualCheckEmailChange = {},
                        onProceedPaid = {},
                        onOpenExistingAccountLogin = {},
                        onReferralCodeChange = { code = it; latestCode = it },
                        onValidateReferralCode = { applyCount++ },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Ex: CINE-7K4M9")
            .performClick()
            .performTextInput("CINE-99AB1")
        composeRule.onNodeWithText("Aplicar").performClick()

        assertEquals("CINE-99AB1", latestCode)
        assertEquals(1, applyCount)
    }

    @Test
    fun glassRibbonsBackground_rendersWithoutCrashAcrossApiLevels() {
        composeRule.setContent {
            MaterialTheme {
                GlassRibbonsBackground(modifier = Modifier.size(440.dp, 880.dp)) {
                    GlassAuthCard(modifier = Modifier.padding(20.dp)) {
                        Text(text = "Cine Ultimate Glass Ribbons")
                    }
                }
            }
        }

        composeRule.onNodeWithText("Cine Ultimate Glass Ribbons").assertIsDisplayed()
    }

    @Test
    fun glassAuthScreenSwitcher_separatesPaymentAndLoginScreens() {
        var selectedLogin = false

        composeRule.setContent {
            MaterialTheme {
                var isLogin by remember { mutableStateOf(false) }
                GlassAuthScreenSwitcher(
                    isLoginSelected = isLogin,
                    onSelectPayment = {
                        isLogin = false
                        selectedLogin = false
                    },
                    onSelectLogin = {
                        isLogin = true
                        selectedLogin = true
                    },
                )
            }
        }

        composeRule.onNodeWithText("Login").assertIsDisplayed().performClick()
        assertTrue(selectedLogin)
        composeRule.onNodeWithText("Pagamento").assertIsDisplayed().performClick()
        assertEquals(false, selectedLogin)
    }

    @Test
    fun referralHubContent_displaysCodeTutorialAndTriggersShareCopy() {
        var copiedCode = ""
        var copiedMessageFor = ""

        composeRule.setContent {
            NuvioTheme {
                ReferralHubContent(
                    session = SavedHostSession(
                        userId = "u1",
                        email = "cliente@gmail.com",
                        isTrial = true,
                        trialDaysRemaining = 29,
                        referralCode = "CINE-7K4M9",
                        referralUsesCount = 0,
                        discountPercent = 0,
                    ),
                    planInfo = CinePlanInfo(),
                    friendCodeInput = "",
                    isApplyingCode = false,
                    isRefreshing = false,
                    feedbackMessage = null,
                    feedbackIsError = false,
                    onFriendCodeChange = {},
                    onCopyCode = { copiedCode = it },
                    onCopyInviteMessage = { copiedMessageFor = it },
                    onRefreshStatus = {},
                    onApplyFriendCode = {},
                    onOpenCheckout = {},
                )
            }
        }

        composeRule.onNodeWithText("Indicar e Ganhar").assertIsDisplayed()
        composeRule.onNodeWithText("CINE-7K4M9").assertIsDisplayed()
        composeRule.onNodeWithText("Copiar").performClick()
        assertEquals("CINE-7K4M9", copiedCode)
        composeRule.onNodeWithText("Copiar Mensagem Pronta para Divulgar").performClick()
        assertEquals("CINE-7K4M9", copiedMessageFor)
    }

    @Test
    fun referralHubContent_shows50PercentRewardsAndTriggersAdultCpfVerification() {
        var openCpfCount = 0

        composeRule.setContent {
            NuvioTheme {
                ReferralHubContent(
                    session = SavedHostSession(
                        userId = "u2",
                        email = "vip@gmail.com",
                        referralCode = "CINE-VIP50",
                        discountPercent = 50,
                        vipUnlocked = true,
                        maxProfiles = 8,
                        maxScreens = 6,
                        age18Verified = false,
                    ),
                    planInfo = CinePlanInfo(),
                    friendCodeInput = "",
                    isApplyingCode = false,
                    isRefreshing = false,
                    feedbackMessage = null,
                    feedbackIsError = false,
                    onFriendCodeChange = {},
                    onCopyCode = {},
                    onCopyInviteMessage = {},
                    onRefreshStatus = {},
                    onApplyFriendCode = {},
                    onOpenCheckout = {},
                    onOpenAdultCpfVerification = { openCpfCount++ },
                )
            }
        }

        composeRule.onNodeWithText("Até 6").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Recompensas 50% OFF na Conta"))
        composeRule.onNodeWithText("Recompensas 50% OFF na Conta").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Verificar Idade (+18 com CPF)"))
        composeRule.onNodeWithText("Mais Telas Simultâneas (6 telas)").assertIsDisplayed()
        composeRule.onNodeWithText("Mais Ícones do Aplicativo (6 ícones)").assertIsDisplayed()
        composeRule.onNodeWithText("Cores, Temas VIP e Personalizações").assertIsDisplayed()
        composeRule.onNodeWithText("Verificar Idade (+18 com CPF)").assertIsDisplayed().performClick()
        assertEquals(1, openCpfCount)
    }

    @Test
    fun adultCpfVerificationDialog_blocksUnderage() {
        var submittedCpf = ""

        composeRule.setContent {
            NuvioTheme {
                AdultCpfVerificationDialog(
                    isSubmitting = false,
                    errorMessage = null,
                    onDismiss = {},
                    onSubmit = { cpf, _, _, _ ->
                        submittedCpf = cpf
                    },
                )
            }
        }

        composeRule.onNodeWithText("Verificação de Idade (+18)").assertIsDisplayed()
        composeRule.onNodeWithText("Somente números (ex: 12345678900)")
            .performClick()
            .performTextInput("52998224725")
        composeRule.onNodeWithText("DD").performClick().performTextInput("15")
        composeRule.onNodeWithText("MM").performClick().performTextInput("05")
        composeRule.onNodeWithText("AAAA").performClick().performTextInput("2015")
        composeRule.onNodeWithText("Confirmar +18").performClick()

        assertEquals("", submittedCpf)
        composeRule.onNode(hasText("18 anos completos", substring = true)).assertIsDisplayed()
    }

    @Test
    fun adultCpfVerificationDialog_submitsValidAdultCpfAndBirthDate() {
        var submittedCpf = ""
        var submittedDay = 0
        var submittedMonth = 0
        var submittedYear = 0

        composeRule.setContent {
            NuvioTheme {
                AdultCpfVerificationDialog(
                    isSubmitting = false,
                    errorMessage = null,
                    onDismiss = {},
                    onSubmit = { cpf, day, month, year ->
                        submittedCpf = cpf
                        submittedDay = day
                        submittedMonth = month
                        submittedYear = year
                    },
                )
            }
        }

        composeRule.onNodeWithText("Somente números (ex: 12345678900)")
            .performClick()
            .performTextInput("52998224725")
        composeRule.onNodeWithText("DD").performClick().performTextInput("15")
        composeRule.onNodeWithText("MM").performClick().performTextInput("05")
        composeRule.onNodeWithText("AAAA").performClick().performTextInput("1995")
        composeRule.onNodeWithText("Confirmar +18").performClick()

        assertEquals("52998224725", submittedCpf)
        assertEquals(15, submittedDay)
        assertEquals(5, submittedMonth)
        assertEquals(1995, submittedYear)
    }

    @Test
    fun appearanceThemePicker_locksVipThemesUntil50PercentUnlocked() {
        var selectedTheme: AppTheme? = null

        composeRule.setContent {
            NuvioTheme {
                AppearanceThemePicker(
                    isTablet = false,
                    selectedTheme = AppTheme.CRIMSON,
                    onThemeSelected = { selectedTheme = it },
                    vipUnlockedOverride = false,
                )
            }
        }

        composeRule.onAllNodesWithText("• VIP", substring = true)[0].performClick()
        assertEquals(null, selectedTheme)
        composeRule.onNode(hasText("Recompensa 50% OFF", substring = true)).assertIsDisplayed()
    }

    @Test
    fun appIconPicker_locksExtraIconsUntil50PercentUnlocked() {
        var pickedIcon: AppIconOption? = null

        composeRule.setContent {
            NuvioTheme {
                AppIconPicker(
                    isTablet = true,
                    state = AppIconSettingsState(selected = AppIconOption.ORIGINAL),
                    vipUnlocked = false,
                    onSelected = { pickedIcon = it },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNode(hasText("Os 5 ícones extras são uma recompensa automática de 50% OFF", substring = true))
            .assertIsDisplayed()
        composeRule.onAllNodesWithText("• VIP", substring = true)[0].performClick()
        assertEquals(null, pickedIcon)
    }

    @Test
    fun cine3dNavButton_onlyAppearsFor50PercentCodeUsersAndOpensMediaFireLink() {
        val standardSession = SavedHostSession(
            userId = "u_std",
            email = "normal@gmail.com",
            discountPercent = 0,
            vipUnlocked = false,
            referredByCode = null,
        )
        val referralSession = SavedHostSession(
            userId = "u_vip",
            email = "indicado@gmail.com",
            discountPercent = 50,
            vipUnlocked = true,
            referredByCode = "CINE-7K4M9",
        )

        assertEquals(false, (null as SavedHostSession?).hasCine3dNavUnlock())
        assertEquals(false, standardSession.hasCine3dNavUnlock())
        assertTrue(referralSession.hasCine3dNavUnlock())
        assertEquals(
            "https://www.mediafire.com/file/7kytkchsxikoydz/Cine-Ultimate-3D.apk/file",
            CINE_3D_APK_URL,
        )

        val standardItems = buildMainFloatingNavigationItems(
            selectedTab = AppScreenTab.Home,
            showCine3dButton = standardSession.hasCine3dNavUnlock(),
            homeLabel = "Início",
            searchLabel = "Busca",
            libraryLabel = "Biblioteca",
            profileLabel = "Perfil",
            onTabSelected = {},
            onOpenCine3d = {},
            profileContent = {},
        )
        assertEquals(5, standardItems.size)
        assertTrue(standardItems.none { it.label == "Cine 3D" })

        var openedUrl: String? = null
        val vipItems = buildMainFloatingNavigationItems(
            selectedTab = AppScreenTab.Home,
            showCine3dButton = referralSession.hasCine3dNavUnlock(),
            homeLabel = "Início",
            searchLabel = "Busca",
            libraryLabel = "Biblioteca",
            profileLabel = "Perfil",
            onTabSelected = {},
            onOpenCine3d = { openedUrl = CINE_3D_APK_URL },
            profileContent = {},
        )
        assertEquals(6, vipItems.size)
        assertTrue(vipItems.any { it.label == "Cine 3D" && it.isActionOnly })

        composeRule.setContent {
            NuvioTheme {
                FloatingNavigationBar(items = vipItems)
            }
        }
        composeRule.onNodeWithContentDescription("Cine 3D").assertIsDisplayed().performClick()
        assertEquals(
            "https://www.mediafire.com/file/7kytkchsxikoydz/Cine-Ultimate-3D.apk/file",
            openedUrl,
        )
    }
}
