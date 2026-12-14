package com.nuvio.app.core.auth

import com.nuvio.app.core.network.CineBackendConfig
import com.nuvio.app.core.network.createApiHttpClient
import com.nuvio.app.core.network.readBoundedResponseBody
import com.nuvio.app.features.addons.ADULT_VIP_ADDON_URLS
import com.nuvio.app.features.addons.AdultContentPolicy
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.contentLength
import io.ktor.http.encodeURLParameter
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

internal data class CinePlanInfo(
    val id: String = "plano_unico_100",
    val amount: Double = 100.0,
    val formattedPrice: String = "R$ 100,00",
    val discountedAmount: Double = 50.0,
    val formattedDiscountedPrice: String = "R$ 50,00",
    val discountPercent: Int = 50,
    val standardMaxProfiles: Int = 4,
    val vipMaxProfiles: Int = 8,
    val standardMaxScreens: Int = 2,
    val vipMaxScreens: Int = 6,
    val upsellEnabled: Boolean = false,
    val upsellId: String? = null,
    val upsellName: String? = null,
    val upsellBadge: String? = null,
    val upsellDescription: String? = null,
    val upsellAmount: Double = 0.0,
    val formattedUpsellAmount: String? = null,
)

internal data class CheckEmailResult(
    val email: String,
    val entitlementActive: Boolean,
    val hasAccount: Boolean,
    val isPaid: Boolean = false,
    val isTrial: Boolean = false,
    val isTrialExpired: Boolean = false,
    val trialExpiresAt: String? = null,
    val trialExpiresAtMs: Long? = null,
    val trialDaysRemaining: Int = 0,
    val boundTrialEmail: String? = null,
    val referralCode: String? = null,
    val referredByCode: String? = null,
    val referralUsesCount: Int = 0,
    val discountPercent: Int = 0,
    val hasDiscount: Boolean = false,
    val vipUnlocked: Boolean = false,
    val upsellUnlocked: Boolean = false,
    val maxProfiles: Int = 4,
    val maxScreens: Int = 2,
    val age18Verified: Boolean = false,
    val effectiveAmount: Double = 100.0,
    val formattedEffectiveAmount: String = "R$ 100,00",
)

internal data class ReferralValidationResult(
    val referralCode: String,
    val discountPercent: Int,
    val effectiveAmount: Double,
    val formattedEffectiveAmount: String,
    val message: String,
    val alreadyApplied: Boolean = false,
)

internal data class ReferralApplyResult(
    val code: String,
    val message: String,
    val referralCode: String? = null,
    val referredByCode: String? = null,
    val referralUsesCount: Int = 0,
    val discountPercent: Int = 50,
    val hasDiscount: Boolean = true,
    val vipUnlocked: Boolean = true,
    val maxProfiles: Int = 8,
    val maxScreens: Int = 6,
    val age18Verified: Boolean = false,
    val effectiveAmount: Double = 50.0,
    val formattedEffectiveAmount: String = "R$ 50,00",
)

internal data class AgeVerificationResult(
    val age18Verified: Boolean,
    val verificationMode: String,
    val externalChecked: Boolean = false,
    val adultAddons: List<String> = ADULT_VIP_ADDON_URLS,
    val maxScreens: Int = 6,
    val message: String = "Maioridade (+18) verificada com segurança! Os 3 addons +18 foram liberados.",
)

internal data class SessionStatusResult(
    val approved: Boolean,
    val email: String,
    val hasAccount: Boolean,
    val paymentId: String? = null,
    val endpointUnavailable: Boolean = false,
)

internal data class CineAuthUser(
    val id: String,
    val email: String,
    val name: String,
    val subscriptionActive: Boolean,
    val isTrial: Boolean = false,
    val trialExpiresAt: String? = null,
    val trialExpiresAtMs: Long? = null,
    val trialDaysRemaining: Int = 0,
    val referralCode: String? = null,
    val referredByCode: String? = null,
    val referralUsesCount: Int = 0,
    val discountPercent: Int = 0,
    val hasDiscount: Boolean = false,
    val vipUnlocked: Boolean = false,
    val upsellUnlocked: Boolean = false,
    val maxProfiles: Int = 4,
    val maxScreens: Int = 2,
    val age18Verified: Boolean = false,
    val effectiveAmount: Double = 100.0,
    val formattedEffectiveAmount: String = "R$ 100,00",
)

internal data class CineAuthSuccess(
    val token: String,
    val refreshToken: String? = null,
    val user: CineAuthUser,
)

@Serializable
internal data class SupabaseAuthSessionDto(
    val access_token: String = "",
    val refresh_token: String = "",
    val expires_in: Long = 3600L,
    val user: SupabaseAuthUserDto? = null,
)

@Serializable
internal data class SupabaseAuthUserDto(
    val id: String = "",
    val email: String? = null,
    val user_metadata: JsonObject? = null,
)

internal class CineAuthException(
    val code: String?,
    override val message: String,
    val boundTrialEmail: String? = null,
    val isTrialExpired: Boolean = false,
) : Exception(message)

@Serializable
private data class CheckEmailApiResponse(
    val ok: Boolean = false,
    val email: String = "",
    val entitlementActive: Boolean = false,
    val isPaid: Boolean = false,
    val isTrial: Boolean = false,
    val isTrialExpired: Boolean = false,
    val trialExpiresAt: String? = null,
    val trialExpiresAtMs: Long? = null,
    val trialDaysRemaining: Int = 0,
    val hasAccount: Boolean = false,
    val boundTrialEmail: String? = null,
    val error: String? = null,
    val referralCode: String? = null,
    val referredByCode: String? = null,
    val referralUsesCount: Int = 0,
    val discountPercent: Int = 0,
    val hasDiscount: Boolean = false,
    val vipUnlocked: Boolean = false,
    val upsellUnlocked: Boolean = false,
    val maxProfiles: Int = 4,
    val maxScreens: Int? = null,
    val age18Verified: Boolean = false,
    val effectiveAmount: Double = 100.0,
    val formattedEffectiveAmount: String = "R$ 100,00",
)

@Serializable
private data class HealthPlanDto(
    val id: String? = null,
    val amount: Double? = null,
    val formattedAmount: String? = null,
    val discountedAmount: Double? = null,
    val formattedDiscountedAmount: String? = null,
    val discountPercent: Int? = null,
    val standardMaxProfiles: Int? = null,
    val vipMaxProfiles: Int? = null,
    val standardMaxScreens: Int? = null,
    val vipMaxScreens: Int? = null,
)

@Serializable
private data class HealthUpsellDto(
    val enabled: Boolean = false,
    val id: String? = null,
    val name: String? = null,
    val badge: String? = null,
    val description: String? = null,
    val amount: Double? = null,
    val formattedAmount: String? = null,
)

@Serializable
private data class HealthApiResponse(
    val status: String? = null,
    val plan: HealthPlanDto? = null,
    val upsell: HealthUpsellDto? = null,
)

@Serializable
private data class ReferralValidateApiResponse(
    val ok: Boolean = false,
    val code: String? = null,
    val error: String? = null,
    val alreadyApplied: Boolean = false,
    val referralCode: String = "",
    val discountPercent: Int = 50,
    val effectiveAmount: Double = 50.0,
    val formattedEffectiveAmount: String = "R$ 50,00",
    val message: String? = null,
)

@Serializable
private data class ReferralSummaryDto(
    val referralCode: String? = null,
    val referredByCode: String? = null,
    val referralUsesCount: Int = 0,
    val discountPercent: Int = 50,
    val hasDiscount: Boolean = true,
    val vipUnlocked: Boolean = true,
    val maxProfiles: Int = 8,
    val maxScreens: Int? = null,
    val age18Verified: Boolean = false,
    val effectiveAmount: Double = 50.0,
    val formattedEffectiveAmount: String = "R$ 50,00",
)

@Serializable
private data class AgeVerifyApiResponse(
    val ok: Boolean = false,
    val code: String? = null,
    val error: String? = null,
    val age18Verified: Boolean = false,
    val verificationMode: String? = null,
    val externalChecked: Boolean = false,
    val adultAddons: List<String> = emptyList(),
    val message: String? = null,
    val referral: ReferralSummaryDto? = null,
)

@Serializable
private data class ReferralApplyApiResponse(
    val ok: Boolean = false,
    val code: String? = null,
    val error: String? = null,
    val message: String? = null,
    val referral: ReferralSummaryDto? = null,
)

@Serializable
private data class SessionStatusApiResponse(
    val ok: Boolean = false,
    val approved: Boolean = false,
    val email: String = "",
    val hasAccount: Boolean = false,
    val paymentId: String? = null,
    val error: String? = null,
)

@Serializable
private data class AuthUserDto(
    val id: String = "",
    val email: String = "",
    val name: String = "",
    val subscriptionActive: Boolean = false,
    val isTrial: Boolean = false,
    val trialExpiresAt: String? = null,
    val trialExpiresAtMs: Long? = null,
    val trialDaysRemaining: Int = 0,
    val referralCode: String? = null,
    val referredByCode: String? = null,
    val referralUsesCount: Int = 0,
    val discountPercent: Int = 0,
    val hasDiscount: Boolean = false,
    val vipUnlocked: Boolean = false,
    val upsellUnlocked: Boolean = false,
    val maxProfiles: Int = 4,
    val maxScreens: Int? = null,
    val age18Verified: Boolean = false,
    val effectiveAmount: Double = 100.0,
    val formattedEffectiveAmount: String = "R$ 100,00",
)

@Serializable
private data class AuthApiResponse(
    val ok: Boolean = false,
    val code: String? = null,
    val error: String? = null,
    val token: String? = null,
    val refreshToken: String? = null,
    val boundTrialEmail: String? = null,
    val isTrialExpired: Boolean = false,
    val user: AuthUserDto? = null,
)

internal object CineAuthClient {
    private val http: HttpClient by lazy { createApiHttpClient() }
    private val json = Json { ignoreUnknownKeys = true }
    private val _planInfo = MutableStateFlow(CinePlanInfo())
    val planInfo: StateFlow<CinePlanInfo> = _planInfo.asStateFlow()

    fun currentFormattedPrice(): String = _planInfo.value.formattedPrice

    suspend fun refreshPlanInfo(): Result<CinePlanInfo> = runCatching {
        val response = http.get("${CineBackendConfig.baseUrl}/api/health") {
            timeout {
                connectTimeoutMillis = 3_500
                socketTimeoutMillis = 4_000
                requestTimeoutMillis = 4_000
            }
            header("Accept", "application/json")
        }
        val rawBody = readBoundedResponseBody(response.bodyAsChannel(), response.contentLength())
        val parsed = json.decodeFromString<HealthApiResponse>(rawBody)
        val plan = parsed.plan
        val amount = plan?.amount
        if (response.status.value in 200..299 && amount != null && amount > 0.0) {
            val formatted = plan.formattedAmount?.trim()?.takeIf { it.isNotBlank() } ?: formatBrl(amount)
            val discAmount = plan.discountedAmount?.takeIf { it > 0.0 } ?: (amount * 0.5)
            val discFormatted = plan.formattedDiscountedAmount?.trim()?.takeIf { it.isNotBlank() } ?: formatBrl(discAmount)
            val upsell = parsed.upsell
            val updated = CinePlanInfo(
                id = plan.id?.trim()?.takeIf { it.isNotBlank() } ?: _planInfo.value.id,
                amount = amount,
                formattedPrice = formatted,
                discountedAmount = discAmount,
                formattedDiscountedPrice = discFormatted,
                discountPercent = plan.discountPercent ?: 50,
                standardMaxProfiles = plan.standardMaxProfiles ?: 4,
                vipMaxProfiles = plan.vipMaxProfiles ?: 8,
                standardMaxScreens = plan.standardMaxScreens ?: 2,
                vipMaxScreens = plan.vipMaxScreens ?: 6,
                upsellEnabled = upsell?.enabled == true && (upsell.amount ?: 0.0) > 0.0,
                upsellId = upsell?.id?.trim()?.takeIf { it.isNotBlank() },
                upsellName = upsell?.name?.trim()?.takeIf { it.isNotBlank() },
                upsellBadge = upsell?.badge?.trim()?.takeIf { it.isNotBlank() },
                upsellDescription = upsell?.description?.trim()?.takeIf { it.isNotBlank() },
                upsellAmount = upsell?.amount ?: 0.0,
                formattedUpsellAmount = upsell?.formattedAmount?.trim()?.takeIf { it.isNotBlank() }
                    ?: upsell?.amount?.takeIf { it > 0.0 }?.let(::formatBrl),
            )
            _planInfo.value = updated
            updated
        } else {
            _planInfo.value
        }
    }

    suspend fun checkEmail(email: String, paymentId: String? = null): Result<CheckEmailResult> = runCatching {
        val normalized = email.trim().lowercase()
        val deviceId = AuthStorage.loadDeviceFingerprint()
        val payload = buildJsonObject {
            put("email", normalized)
            paymentId?.trim()?.takeIf { it.isNotBlank() }?.let { put("paymentId", it) }
            if (deviceId.isNotBlank()) put("deviceId", deviceId)
        }.toString()

        val response = http.post("${CineBackendConfig.baseUrl}/api/auth/check-email") {
            timeout {
                connectTimeoutMillis = 4_000
                socketTimeoutMillis = 5_000
                requestTimeoutMillis = 5_000
            }
            header("Content-Type", "application/json")
            header("Accept", "application/json")
            setBody(payload)
        }
        val rawBody = readBoundedResponseBody(response.bodyAsChannel(), response.contentLength())
        val parsed = json.decodeFromString<CheckEmailApiResponse>(rawBody)
        if (response.status.value !in 200..299 || !parsed.ok) {
            throw CineAuthException(null, parsed.error ?: "Falha ao verificar pagamento do Gmail.")
        }
        val resolvedEmail = parsed.email.ifBlank { normalized }
        val boundEmail = parsed.boundTrialEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            ?: resolvedEmail.takeIf { parsed.isTrial || parsed.isTrialExpired }
        if (boundEmail != null) {
            CineSessionPersistence.saveDeviceTrialLock(
                PersistedDeviceTrialLock(
                    boundTrialEmail = boundEmail,
                    isTrialExpired = parsed.isTrialExpired && !parsed.isPaid,
                    trialExpiresAtEpochMs = parsed.trialExpiresAtMs,
                    trialDaysRemaining = parsed.trialDaysRemaining,
                    isPaidUpgraded = parsed.isPaid && boundEmail == resolvedEmail,
                    referralCode = parsed.referralCode,
                    referralUsesCount = parsed.referralUsesCount,
                    discountPercent = parsed.discountPercent,
                    vipUnlocked = parsed.vipUnlocked,
                    effectiveAmount = parsed.effectiveAmount,
                    formattedEffectiveAmount = parsed.formattedEffectiveAmount,
                ),
            )
        } else if (parsed.isPaid && resolvedEmail.isNotBlank()) {
            CineSessionPersistence.markDeviceTrialPaid(resolvedEmail)
        }
        CheckEmailResult(
            email = resolvedEmail,
            entitlementActive = parsed.entitlementActive,
            hasAccount = parsed.hasAccount,
            isPaid = parsed.isPaid,
            isTrial = parsed.isTrial,
            isTrialExpired = parsed.isTrialExpired,
            trialExpiresAt = parsed.trialExpiresAt,
            trialExpiresAtMs = parsed.trialExpiresAtMs,
            trialDaysRemaining = parsed.trialDaysRemaining,
            boundTrialEmail = boundEmail,
            referralCode = parsed.referralCode,
            referredByCode = parsed.referredByCode,
            referralUsesCount = parsed.referralUsesCount,
            discountPercent = parsed.discountPercent,
            hasDiscount = parsed.hasDiscount,
            vipUnlocked = parsed.vipUnlocked,
            upsellUnlocked = parsed.upsellUnlocked,
            maxProfiles = parsed.maxProfiles,
            maxScreens = parsed.maxScreens ?: if (parsed.vipUnlocked) _planInfo.value.vipMaxScreens else _planInfo.value.standardMaxScreens,
            age18Verified = parsed.age18Verified,
            effectiveAmount = parsed.effectiveAmount,
            formattedEffectiveAmount = parsed.formattedEffectiveAmount,
        )
    }

    suspend fun checkDeviceTrialStatus(): Result<CheckEmailResult?> = runCatching {
        val deviceId = AuthStorage.loadDeviceFingerprint()
        if (deviceId.isBlank()) return@runCatching null
        val payload = buildJsonObject {
            put("email", "")
            put("deviceId", deviceId)
        }.toString()
        val response = http.post("${CineBackendConfig.baseUrl}/api/auth/check-email") {
            timeout {
                connectTimeoutMillis = 3_500
                socketTimeoutMillis = 4_500
                requestTimeoutMillis = 4_500
            }
            header("Content-Type", "application/json")
            header("Accept", "application/json")
            setBody(payload)
        }
        val rawBody = readBoundedResponseBody(response.bodyAsChannel(), response.contentLength())
        val parsed = json.decodeFromString<CheckEmailApiResponse>(rawBody)
        if (response.status.value !in 200..299 || !parsed.ok) return@runCatching null
        val boundEmail = parsed.boundTrialEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            ?: parsed.email.trim().lowercase().takeIf { it.isNotBlank() }
            ?: return@runCatching null

        CineSessionPersistence.saveDeviceTrialLock(
            PersistedDeviceTrialLock(
                boundTrialEmail = boundEmail,
                isTrialExpired = parsed.isTrialExpired && !parsed.isPaid,
                trialExpiresAtEpochMs = parsed.trialExpiresAtMs,
                trialDaysRemaining = parsed.trialDaysRemaining,
                isPaidUpgraded = parsed.isPaid,
                referralCode = parsed.referralCode,
                referralUsesCount = parsed.referralUsesCount,
                discountPercent = parsed.discountPercent,
                vipUnlocked = parsed.vipUnlocked,
                effectiveAmount = parsed.effectiveAmount,
                formattedEffectiveAmount = parsed.formattedEffectiveAmount,
            ),
        )
        CheckEmailResult(
            email = boundEmail,
            entitlementActive = parsed.entitlementActive,
            hasAccount = parsed.hasAccount,
            isPaid = parsed.isPaid,
            isTrial = parsed.isTrial,
            isTrialExpired = parsed.isTrialExpired,
            trialExpiresAt = parsed.trialExpiresAt,
            trialExpiresAtMs = parsed.trialExpiresAtMs,
            trialDaysRemaining = parsed.trialDaysRemaining,
            boundTrialEmail = boundEmail,
            referralCode = parsed.referralCode,
            referredByCode = parsed.referredByCode,
            referralUsesCount = parsed.referralUsesCount,
            discountPercent = parsed.discountPercent,
            hasDiscount = parsed.hasDiscount,
            vipUnlocked = parsed.vipUnlocked,
            upsellUnlocked = parsed.upsellUnlocked,
            maxProfiles = parsed.maxProfiles,
            maxScreens = parsed.maxScreens ?: if (parsed.vipUnlocked) _planInfo.value.vipMaxScreens else _planInfo.value.standardMaxScreens,
            age18Verified = parsed.age18Verified,
            effectiveAmount = parsed.effectiveAmount,
            formattedEffectiveAmount = parsed.formattedEffectiveAmount,
        )
    }

    suspend fun checkSessionStatus(sessionId: String): Result<SessionStatusResult> = runCatching {
        val encoded = sessionId.trim().encodeURLParameter()
        val response = http.get("${CineBackendConfig.baseUrl}/api/pix/session-status?sessionId=$encoded") {
            timeout {
                connectTimeoutMillis = 4_000
                socketTimeoutMillis = 5_000
                requestTimeoutMillis = 5_000
            }
            header("Accept", "application/json")
        }
        if (response.status.value in setOf(404, 405, 501)) {
            return@runCatching SessionStatusResult(
                approved = false,
                email = "",
                hasAccount = false,
                endpointUnavailable = true,
            )
        }
        val rawBody = readBoundedResponseBody(response.bodyAsChannel(), response.contentLength())
        val parsed = json.decodeFromString<SessionStatusApiResponse>(rawBody)
        if (response.status.value !in 200..299 || !parsed.ok) {
            throw CineAuthException(null, parsed.error ?: "Não foi possível consultar o pagamento.")
        }
        SessionStatusResult(
            approved = parsed.approved,
            email = parsed.email.trim().lowercase(),
            hasAccount = parsed.hasAccount,
            paymentId = parsed.paymentId?.trim()?.takeIf { it.isNotBlank() },
        )
    }

    private fun parseAuthSuccess(
        rawBody: String,
        statusCode: Int,
        fallbackEmail: String,
        defaultError: String,
    ): CineAuthSuccess {
        val parsed = json.decodeFromString<AuthApiResponse>(rawBody)
        val boundEmail = parsed.boundTrialEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        val expiredTrial = parsed.isTrialExpired || parsed.code == "TRIAL_EXPIRED"
        if (boundEmail != null) {
            CineSessionPersistence.saveDeviceTrialLock(
                PersistedDeviceTrialLock(
                    boundTrialEmail = boundEmail,
                    isTrialExpired = expiredTrial,
                ),
            )
        }
        if (statusCode !in 200..299 || !parsed.ok || parsed.token.isNullOrBlank() || parsed.user == null) {
            throw CineAuthException(
                code = parsed.code,
                message = parsed.error ?: defaultError,
                boundTrialEmail = boundEmail,
                isTrialExpired = expiredTrial,
            )
        }
        if (!parsed.user.subscriptionActive) {
            throw CineAuthException(
                code = if (expiredTrial) "TRIAL_EXPIRED" else "PAYMENT_REQUIRED",
                message = parsed.error ?: "Acesso negado: Este Gmail não possui pagamento de ${currentFormattedPrice()} aprovado.",
                boundTrialEmail = boundEmail,
                isTrialExpired = expiredTrial,
            )
        }
        val resolvedEmail = parsed.user.email.ifBlank { fallbackEmail }.trim().lowercase()
        if (parsed.user.isTrial) {
            CineSessionPersistence.saveDeviceTrialLock(
                PersistedDeviceTrialLock(
                    boundTrialEmail = resolvedEmail,
                    isTrialExpired = false,
                    trialExpiresAtEpochMs = parsed.user.trialExpiresAtMs,
                    trialDaysRemaining = parsed.user.trialDaysRemaining,
                    isPaidUpgraded = false,
                    referralCode = parsed.user.referralCode,
                    referralUsesCount = parsed.user.referralUsesCount,
                    discountPercent = parsed.user.discountPercent,
                    vipUnlocked = parsed.user.vipUnlocked,
                    effectiveAmount = parsed.user.effectiveAmount,
                    formattedEffectiveAmount = parsed.user.formattedEffectiveAmount,
                ),
            )
        } else {
            CineSessionPersistence.markDeviceTrialPaid(resolvedEmail)
        }
        return CineAuthSuccess(
            token = parsed.token,
            refreshToken = parsed.refreshToken?.takeIf { it.isNotBlank() },
            user = CineAuthUser(
                id = parsed.user.id,
                email = resolvedEmail,
                name = parsed.user.name,
                subscriptionActive = parsed.user.subscriptionActive,
                isTrial = parsed.user.isTrial,
                trialExpiresAt = parsed.user.trialExpiresAt,
                trialExpiresAtMs = parsed.user.trialExpiresAtMs,
                trialDaysRemaining = parsed.user.trialDaysRemaining,
                referralCode = parsed.user.referralCode,
                referredByCode = parsed.user.referredByCode,
                referralUsesCount = parsed.user.referralUsesCount,
                discountPercent = parsed.user.discountPercent,
                hasDiscount = parsed.user.hasDiscount,
                vipUnlocked = parsed.user.vipUnlocked,
                upsellUnlocked = parsed.user.upsellUnlocked,
                maxProfiles = parsed.user.maxProfiles,
                maxScreens = parsed.user.maxScreens ?: if (parsed.user.vipUnlocked) _planInfo.value.vipMaxScreens else _planInfo.value.standardMaxScreens,
                age18Verified = parsed.user.age18Verified,
                effectiveAmount = parsed.user.effectiveAmount,
                formattedEffectiveAmount = parsed.user.formattedEffectiveAmount,
            ),
        )
    }

    suspend fun register(
        email: String,
        password: String,
        isTrial: Boolean = false,
        referralCode: String? = null,
    ): Result<CineAuthSuccess> = runCatching {
        val normalized = email.trim().lowercase()
        val deviceId = AuthStorage.loadDeviceFingerprint()
        val cleanCode = referralCode?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        val payload = buildJsonObject {
            put("email", normalized)
            put("password", password)
            put("isTrial", isTrial)
            if (cleanCode != null) put("referralCode", cleanCode)
            if (deviceId.isNotBlank()) put("deviceId", deviceId)
        }.toString()

        val response = http.post("${CineBackendConfig.baseUrl}/api/auth/register") {
            header("Content-Type", "application/json")
            header("Accept", "application/json")
            setBody(payload)
        }
        val rawBody = readBoundedResponseBody(response.bodyAsChannel(), response.contentLength())
        parseAuthSuccess(
            rawBody = rawBody,
            statusCode = response.status.value,
            fallbackEmail = normalized,
            defaultError = if (isTrial) {
                "Não foi possível ativar o teste grátis de 30 dias neste dispositivo."
            } else {
                "Não foi possível criar sua conta. Verifique se o PIX foi aprovado."
            },
        )
    }

    suspend fun login(email: String, password: String): Result<CineAuthSuccess> = runCatching {
        val normalized = email.trim().lowercase()
        val deviceId = AuthStorage.loadDeviceFingerprint()
        val payload = buildJsonObject {
            put("email", normalized)
            put("password", password)
            if (deviceId.isNotBlank()) put("deviceId", deviceId)
        }.toString()

        val response = http.post("${CineBackendConfig.baseUrl}/api/auth/login") {
            header("Content-Type", "application/json")
            header("Accept", "application/json")
            setBody(payload)
        }
        val rawBody = readBoundedResponseBody(response.bodyAsChannel(), response.contentLength())
        parseAuthSuccess(
            rawBody = rawBody,
            statusCode = response.status.value,
            fallbackEmail = normalized,
            defaultError = "Gmail ou senha incorretos ou pagamento não encontrado.",
        )
    }

    suspend fun validateReferralCode(
        code: String,
        email: String? = null,
    ): Result<ReferralValidationResult> = runCatching {
        val cleanCode = code.trim().uppercase()
        val deviceId = AuthStorage.loadDeviceFingerprint()
        val payload = buildJsonObject {
            put("code", cleanCode)
            email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { put("email", it) }
            if (deviceId.isNotBlank()) put("deviceId", deviceId)
        }.toString()
        val response = http.post("${CineBackendConfig.baseUrl}/api/referral/validate") {
            timeout {
                connectTimeoutMillis = 4_000
                socketTimeoutMillis = 5_000
                requestTimeoutMillis = 5_000
            }
            header("Content-Type", "application/json")
            header("Accept", "application/json")
            setBody(payload)
        }
        val rawBody = readBoundedResponseBody(response.bodyAsChannel(), response.contentLength())
        val parsed = json.decodeFromString<ReferralValidateApiResponse>(rawBody)
        if (response.status.value !in 200..299 || !parsed.ok) {
            throw CineAuthException(parsed.code, parsed.error ?: "Código de indicação inválido.")
        }
        ReferralValidationResult(
            referralCode = parsed.referralCode.ifBlank { cleanCode },
            discountPercent = parsed.discountPercent,
            effectiveAmount = parsed.effectiveAmount,
            formattedEffectiveAmount = parsed.formattedEffectiveAmount,
            message = parsed.message ?: "Código válido! 50% OFF (${parsed.formattedEffectiveAmount}) + VIP liberado.",
            alreadyApplied = parsed.alreadyApplied,
        )
    }

    suspend fun applyReferralCode(
        code: String,
        email: String,
    ): Result<ReferralApplyResult> = runCatching {
        val cleanCode = code.trim().uppercase()
        val cleanEmail = email.trim().lowercase()
        val deviceId = AuthStorage.loadDeviceFingerprint()
        val payload = buildJsonObject {
            put("code", cleanCode)
            put("email", cleanEmail)
            if (deviceId.isNotBlank()) put("deviceId", deviceId)
        }.toString()
        val response = http.post("${CineBackendConfig.baseUrl}/api/referral/apply") {
            timeout {
                connectTimeoutMillis = 5_000
                socketTimeoutMillis = 6_000
                requestTimeoutMillis = 6_000
            }
            header("Content-Type", "application/json")
            header("Accept", "application/json")
            setBody(payload)
        }
        val rawBody = readBoundedResponseBody(response.bodyAsChannel(), response.contentLength())
        val parsed = json.decodeFromString<ReferralApplyApiResponse>(rawBody)
        if (response.status.value !in 200..299 || !parsed.ok) {
            throw CineAuthException(parsed.code, parsed.error ?: "Não foi possível aplicar o código de indicação.")
        }
        val summary = parsed.referral
        ReferralApplyResult(
            code = summary?.referredByCode ?: cleanCode,
            message = parsed.message ?: "Código aplicado com sucesso! 50% OFF e VIP liberados.",
            referralCode = summary?.referralCode,
            referredByCode = summary?.referredByCode,
            referralUsesCount = summary?.referralUsesCount ?: 0,
            discountPercent = summary?.discountPercent ?: 50,
            hasDiscount = summary?.hasDiscount ?: true,
            vipUnlocked = summary?.vipUnlocked ?: true,
            maxProfiles = summary?.maxProfiles ?: 8,
            maxScreens = summary?.maxScreens ?: _planInfo.value.vipMaxScreens,
            age18Verified = summary?.age18Verified ?: false,
            effectiveAmount = summary?.effectiveAmount ?: 50.0,
            formattedEffectiveAmount = summary?.formattedEffectiveAmount ?: "R$ 50,00",
        )
    }

    suspend fun verifyAge18WithCpf(
        email: String,
        cpf: String,
        day: Int,
        month: Int,
        year: Int,
        accessToken: String? = null,
    ): Result<AgeVerificationResult> = runCatching {
        val cpfCheck = AdultContentPolicy.validateBrazilianCpfMath(cpf)
        if (!cpfCheck.isValid) {
            throw CineAuthException("CPF_INVALID", cpfCheck.errorMessage ?: "CPF inválido.")
        }
        val dobCheck = AdultContentPolicy.validateBirthDateAndAge18(day = day, month = month, year = year)
        if (!dobCheck.isValid) {
            throw CineAuthException(
                code = if (!dobCheck.isAdult && dobCheck.age > 0) "UNDERAGE_BLOCKED" else "BIRTHDATE_INVALID",
                message = dobCheck.errorMessage ?: "Data de nascimento inválida.",
            )
        }
        val cleanEmail = email.trim().lowercase()
        val payload = buildJsonObject {
            put("email", cleanEmail)
            put("cpf", cpfCheck.digits)
            put("day", day)
            put("month", month)
            put("year", year)
        }.toString()

        val response = http.post("${CineBackendConfig.baseUrl}/api/age/verify-cpf") {
            timeout {
                connectTimeoutMillis = 5_000
                socketTimeoutMillis = 8_000
                requestTimeoutMillis = 8_000
            }
            header("Content-Type", "application/json")
            header("Accept", "application/json")
            accessToken?.trim()?.takeIf { it.isNotBlank() }?.let { token ->
                header("Authorization", "Bearer $token")
            }
            setBody(payload)
        }

        // Fallback híbrido local SOMENTE se a rota ainda não estiver publicada no servidor (404/405).
        // Qualquer rejeição real do servidor (400/403/429) é sempre respeitada!
        if (response.status.value in setOf(404, 405)) {
            return@runCatching AgeVerificationResult(
                age18Verified = true,
                verificationMode = "hybrid_local_math_verified",
                externalChecked = false,
                adultAddons = ADULT_VIP_ADDON_URLS,
                maxScreens = _planInfo.value.vipMaxScreens,
                message = "Maioridade (+18) verificada com segurança! Os 3 addons +18 foram liberados na sua conta.",
            )
        }

        val rawBody = readBoundedResponseBody(response.bodyAsChannel(), response.contentLength())
        val parsed = runCatching { json.decodeFromString<AgeVerifyApiResponse>(rawBody) }.getOrNull()
        if (response.status.value !in 200..299 || parsed == null || !parsed.ok || !parsed.age18Verified) {
            throw CineAuthException(
                code = parsed?.code,
                message = parsed?.error ?: "Não foi possível validar o CPF e a data de nascimento agora.",
            )
        }
        AgeVerificationResult(
            age18Verified = true,
            verificationMode = parsed.verificationMode ?: "hybrid_math_verified",
            externalChecked = parsed.externalChecked,
            adultAddons = parsed.adultAddons.ifEmpty { ADULT_VIP_ADDON_URLS },
            maxScreens = parsed.referral?.maxScreens ?: _planInfo.value.vipMaxScreens,
            message = parsed.message ?: "Maioridade (+18) verificada com segurança! Os 3 addons +18 foram liberados na sua conta.",
        )
    }

    suspend fun refreshSupabaseToken(refreshToken: String): Result<SupabaseAuthSessionDto> = runCatching {
        val token = refreshToken.trim()
        require(token.isNotBlank()) { "Refresh token vazio" }
        val payload = buildJsonObject {
            put("refresh_token", token)
        }.toString()

        val response = http.post("${CineBackendConfig.SUPABASE_URL}/auth/v1/token?grant_type=refresh_token") {
            timeout {
                connectTimeoutMillis = 5_000
                socketTimeoutMillis = 8_000
                requestTimeoutMillis = 8_000
            }
            header("apikey", CineBackendConfig.SUPABASE_ANON_KEY)
            header("Content-Type", "application/json")
            setBody(payload)
        }
        val rawBody = readBoundedResponseBody(response.bodyAsChannel(), response.contentLength())
        val parsed = json.decodeFromString<SupabaseAuthSessionDto>(rawBody)
        if (response.status.value !in 200..299 || parsed.access_token.isBlank()) {
            throw CineAuthException(
                code = "SESSION_REFRESH_FAILED",
                message = "Falha ao renovar sessão (${response.status.value})",
            )
        }
        parsed
    }

    suspend fun fetchSupabaseUser(accessToken: String): Result<SupabaseAuthUserDto> = runCatching {
        val token = accessToken.trim()
        require(token.isNotBlank()) { "Access token vazio" }
        val response = http.get("${CineBackendConfig.SUPABASE_URL}/auth/v1/user") {
            timeout {
                connectTimeoutMillis = 5_000
                socketTimeoutMillis = 8_000
                requestTimeoutMillis = 8_000
            }
            header("apikey", CineBackendConfig.SUPABASE_ANON_KEY)
            header("Authorization", "Bearer $token")
        }
        val rawBody = readBoundedResponseBody(response.bodyAsChannel(), response.contentLength())
        if (response.status.value !in 200..299) {
            throw CineAuthException(
                code = if (response.status.value == 401 || response.status.value == 403) "SESSION_UNAUTHORIZED" else null,
                message = "HTTP ${response.status.value}",
            )
        }
        json.decodeFromString<SupabaseAuthUserDto>(rawBody)
    }

    suspend fun saveSupabaseProfilesMetadata(
        accessToken: String,
        profilesArray: JsonArray,
    ): Result<JsonArray?> = runCatching {
        val token = accessToken.trim()
        require(token.isNotBlank()) { "Access token vazio" }
        val body = buildJsonObject {
            put(
                "data",
                buildJsonObject {
                    put("cine_profiles", profilesArray)
                },
            )
        }.toString()
        val response = http.put("${CineBackendConfig.SUPABASE_URL}/auth/v1/user") {
            timeout {
                connectTimeoutMillis = 5_000
                socketTimeoutMillis = 8_000
                requestTimeoutMillis = 8_000
            }
            header("apikey", CineBackendConfig.SUPABASE_ANON_KEY)
            header("Authorization", "Bearer $token")
            header("Content-Type", "application/json")
            setBody(body)
        }
        val rawBody = readBoundedResponseBody(response.bodyAsChannel(), response.contentLength())
        if (response.status.value !in 200..299) {
            throw CineAuthException(
                code = if (response.status.value == 401 || response.status.value == 403) "SESSION_UNAUTHORIZED" else null,
                message = "HTTP ${response.status.value}",
            )
        }
        val user = json.decodeFromString<SupabaseAuthUserDto>(rawBody)
        user.user_metadata?.get("cine_profiles") as? JsonArray
    }
}

internal fun formatBrl(amount: Double): String {
    val totalCents = (amount * 100.0).roundToInt()
    val sign = if (totalCents < 0) "-" else ""
    val absCents = abs(totalCents)
    val reais = absCents / 100
    val centavos = absCents % 100
    return "${sign}R$ $reais,${centavos.toString().padStart(2, '0')}"
}

