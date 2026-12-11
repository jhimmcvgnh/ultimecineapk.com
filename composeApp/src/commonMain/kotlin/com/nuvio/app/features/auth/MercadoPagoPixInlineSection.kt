package com.nuvio.app.features.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.auth.AuthStorage
import com.nuvio.app.core.auth.CineAuthClient
import com.nuvio.app.features.addons.httpRequestRaw
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class CreatePixRequestDto(
    val name: String,
    val email: String,
    val phone: String,
    val referralCode: String? = null,
    val deviceId: String? = null,
    val upsellSelected: Boolean = false,
)

@Serializable
private data class CreatePixPaymentDto(
    val paymentId: String = "",
    val status: String = "pending",
    val email: String = "",
    val name: String = "",
    val formattedAmount: String = "",
    val qrCode: String = "",
    val qrCodeBase64: String = "",
)

@Serializable
private data class CreatePixResponseDto(
    val ok: Boolean = false,
    val error: String? = null,
    val payment: CreatePixPaymentDto? = null,
)

@Serializable
private data class PixStatusResponseDto(
    val ok: Boolean = false,
    val status: String = "pending",
    val approved: Boolean = false,
    val email: String = "",
)

private val PixJson = Json { ignoreUnknownKeys = true; isLenient = true }

@Composable
internal fun MercadoPagoPixInlineSection(
    backendBaseUrl: String,
    prefillEmail: String,
    height: Dp,
    scale: Float,
    onPixApprovedForEmail: (email: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val planInfo by CineAuthClient.planInfo.collectAsStateWithLifecycle()
    var modalOpen by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember(prefillEmail) { mutableStateOf(prefillEmail) }
    var phone by remember { mutableStateOf("") }
    var referralCode by remember { mutableStateOf("") }
    var referralValidPrice by remember { mutableStateOf<String?>(null) }
    var referralInfo by remember { mutableStateOf<String?>(null) }
    var upsellSelected by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var activePayment by remember { mutableStateOf<CreatePixPaymentDto?>(null) }
    var isApproved by remember { mutableStateOf(false) }
    var copiedFeedback by remember { mutableStateOf(false) }

    val hasReferralDiscount = referralValidPrice != null
    val baseDisplayPrice = referralValidPrice ?: planInfo.formattedPrice
    val effectivePayAmount = if (hasReferralDiscount) {
        planInfo.discountedAmount
    } else {
        planInfo.amount + (if (upsellSelected && planInfo.upsellEnabled) planInfo.upsellAmount else 0.0)
    }
    val priceLabel = if (upsellSelected && planInfo.upsellEnabled && !hasReferralDiscount) {
        com.nuvio.app.core.auth.formatBrl(effectivePayAmount)
    } else {
        baseDisplayPrice
    }

    val cleanBaseUrl = remember(backendBaseUrl) {
        backendBaseUrl.trim().removeSuffix("/").ifBlank { "http://10.0.2.2:3333" }
    }

    LaunchedEffect(activePayment?.paymentId, isApproved) {
        val payment = activePayment ?: return@LaunchedEffect
        if (isApproved || payment.paymentId.isBlank()) return@LaunchedEffect
        while (!isApproved) {
            delay(1500L)
            runCatching {
                val res = httpRequestRaw(
                    method = "GET",
                    url = "$cleanBaseUrl/api/pix/status?paymentId=${payment.paymentId}&email=${payment.email}",
                    headers = emptyMap(),
                    body = "",
                )
                if (res.status in 200..299) {
                    val parsed = PixJson.decodeFromString<PixStatusResponseDto>(res.body)
                    if (parsed.approved) {
                        isApproved = true
                        onPixApprovedForEmail(payment.email)
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        // O modal é gerado diretamente EM CIMA do botão clicado
        AnimatedVisibility(visible = modalOpen) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF10141D))
                    .border(1.5.dp, Color(0xFF00BFA5), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "⚡ PIX MERCADO PAGO • PLANO $priceLabel",
                        color = Color(0xFF4DD0E1),
                        fontSize = (11f * scale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "✕",
                        color = AuthTextSecondary,
                        fontSize = (14f * scale).sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { modalOpen = false },
                    )
                }

                when {
                    isApproved && activePayment != null -> {
                        Text(
                            text = "✅ Pagamento PIX Confirmado!",
                            color = Color(0xFF81C784),
                            fontSize = (15f * scale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Seu pagamento para ${activePayment?.email} foi aprovado! Crie sua senha acima usando este mesmo Gmail para liberar o aplicativo.",
                            color = AuthTextPrimary,
                            fontSize = (12.5f * scale).sp,
                            lineHeight = (17f * scale).sp,
                        )
                    }

                    activePayment != null -> {
                        val pay = activePayment!!
                        val payAmtLabel = pay.formattedAmount.ifBlank { priceLabel }
                        Text(
                            text = "PIX de $payAmtLabel gerado para ${pay.email}",
                            color = AuthTextPrimary,
                            fontSize = (13.5f * scale).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Copie o código PIX abaixo e pague no seu banco. Assim que aprovado, você criará sua conta no app usando este mesmo Gmail:",
                            color = AuthTextSecondary,
                            fontSize = (12f * scale).sp,
                            lineHeight = (16f * scale).sp,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF090B10))
                                .border(1.dp, AuthFieldBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                        ) {
                            Text(
                                text = pay.qrCode,
                                color = AuthTextPrimary,
                                fontSize = (11f * scale).sp,
                                maxLines = 2,
                            )
                        }
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(pay.qrCode))
                                copiedFeedback = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00BFA5),
                                contentColor = Color.White,
                            ),
                        ) {
                            Text(
                                text = if (copiedFeedback) "✓ Código PIX Copiado!" else "📋 Copiar Código PIX Copia e Cola",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    else -> {
                        Text(
                            text = "Use abaixo o mesmo Gmail que você usará para criar sua conta no aplicativo após o pagamento:",
                            color = AuthTextSecondary,
                            fontSize = (12f * scale).sp,
                            lineHeight = (16f * scale).sp,
                        )

                        PixInlineInputField(
                            value = name,
                            onValueChange = { name = it; errorMessage = null },
                            placeholder = "Seu Nome Completo",
                            scale = scale,
                        )
                        PixInlineInputField(
                            value = email,
                            onValueChange = { email = it; errorMessage = null },
                            placeholder = "Seu Gmail (será seu login no app)",
                            keyboardType = KeyboardType.Email,
                            scale = scale,
                        )
                        PixInlineInputField(
                            value = phone,
                            onValueChange = { phone = it; errorMessage = null },
                            placeholder = "Telefone / WhatsApp com DDD",
                            keyboardType = KeyboardType.Phone,
                            scale = scale,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                PixInlineInputField(
                                    value = referralCode,
                                    onValueChange = {
                                        referralCode = it
                                        referralValidPrice = null
                                        referralInfo = null
                                        errorMessage = null
                                    },
                                    placeholder = "Código 50% OFF (opcional)",
                                    scale = scale,
                                    keyboardType = KeyboardType.Ascii,
                                    capitalization = KeyboardCapitalization.Characters,
                                )
                            }
                            Button(
                                onClick = {
                                    val clean = referralCode.trim().uppercase()
                                    if (clean.length < 4) {
                                        errorMessage = "Digite um código válido (ex: CINE-7K4M9)."
                                        return@Button
                                    }
                                    scope.launch {
                                        val res = CineAuthClient.validateReferralCode(clean, email.trim().lowercase().takeIf { it.isNotBlank() })
                                        if (res.isSuccess) {
                                            val ok = res.getOrThrow()
                                            referralValidPrice = ok.formattedEffectiveAmount
                                            if (planInfo.upsellEnabled) {
                                                upsellSelected = true
                                                referralInfo = "✓ 50% OFF (${ok.formattedEffectiveAmount}) + ${planInfo.upsellName ?: "VIP Extra"} GRÁTIS liberado!"
                                            } else {
                                                referralInfo = "✓ 50% OFF (${ok.formattedEffectiveAmount}) + VIP liberado!"
                                            }
                                            errorMessage = null
                                        } else {
                                            referralValidPrice = null
                                            referralInfo = null
                                            errorMessage = res.exceptionOrNull()?.message ?: "Código inválido."
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1D4ED8),
                                    contentColor = Color.White,
                                ),
                            ) {
                                Text("Aplicar", fontSize = (12f * scale).sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        referralInfo?.let { msg ->
                            Text(
                                text = msg,
                                color = Color(0xFF4ADE80),
                                fontSize = (11.5f * scale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (planInfo.upsellEnabled && !planInfo.upsellName.isNullOrBlank()) {
                            val isFreeUpsell = hasReferralDiscount
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isFreeUpsell) Color(0xFF102A24) else Color(0xFF152248))
                                    .border(
                                        1.dp,
                                        when {
                                            isFreeUpsell -> Color(0xFF22C55E)
                                            upsellSelected -> Color(0xFF38BDF8)
                                            else -> AuthFieldBorder
                                        },
                                        RoundedCornerShape(10.dp),
                                    )
                                    .then(
                                        if (isFreeUpsell) Modifier
                                        else Modifier.clickable { upsellSelected = !upsellSelected },
                                    )
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(
                                    checked = isFreeUpsell || upsellSelected,
                                    onCheckedChange = { if (!isFreeUpsell) upsellSelected = it },
                                    enabled = !isFreeUpsell,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = if (isFreeUpsell) Color(0xFF22C55E) else Color(0xFF38BDF8),
                                        disabledCheckedColor = Color(0xFF22C55E),
                                    ),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isFreeUpsell) {
                                            "${planInfo.upsellName} (🎁 BRINDE GRÁTIS COM INDICAÇÃO)"
                                        } else {
                                            "${planInfo.upsellName} (+ ${planInfo.formattedUpsellAmount ?: ""})"
                                        },
                                        color = if (isFreeUpsell) Color(0xFF86EFAC) else Color.White,
                                        fontSize = (12f * scale).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    planInfo.upsellDescription?.let { desc ->
                                        Text(
                                            text = desc,
                                            color = AuthTextSecondary,
                                            fontSize = (10.5f * scale).sp,
                                            lineHeight = (14f * scale).sp,
                                        )
                                    }
                                }
                            }
                        }

                        errorMessage?.let { msg ->
                            Text(
                                text = msg,
                                color = MaterialTheme.colorScheme.error,
                                fontSize = (12f * scale).sp,
                            )
                        }

                        Button(
                            onClick = {
                                if (isSubmitting) return@Button
                                val cleanName = name.trim()
                                val cleanEmail = email.trim().lowercase()
                                val cleanPhone = phone.trim()
                                if (cleanName.length < 2) {
                                    errorMessage = "Informe seu nome completo."
                                    return@Button
                                }
                                if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                                    errorMessage = "Informe um Gmail válido."
                                    return@Button
                                }
                                if (cleanPhone.filter { it.isDigit() }.length < 8) {
                                    errorMessage = "Informe seu telefone com DDD."
                                    return@Button
                                }
                                isSubmitting = true
                                errorMessage = null
                                scope.launch {
                                    runCatching {
                                        val bodyJson = PixJson.encodeToString(
                                            CreatePixRequestDto(
                                                name = cleanName,
                                                email = cleanEmail,
                                                phone = cleanPhone,
                                                referralCode = referralCode.trim().uppercase().takeIf { it.isNotBlank() },
                                                deviceId = AuthStorage.loadDeviceFingerprint().takeIf { it.isNotBlank() },
                                                upsellSelected = hasReferralDiscount || upsellSelected,
                                            ),
                                        )
                                        val response = httpRequestRaw(
                                            method = "POST",
                                            url = "$cleanBaseUrl/api/pix/create",
                                            headers = mapOf("Content-Type" to "application/json"),
                                            body = bodyJson,
                                        )
                                        val parsed = PixJson.decodeFromString<CreatePixResponseDto>(response.body)
                                        if (!parsed.ok || parsed.payment == null) {
                                            error(parsed.error ?: "Erro ao gerar PIX no Mercado Pago.")
                                        }
                                        parsed.payment
                                    }.onSuccess { payment ->
                                        isSubmitting = false
                                        activePayment = payment
                                    }.onFailure { err ->
                                        isSubmitting = false
                                        errorMessage = err.message ?: "Falha ao conectar ao servidor PIX."
                                    }
                                }
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00BFA5),
                                contentColor = Color.White,
                            ),
                        ) {
                            Text(
                                text = if (isSubmitting) "Gerando PIX..." else "⚡ Gerar PIX de $priceLabel",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        AuthSecondaryButton(
            text = "⚡ Liberar Acesso — Plano $priceLabel (PIX)",
            enabled = true,
            height = height,
            scale = scale,
            onClick = { modalOpen = !modalOpen },
        )
    }
}

@Composable
private fun PixInlineInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    scale: Float,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
) {
    val shape = RoundedCornerShape(12.dp)
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp * scale)
            .background(Color.White.copy(alpha = 0.05f), shape)
            .border(1.dp, AuthFieldBorder, shape)
            .pointerInput(Unit) {
                detectTapGestures {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                }
            }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = AuthTextPrimary,
                fontSize = (14f * scale).sp,
            ),
            cursorBrush = SolidColor(AuthTextPrimary),
            keyboardOptions = KeyboardOptions(
                capitalization = capitalization,
                autoCorrectEnabled = false,
                keyboardType = keyboardType,
            ),
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = AuthTextSecondary,
                            fontSize = (13.5f * scale).sp,
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}

