package com.nuvio.app.features.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.CineAuthClient
import com.nuvio.app.core.auth.CineSessionPersistence
import com.nuvio.app.core.auth.DeviceLinkAuthRepository
import com.nuvio.app.core.auth.PersistedPaymentState
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.deeplink.AppDeepLink
import com.nuvio.app.core.deeplink.AppDeepLinkRepository
import com.nuvio.app.core.network.CineBackendConfig
import com.nuvio.app.core.sync.AppForegroundMonitor
import com.nuvio.app.core.sync.AppVisibility
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.features.settings.AppBrandWordmark
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_auth_already_have_account
import nuvio.composeapp.generated.resources.compose_auth_dont_have_account
import nuvio.composeapp.generated.resources.compose_auth_or_separator
import nuvio.composeapp.generated.resources.compose_auth_sign_in
import nuvio.composeapp.generated.resources.compose_auth_sign_up
import nuvio.composeapp.generated.resources.compose_auth_store_locally
import org.jetbrains.compose.resources.stringResource

internal val AuthTextPrimary = Color(0xFFF3F6FC)
internal val AuthTextSecondary = Color(0xFF93A1B8)
internal val AuthTextMuted = Color(0xFF69768E)
internal val AuthAccentBlue = Color(0xFF2563EB)
internal val AuthAccentBlueBright = Color(0xFF3B82F6)
internal val AuthAccentBlueSoft = Color(0xFF60A5FA)
internal val AuthPrimaryButtonBackground = Color(0xFF2563EB)
internal val AuthPrimaryButtonText = Color(0xFFF8FAFC)
internal val AuthFieldBackground = Color(0xFF0D1119)
private val AuthFieldBackgroundMobile = Color(0xFF0D1119)
internal val AuthFieldBorder = Color(0xFF1F2B42)
internal val AuthDividerColor = Color(0xFF1E293B)
internal val AuthSecondaryButtonBackground = Color(0xFF101520)
internal val AuthSecondaryButtonBorder = Color(0xFF253552)

internal data class AuthFormMetrics(
    val fieldHeight: Dp,
    val fieldHorizontalPadding: Dp,
    val iconSize: Dp,
    val passwordIconSize: Dp,
    val primaryTop: Dp,
    val primaryHeight: Dp,
    val toggleTop: Dp,
    val dividerTop: Dp,
    val secondaryTop: Dp,
    val secondaryHeight: Dp,
    val fieldBackground: Color,
)

private val MobileAuthFormMetrics = AuthFormMetrics(
    fieldHeight = 56.dp,
    fieldHorizontalPadding = 16.dp,
    iconSize = 19.dp,
    passwordIconSize = 20.dp,
    primaryTop = 22.dp,
    primaryHeight = 54.dp,
    toggleTop = 18.dp,
    dividerTop = 28.dp,
    secondaryTop = 24.dp,
    secondaryHeight = 54.dp,
    fieldBackground = AuthFieldBackgroundMobile,
)

internal val LargeAuthFormMetrics = AuthFormMetrics(
    fieldHeight = 58.dp,
    fieldHorizontalPadding = 18.dp,
    iconSize = 20.dp,
    passwordIconSize = 21.dp,
    primaryTop = 24.dp,
    primaryHeight = 56.dp,
    toggleTop = 18.dp,
    dividerTop = 30.dp,
    secondaryTop = 26.dp,
    secondaryHeight = 56.dp,
    fieldBackground = AuthFieldBackground,
)

private fun largeAuthScale(screenWidth: Dp): Float =
    (screenWidth.value / 1194f).coerceIn(1f, 1.32f)

private fun largeAuthFormMetrics(scale: Float): AuthFormMetrics = LargeAuthFormMetrics.copy(
    fieldHeight = 58.dp * scale,
    fieldHorizontalPadding = 18.dp * scale,
    iconSize = 20.dp * scale,
    passwordIconSize = 21.dp * scale,
    primaryTop = 24.dp * scale,
    primaryHeight = 56.dp * scale,
    toggleTop = 18.dp * scale,
    dividerTop = 30.dp * scale,
    secondaryTop = 26.dp * scale,
    secondaryHeight = 56.dp * scale,
)

@OptIn(ExperimentalUuidApi::class)
@Composable
fun AuthScreen(
    modifier: Modifier = Modifier,
) {
    val authError by AuthRepository.error.collectAsStateWithLifecycle()
    val deviceTrialLock by AuthRepository.deviceTrialLock.collectAsStateWithLifecycle()
    val deviceLinkAuthState by DeviceLinkAuthRepository.state.collectAsStateWithLifecycle()
    val serverConnectionState by ServerConnectionController.state.collectAsStateWithLifecycle()
    val pendingDeepLink by AppDeepLinkRepository.pendingDeepLink.collectAsStateWithLifecycle()
    val appVisibility by AppForegroundMonitor.events().collectAsStateWithLifecycle(initialValue = AppVisibility.Foreground)
    val planInfo by CineAuthClient.planInfo.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val uriHandler = LocalUriHandler.current
    val initialPaymentState = remember { CineSessionPersistence.loadPaymentState() }
    val initialTrialLock = remember { AuthRepository.refreshDeviceTrialLock() }

    val deviceTrialEmail = deviceTrialLock?.boundTrialEmail
        ?.takeIf { it.isNotBlank() }
        ?: initialTrialLock?.boundTrialEmail?.takeIf { it.isNotBlank() }
    val lockedTrialEmail = deviceTrialLock?.boundTrialEmail
        ?.takeIf { it.isNotBlank() && !deviceTrialLock!!.isPaidUpgraded }
        ?: initialTrialLock?.boundTrialEmail?.takeIf { it.isNotBlank() && !initialTrialLock.isPaidUpgraded }
    val isTrialExpired = (deviceTrialLock?.isTrialExpired == true && !deviceTrialLock!!.isPaidUpgraded) ||
        (initialTrialLock?.isTrialExpired == true && !initialTrialLock.isPaidUpgraded)

    var showLoginScreen by rememberSaveable {
        mutableStateOf(!initialPaymentState?.verifiedPaidEmail.isNullOrBlank())
    }
    var isTrialFlow by rememberSaveable { mutableStateOf(false) }
    var verifiedPaidEmail by rememberSaveable { mutableStateOf(initialPaymentState?.verifiedPaidEmail) }
    var activeCheckoutSessionId by rememberSaveable {
        mutableStateOf(
            initialPaymentState?.pendingCheckoutSessionId
                ?: initialPaymentState?.confirmedPaidEmail?.let { "chk_restored" },
        )
    }
    var confirmedPaidEmail by rememberSaveable { mutableStateOf(initialPaymentState?.confirmedPaidEmail) }
    var confirmedPaidHasAccount by rememberSaveable {
        mutableStateOf(initialPaymentState?.confirmedPaidHasAccount ?: false)
    }
    var confirmedPaymentId by rememberSaveable { mutableStateOf(initialPaymentState?.confirmedPaymentId) }
    var manualCheckEmail by rememberSaveable {
        mutableStateOf(initialPaymentState?.confirmedPaidEmail ?: lockedTrialEmail.orEmpty())
    }
    var showManualEmailFallback by rememberSaveable { mutableStateOf(false) }
    var isConfirmingPayment by rememberSaveable { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    var referralCodeInput by rememberSaveable { mutableStateOf(initialPaymentState?.pendingReferralCode.orEmpty()) }
    var appliedReferralCode by rememberSaveable {
        mutableStateOf<String?>(initialPaymentState?.pendingReferralCode?.takeIf { it.isNotBlank() })
    }
    var appliedReferralInfo by rememberSaveable { mutableStateOf<String?>(null) }
    var referralError by rememberSaveable { mutableStateOf<String?>(null) }
    var isValidatingReferral by rememberSaveable { mutableStateOf(false) }

    val serverHasDiscount = (deviceTrialLock?.discountPercent ?: initialTrialLock?.discountPercent ?: 0) >= 50
    val hasReferralDiscount = serverHasDiscount || appliedReferralCode != null
    val effectivePriceLabel = when {
        serverHasDiscount -> deviceTrialLock?.formattedEffectiveAmount
            ?: initialTrialLock?.formattedEffectiveAmount
            ?: planInfo.formattedDiscountedPrice
        appliedReferralCode != null -> planInfo.formattedDiscountedPrice
        else -> planInfo.formattedPrice
    }

    val authViewPriceLabel = effectivePriceLabel
    val priceLabel = effectivePriceLabel
    var isSignUp by rememberSaveable {
        mutableStateOf(
            if (!initialPaymentState?.verifiedPaidEmail.isNullOrBlank()) {
                initialPaymentState?.isSignUpMode ?: true
            } else {
                true
            },
        )
    }
    var email by rememberSaveable {
        mutableStateOf(initialPaymentState?.verifiedPaidEmail ?: lockedTrialEmail.orEmpty())
    }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var isLoading by rememberSaveable { mutableStateOf(false) }
    var emailFieldBounds by remember { mutableStateOf<Rect?>(null) }
    var passwordFieldBounds by remember { mutableStateOf<Rect?>(null) }
    var showServerSheet by rememberSaveable { mutableStateOf(false) }
    var showOfficialServerDialog by rememberSaveable { mutableStateOf(false) }

    val effectiveError = localError ?: authError

    fun syncPersistedPaymentState(
        pendingSessionId: String? = activeCheckoutSessionId?.takeUnless { it == "chk_restored" || it == "chk_deeplink" },
        paidEmail: String? = confirmedPaidEmail,
        hasAccount: Boolean = confirmedPaidHasAccount,
        paymentId: String? = confirmedPaymentId,
        verifiedEmail: String? = verifiedPaidEmail,
        signUpMode: Boolean = isSignUp,
        pendingCode: String? = appliedReferralCode,
    ) {
        CineSessionPersistence.savePaymentState(
            PersistedPaymentState(
                pendingCheckoutSessionId = pendingSessionId,
                confirmedPaidEmail = paidEmail,
                confirmedPaidHasAccount = hasAccount,
                confirmedPaymentId = paymentId,
                verifiedPaidEmail = verifiedEmail,
                isSignUpMode = signUpMode,
                pendingReferralCode = pendingCode,
            ),
        )
    }

    fun unlockWithConfirmedPayment(approvedEmail: String, hasExistingAccount: Boolean) {
        val cleanEmail = approvedEmail.trim().lowercase()
        val nextSignUpMode = !hasExistingAccount
        email = cleanEmail
        verifiedPaidEmail = cleanEmail
        isSignUp = nextSignUpMode
        activeCheckoutSessionId = null
        confirmedPaidEmail = cleanEmail
        confirmedPaidHasAccount = hasExistingAccount
        showManualEmailFallback = false
        isConfirmingPayment = false
        localError = null
        AuthRepository.clearError()
        showLoginScreen = true
        syncPersistedPaymentState(
            pendingSessionId = null,
            paidEmail = cleanEmail,
            hasAccount = hasExistingAccount,
            paymentId = confirmedPaymentId,
            verifiedEmail = cleanEmail,
            signUpMode = nextSignUpMode,
        )
    }

    LaunchedEffect(lockedTrialEmail) {
        if (!lockedTrialEmail.isNullOrBlank()) {
            if (manualCheckEmail.isBlank()) {
                manualCheckEmail = lockedTrialEmail
            }
            if (verifiedPaidEmail == null && email.isBlank()) {
                email = lockedTrialEmail
            }
        }
    }

    LaunchedEffect(appVisibility) {
        if (appVisibility == AppVisibility.Foreground) {
            CineAuthClient.refreshPlanInfo()
            AuthRepository.syncDeviceTrialFromServer()
        }
    }

    LaunchedEffect(pendingDeepLink) {
        val deepLink = pendingDeepLink
        if (deepLink is AppDeepLink.PaymentApproved) {
            val paidEmail = deepLink.email.trim().lowercase()
            AppDeepLinkRepository.markConsumed(deepLink)
            if (paidEmail.isNotBlank()) {
                if (verifiedPaidEmail == paidEmail && showLoginScreen) {
                    activeCheckoutSessionId = null
                    return@LaunchedEffect
                }
                isConfirmingPayment = true
                localError = null
                AuthRepository.clearError()
                val check = CineAuthClient.checkEmail(paidEmail, deepLink.paymentId)
                isConfirmingPayment = false
                if (check.isSuccess) {
                    val info = check.getOrThrow()
                    if (info.entitlementActive) {
                        confirmedPaidEmail = info.email
                        confirmedPaidHasAccount = info.hasAccount
                        confirmedPaymentId = deepLink.paymentId
                        if (activeCheckoutSessionId == null) {
                            activeCheckoutSessionId = "chk_deeplink"
                        }
                        if (manualCheckEmail.isBlank()) {
                            manualCheckEmail = info.email
                        }
                        syncPersistedPaymentState(
                            paidEmail = info.email,
                            hasAccount = info.hasAccount,
                            paymentId = deepLink.paymentId,
                        )
                    } else {
                        localError = "Acesso negado: O Gmail $paidEmail ainda não possui pagamento PIX de ${CineAuthClient.currentFormattedPrice()} aprovado."
                        showLoginScreen = false
                    }
                } else {
                    localError = check.exceptionOrNull()?.message
                        ?: "Não foi possível confirmar o pagamento do Gmail $paidEmail."
                }
            }
        }
    }

    LaunchedEffect(activeCheckoutSessionId, showLoginScreen, confirmedPaidEmail, appVisibility) {
        val sessionId = activeCheckoutSessionId ?: return@LaunchedEffect
        if (
            showLoginScreen ||
            confirmedPaidEmail != null ||
            sessionId == "chk_deeplink" ||
            sessionId == "chk_restored"
        ) {
            return@LaunchedEffect
        }

        repeat(600) { attempt ->
            if (attempt > 0) {
                val intervalMs = when {
                    appVisibility != AppVisibility.Foreground -> 2_500L
                    attempt < 45 -> 700L
                    else -> 1_200L
                }
                delay(intervalMs)
            }
            val statusResult = CineAuthClient.checkSessionStatus(sessionId)
            val status = statusResult.getOrNull() ?: return@repeat
            if (status.endpointUnavailable) {
                showManualEmailFallback = true
                return@LaunchedEffect
            }
            if (!status.paymentId.isNullOrBlank()) {
                confirmedPaymentId = status.paymentId
            }
            if (status.approved && status.email.isNotBlank()) {
                val resolvedPaymentId = status.paymentId?.takeIf { it.isNotBlank() } ?: confirmedPaymentId
                confirmedPaidEmail = status.email
                confirmedPaidHasAccount = status.hasAccount
                confirmedPaymentId = resolvedPaymentId
                localError = null
                AuthRepository.clearError()
                syncPersistedPaymentState(
                    pendingSessionId = sessionId,
                    paidEmail = status.email,
                    hasAccount = status.hasAccount,
                    paymentId = resolvedPaymentId,
                )
                return@LaunchedEffect
            }
        }
    }

    LaunchedEffect(activeCheckoutSessionId, showLoginScreen, confirmedPaidEmail) {
        val sessionId = activeCheckoutSessionId ?: return@LaunchedEffect
        if (showLoginScreen || confirmedPaidEmail != null || showManualEmailFallback) return@LaunchedEffect
        delay(8_000L)
        if (activeCheckoutSessionId == sessionId && confirmedPaidEmail == null && !showLoginScreen) {
            showManualEmailFallback = true
        }
    }

    fun startCheckout() {
        localError = null
        AuthRepository.clearError()
        val sessionId = "chk_${Uuid.random()}"
        activeCheckoutSessionId = sessionId
        confirmedPaidEmail = null
        confirmedPaidHasAccount = false
        confirmedPaymentId = null
        verifiedPaidEmail = null
        isTrialFlow = false
        showManualEmailFallback = false
        isConfirmingPayment = false
        if (!lockedTrialEmail.isNullOrBlank()) {
            manualCheckEmail = lockedTrialEmail
        }
        syncPersistedPaymentState(
            pendingSessionId = sessionId,
            paidEmail = null,
            hasAccount = false,
            paymentId = null,
            verifiedEmail = null,
            signUpMode = true,
            pendingCode = appliedReferralCode,
        )
        val checkoutUrl = buildString {
            append("${CineBackendConfig.checkoutUrl}?session=$sessionId")
            if (!lockedTrialEmail.isNullOrBlank()) {
                append("&email=$lockedTrialEmail&lockEmail=1")
            }
            val codeParam = appliedReferralCode?.trim()?.takeIf { it.isNotBlank() }
            if (codeParam != null) {
                append("&code=$codeParam")
            }
        }
        uriHandler.openUri(checkoutUrl)
    }

    fun validateReferralFromInput() {
        val cleanCode = referralCodeInput.trim().uppercase()
        if (cleanCode.length < 4 || isValidatingReferral) {
            referralError = "Digite um código válido (ex: CINE-7K4M9)."
            appliedReferralInfo = null
            return
        }
        referralError = null
        appliedReferralInfo = null
        isValidatingReferral = true
        val targetEmail = (lockedTrialEmail ?: email).trim().lowercase().takeIf { it.contains("@") }
        scope.launch {
            if (!lockedTrialEmail.isNullOrBlank()) {
                val applyRes = CineAuthClient.applyReferralCode(cleanCode, lockedTrialEmail)
                isValidatingReferral = false
                if (applyRes.isSuccess) {
                    val ok = applyRes.getOrThrow()
                    appliedReferralCode = ok.code
                    appliedReferralInfo = "✓ 50% OFF (${ok.formattedEffectiveAmount}) + VIP ativados!"
                    referralError = null
                    AuthRepository.syncDeviceTrialFromServer()
                } else {
                    appliedReferralCode = null
                    referralError = applyRes.exceptionOrNull()?.message ?: "Código de indicação inválido."
                }
            } else {
                val valRes = CineAuthClient.validateReferralCode(cleanCode, targetEmail)
                isValidatingReferral = false
                if (valRes.isSuccess) {
                    val ok = valRes.getOrThrow()
                    appliedReferralCode = ok.referralCode
                    referralCodeInput = ok.referralCode
                    appliedReferralInfo = "✓ Código ${ok.referralCode} válido! 50% OFF (${ok.formattedEffectiveAmount}) + VIP!"
                    referralError = null
                    syncPersistedPaymentState(pendingCode = ok.referralCode)
                } else {
                    appliedReferralCode = null
                    referralError = valRes.exceptionOrNull()?.message ?: "Código de indicação inválido."
                }
            }
        }
    }

    fun startFreeTrial() {
        localError = null
        AuthRepository.clearError()
        if (isTrialExpired && !lockedTrialEmail.isNullOrBlank()) {
            localError = "Seu período de 20 dias do Teste Grátis ($lockedTrialEmail) já terminou! Realize o pagamento de $authViewPriceLabel no site usando obrigatoriamente o Gmail $lockedTrialEmail."
            return
        }
        verifiedPaidEmail = null
        isConfirmingPayment = false
        isTrialFlow = true
        if (!lockedTrialEmail.isNullOrBlank()) {
            email = lockedTrialEmail
            isSignUp = false
        } else {
            isSignUp = true
        }
        showLoginScreen = true
    }

    fun proceedIfPaymentConfirmed() {
        if (isConfirmingPayment || activeCheckoutSessionId == null) return
        localError = null
        AuthRepository.clearError()

        val alreadyConfirmedEmail = confirmedPaidEmail
        if (!alreadyConfirmedEmail.isNullOrBlank()) {
            unlockWithConfirmedPayment(alreadyConfirmedEmail, confirmedPaidHasAccount)
            return
        }

        val sessionId = activeCheckoutSessionId
        val typedEmail = manualCheckEmail.trim().lowercase()
        val hasTypedEmail = typedEmail.contains("@") && typedEmail.contains(".")
        val querySessionId = sessionId?.takeIf { it != "chk_deeplink" && it != "chk_restored" }
        isConfirmingPayment = true
        scope.launch {
            coroutineScope {
                val sessionDeferred = querySessionId?.let { id ->
                    async { CineAuthClient.checkSessionStatus(id).getOrNull() }
                }
                val emailDeferred = if (hasTypedEmail) {
                    async { CineAuthClient.checkEmail(typedEmail, confirmedPaymentId) }
                } else {
                    null
                }

                val sessionStatus = sessionDeferred?.await()
                if (sessionStatus != null) {
                    if (!sessionStatus.paymentId.isNullOrBlank()) {
                        confirmedPaymentId = sessionStatus.paymentId
                    }
                    if (sessionStatus.approved && sessionStatus.email.isNotBlank()) {
                        emailDeferred?.cancel()
                        unlockWithConfirmedPayment(sessionStatus.email, sessionStatus.hasAccount)
                        return@coroutineScope
                    }
                }

                if (emailDeferred != null) {
                    val check = emailDeferred.await()
                    isConfirmingPayment = false
                    if (check.isSuccess) {
                        val info = check.getOrThrow()
                        if (!lockedTrialEmail.isNullOrBlank() && !info.email.equals(lockedTrialEmail, ignoreCase = true)) {
                            localError = "Este aparelho utilizou o Teste Grátis com o Gmail $lockedTrialEmail. O pagamento de $priceLabel deve ser feito obrigatoriamente com $lockedTrialEmail."
                        } else if (info.entitlementActive && (info.isPaid || !info.isTrial)) {
                            unlockWithConfirmedPayment(info.email, info.hasAccount)
                        } else {
                            localError = "Pagamento PIX de ${CineAuthClient.currentFormattedPrice()} ainda não confirmado para ${info.email}. Conclua o PIX no site ou aguarde alguns segundos e tente novamente."
                        }
                    } else {
                        localError = check.exceptionOrNull()?.message
                            ?: "Não foi possível confirmar o pagamento agora. Tente novamente em instantes."
                    }
                } else {
                    isConfirmingPayment = false
                    localError = "Confirmação automática pendente. Digite o mesmo Gmail usado no PIX do site para confirmar e prosseguir."
                }
            }
        }
    }

    fun openExistingAccountLogin() {
        localError = null
        AuthRepository.clearError()
        verifiedPaidEmail = null
        isConfirmingPayment = false
        isTrialFlow = false
        isSignUp = false
        if (!lockedTrialEmail.isNullOrBlank() && email.isBlank()) {
            email = lockedTrialEmail
        }
        showLoginScreen = true
    }

    fun returnToPaywall() {
        localError = null
        AuthRepository.clearError()
        val preservedEmail = confirmedPaidEmail ?: verifiedPaidEmail
        verifiedPaidEmail = null
        confirmedPaidEmail = preservedEmail
        if (preservedEmail != null && activeCheckoutSessionId == null) {
            activeCheckoutSessionId = "chk_restored"
        }
        isConfirmingPayment = false
        isTrialFlow = false
        showLoginScreen = false
        syncPersistedPaymentState(
            paidEmail = preservedEmail,
            verifiedEmail = null,
        )
    }

    val isEmailLocked = verifiedPaidEmail != null || (isSignUp && isTrialFlow && lockedTrialEmail != null)

    fun submitAuth() {
        val cleanEmail = (if (isEmailLocked) (verifiedPaidEmail ?: lockedTrialEmail) else email).orEmpty().trim().lowercase()
        if (cleanEmail.isBlank() || password.length < 6 || isLoading) {
            if (password.length in 1..5) {
                localError = "Escolha uma senha com pelo menos 6 caracteres para sua conta Host."
            }
            return
        }
        if (isSignUp && isTrialFlow && !cleanEmail.endsWith("@gmail.com")) {
            localError = "Para ativar o Teste Grátis de 20 dias, informe obrigatoriamente um endereço @gmail.com."
            return
        }
        if (isSignUp && isTrialFlow && !lockedTrialEmail.isNullOrBlank() && !cleanEmail.equals(lockedTrialEmail, ignoreCase = true)) {
            localError = "Este dispositivo já está vinculado ao Gmail $lockedTrialEmail. Não é permitido criar outra conta de teste grátis neste aparelho."
            return
        }
        localError = null
        DeviceLinkAuthRepository.cancel()
        isLoading = true
        focusManager.clearFocus(force = true)
        scope.launch {
            if (isSignUp) {
                AuthRepository.signUpWithEmail(
                    email = cleanEmail,
                    password = password,
                    isTrial = isTrialFlow,
                    referralCode = appliedReferralCode ?: referralCodeInput.trim().uppercase().takeIf { it.isNotBlank() },
                )
            } else {
                AuthRepository.signInWithEmail(cleanEmail, password)
            }
            isLoading = false
        }
    }

    fun toggleAuthMode() {
        DeviceLinkAuthRepository.cancel()
        isSignUp = !isSignUp
        localError = null
        AuthRepository.clearError()
    }

    fun startDeviceLink() {
        if (isLoading) return
        focusManager.clearFocus(force = true)
        localError = null
        AuthRepository.clearError()
        DeviceLinkAuthRepository.start()
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LaunchedEffect(serverConnectionState.activeServer.backendUrl) {
        DeviceLinkAuthRepository.cancel()
        if (!serverConnectionState.activeServer.isCustom) {
            showOfficialServerDialog = false
        }
    }

    DisposableEffect(Unit) {
        onDispose(DeviceLinkAuthRepository::cancel)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CineBlueGlassRibbonsPalette.ground)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            },
    ) {
        GlassRibbonsBackground(
            modifier = Modifier.fillMaxSize(),
            palette = CineBlueGlassRibbonsPalette,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                val screenWidth = maxWidth
                val availableHeight = maxHeight
                val largeScreen = screenWidth >= 900.dp
                val scale = if (largeScreen) largeAuthScale(screenWidth).coerceAtMost(1.14f) else 1f
                val metrics = if (largeScreen) largeAuthFormMetrics(scale) else MobileAuthFormMetrics
                val cardMaxWidth = if (largeScreen) (440f * scale).dp else 412.dp

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = availableHeight)
                        .padding(
                            start = 16.dp,
                            top = statusBarTop + 18.dp,
                            end = 16.dp,
                            bottom = 28.dp,
                        ),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AppBrandWordmark(
                        contentDescription = null,
                        modifier = Modifier.height((30f * scale).dp),
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    GlassAuthScreenSwitcher(
                        isLoginSelected = showLoginScreen,
                        onSelectPayment = {
                            focusManager.clearFocus(force = true)
                            returnToPaywall()
                        },
                        onSelectLogin = {
                            focusManager.clearFocus(force = true)
                            openExistingAccountLogin()
                        },
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .fillMaxWidth(),
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    AnimatedContent(
                        targetState = showLoginScreen,
                        transitionSpec = {
                            if (targetState) {
                                (fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 8 })
                                    .togetherWith(fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { -it / 8 })
                            } else {
                                (fadeIn(tween(260)) + slideInHorizontally(tween(260)) { -it / 8 })
                                    .togetherWith(fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { it / 8 })
                            }
                        },
                        label = "authScreenSeparation",
                        modifier = Modifier
                            .widthIn(max = cardMaxWidth)
                            .fillMaxWidth(),
                    ) { loginVisible ->
                        if (loginVisible) {
                            AnimatedSignInCard(
                                modifier = Modifier.fillMaxWidth(),
                                priceLabel = priceLabel,
                                verifiedPaidEmail = verifiedPaidEmail,
                                isSignUp = isSignUp,
                                isTrialSignUp = isTrialFlow,
                                lockedTrialEmail = lockedTrialEmail,
                                email = email,
                                password = password,
                                passwordVisible = passwordVisible,
                                isLoading = isLoading,
                                authError = effectiveError,
                                metrics = metrics,
                                scale = scale,
                                headingStyle = MaterialTheme.typography.headlineSmall.copy(
                                    color = AuthTextPrimary,
                                    fontSize = (25f * scale).sp,
                                    lineHeight = (30f * scale).sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                subtitleStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = AuthTextSecondary,
                                    fontSize = (13.5f * scale).sp,
                                    lineHeight = (19f * scale).sp,
                                    fontWeight = FontWeight.Normal,
                                ),
                                onEmailChange = {
                                    if (!isEmailLocked) {
                                        email = it
                                    }
                                    localError = null
                                    AuthRepository.clearError()
                                },
                                onPasswordChange = {
                                    password = it
                                    localError = null
                                    AuthRepository.clearError()
                                },
                                onPasswordVisibilityToggle = { passwordVisible = !passwordVisible },
                                onSubmit = ::submitAuth,
                                onToggleAuthMode = ::toggleAuthMode,
                                onReturnToPaywall = ::returnToPaywall,
                                onEmailBoundsChange = { emailFieldBounds = it },
                                onPasswordBoundsChange = { passwordFieldBounds = it },
                                referralCode = referralCodeInput,
                                appliedReferralInfo = appliedReferralInfo,
                                referralError = referralError,
                                isValidatingReferral = isValidatingReferral,
                                onReferralCodeChange = {
                                    referralCodeInput = it
                                    appliedReferralCode = null
                                    appliedReferralInfo = null
                                    referralError = null
                                },
                                onValidateReferralCode = ::validateReferralFromInput,
                            )
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                AppPaywallPreCheckoutSection(
                                    metrics = metrics,
                                    scale = scale,
                                    primaryHeight = metrics.primaryHeight,
                                    priceLabel = priceLabel,
                                    anchorPriceLabel = planInfo.formattedPrice,
                                    discountedPriceLabel = planInfo.formattedDiscountedPrice,
                                    hasReferralDiscount = hasReferralDiscount,
                                    referralCode = referralCodeInput,
                                    appliedReferralInfo = appliedReferralInfo,
                                    referralError = referralError,
                                    isValidatingReferral = isValidatingReferral,
                                    isWaitingPayment = activeCheckoutSessionId != null && !showLoginScreen,
                                    confirmedPaidEmail = confirmedPaidEmail,
                                    manualCheckEmail = manualCheckEmail,
                                    showManualEmailFallback = showManualEmailFallback,
                                    isConfirmingPayment = isConfirmingPayment,
                                    lockedTrialEmail = lockedTrialEmail,
                                    isTrialExpired = isTrialExpired,
                                    authError = effectiveError,
                                    onGoToCheckout = ::startCheckout,
                                    onStartFreeTrial = ::startFreeTrial,
                                    onManualCheckEmailChange = {
                                        if (lockedTrialEmail == null) {
                                            manualCheckEmail = it
                                        }
                                        localError = null
                                        AuthRepository.clearError()
                                    },
                                    onProceedPaid = ::proceedIfPaymentConfirmed,
                                    onOpenExistingAccountLogin = ::openExistingAccountLogin,
                                    onReferralCodeChange = {
                                        referralCodeInput = it
                                        appliedReferralCode = null
                                        appliedReferralInfo = null
                                        referralError = null
                                    },
                                    onValidateReferralCode = ::validateReferralFromInput,
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = stringResource(Res.string.compose_auth_store_locally),
                                    modifier = Modifier.fillMaxWidth(),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = AuthTextMuted,
                                        fontSize = (12f * scale).sp,
                                        lineHeight = (17f * scale).sp,
                                    ),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (AppFeaturePolicy.customServerConnectionsEnabled) {
            ServerConnectionMenu(
                activeServer = serverConnectionState.activeServer,
                onUseOfficial = {
                    ServerConnectionController.resetDiscovery()
                    showOfficialServerDialog = true
                },
                onConnectCustom = {
                    ServerConnectionController.resetDiscovery()
                    showServerSheet = true
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 10.dp, top = statusBarTop + 6.dp),
            )
        }
    }

    if (
        AppFeaturePolicy.customServerConnectionsEnabled &&
        showServerSheet &&
        serverConnectionState.discoveredServer == null
    ) {
        ServerConnectionSheet(
            state = serverConnectionState,
            onDiscover = ServerConnectionController::discover,
            onDismiss = {
                showServerSheet = false
                ServerConnectionController.resetDiscovery()
            },
        )
    }

    serverConnectionState.discoveredServer?.let { server ->
        if (AppFeaturePolicy.customServerConnectionsEnabled) {
            ServerTrustDialog(
                server = server,
                isSwitching = serverConnectionState.isSwitching,
                switchFailure = serverConnectionState.switchFailure,
                onConfirm = ServerConnectionController::connectDiscovered,
                onDismiss = {
                    showServerSheet = false
                    ServerConnectionController.resetDiscovery()
                },
            )
        }
    }

    if (AppFeaturePolicy.customServerConnectionsEnabled && showOfficialServerDialog) {
        OfficialServerDialog(
            isSwitching = serverConnectionState.isSwitching,
            switchFailure = serverConnectionState.switchFailure,
            onConfirm = ServerConnectionController::useOfficial,
            onDismiss = {
                showOfficialServerDialog = false
                ServerConnectionController.resetDiscovery()
            },
        )
    }
}

@Composable
internal fun AuthPrimaryButton(
    text: String,
    isLoading: Boolean,
    enabled: Boolean,
    height: Dp,
    scale: Float,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(
            1.dp,
            if (enabled) AuthAccentBlueSoft.copy(alpha = 0.42f) else AuthAccentBlue.copy(alpha = 0.16f),
        ),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AuthPrimaryButtonBackground,
            contentColor = AuthPrimaryButtonText,
            disabledContainerColor = if (isLoading) {
                AuthPrimaryButtonBackground
            } else {
                AuthPrimaryButtonBackground.copy(alpha = 0.45f)
            },
            disabledContentColor = AuthPrimaryButtonText.copy(alpha = 0.55f),
        ),
    ) {
        if (isLoading) {
            NuvioLoadingIndicator(
                modifier = Modifier.size(20.dp * scale),
                color = AuthPrimaryButtonText,
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = (16f * scale).sp,
                    lineHeight = (22f * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

@Composable
internal fun AuthModeToggle(
    isSignUp: Boolean,
    scale: Float,
    onToggleAuthMode: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = isSignUp,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "authTogglePrompt",
        ) { signUp ->
            Text(
                text = if (signUp) {
                    stringResource(Res.string.compose_auth_already_have_account).trimEnd()
                } else {
                    stringResource(Res.string.compose_auth_dont_have_account).trimEnd()
                },
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = AuthTextSecondary,
                    fontSize = (13.5f * scale).sp,
                    lineHeight = (20f * scale).sp,
                    fontWeight = FontWeight.Normal,
                ),
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        AnimatedContent(
            targetState = isSignUp,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "authToggleAction",
        ) { signUp ->
            Text(
                text = if (signUp) stringResource(Res.string.compose_auth_sign_in)
                else stringResource(Res.string.compose_auth_sign_up),
                modifier = Modifier.clickable(onClick = onToggleAuthMode),
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = AuthAccentBlueSoft,
                    fontSize = (13.5f * scale).sp,
                    lineHeight = (20f * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

@Composable
internal fun AuthDivider(scale: Float) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.13f)),
        )
        Text(
            text = stringResource(Res.string.compose_auth_or_separator).trim().uppercase(),
            modifier = Modifier.padding(horizontal = 14.dp),
            style = MaterialTheme.typography.labelSmall.copy(
                color = AuthTextMuted,
                fontSize = (11f * scale).sp,
                lineHeight = (16f * scale).sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.13f)),
        )
    }
}

@Composable
internal fun AuthSecondaryButton(
    text: String,
    enabled: Boolean,
    height: Dp,
    scale: Float,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = GlassPillSurface,
            contentColor = AuthTextPrimary,
            disabledContainerColor = GlassPillSurface.copy(alpha = 0.45f),
            disabledContentColor = AuthTextPrimary.copy(alpha = 0.55f),
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = (15f * scale).sp,
                lineHeight = (21f * scale).sp,
                fontWeight = FontWeight.Medium,
            ),
            textAlign = TextAlign.Center,
        )
    }
}

internal fun LayoutCoordinates.boundsInRoot(): Rect {
    val position = positionInRoot()
    return Rect(
        left = position.x,
        top = position.y,
        right = position.x + size.width,
        bottom = position.y + size.height,
    )
}
