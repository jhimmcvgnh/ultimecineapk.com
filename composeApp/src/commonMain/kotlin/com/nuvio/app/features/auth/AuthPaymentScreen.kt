package com.nuvio.app.features.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioLoadingIndicator

/**
 * Dedicated Payment / Plan / Referral / PIX confirmation screen styled as a minimalist
 * frosted dark-blue glass sheet over the animated Glass Ribbons backdrop, cleanly separated
 * from the Login screen.
 */
@Composable
internal fun AppPaywallPreCheckoutSection(
    metrics: AuthFormMetrics,
    scale: Float,
    primaryHeight: Dp,
    priceLabel: String,
    isWaitingPayment: Boolean,
    confirmedPaidEmail: String?,
    manualCheckEmail: String,
    showManualEmailFallback: Boolean,
    isConfirmingPayment: Boolean,
    authError: String?,
    onGoToCheckout: () -> Unit,
    onManualCheckEmailChange: (String) -> Unit,
    onProceedPaid: () -> Unit,
    onOpenExistingAccountLogin: () -> Unit,
    lockedTrialEmail: String? = null,
    isTrialExpired: Boolean = false,
    onStartFreeTrial: () -> Unit = {},
    anchorPriceLabel: String = priceLabel,
    discountedPriceLabel: String = "R$ 50,00",
    hasReferralDiscount: Boolean = false,
    referralCode: String = "",
    appliedReferralInfo: String? = null,
    referralError: String? = null,
    isValidatingReferral: Boolean = false,
    onReferralCodeChange: (String) -> Unit = {},
    onValidateReferralCode: (() -> Unit)? = null,
) {
    GlassAuthCard(scale = scale) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = AuthAccentBlue.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, AuthAccentBlueSoft.copy(alpha = 0.36f)),
        ) {
            Text(
                text = if (isTrialExpired) {
                    "⏳ TESTE GRÁTIS DE 30 DIAS ENCERRADO"
                } else {
                    "🔒 ACESSO EXCLUSIVO • PAGAMENTO ÚNICO"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    color = AuthAccentBlueSoft,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    fontSize = (10.5f * scale).sp,
                ),
                modifier = Modifier.padding(horizontal = 12.dp * scale, vertical = 5.dp * scale),
            )
        }

        Spacer(modifier = Modifier.height(14.dp * scale))

        Text(
            text = "Libere o Acesso ao Cine Ultimate",
            style = MaterialTheme.typography.headlineSmall.copy(
                color = AuthTextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = (22f * scale).sp,
                lineHeight = (27f * scale).sp,
                letterSpacing = (-0.4).sp,
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(6.dp * scale))

        Text(
            text = if (isTrialExpired && !lockedTrialEmail.isNullOrBlank()) {
                "Os 30 dias grátis de $lockedTrialEmail terminaram. Conclua o pagamento único de $priceLabel usando este mesmo Gmail."
            } else {
                "Filmes, séries, canais ao vivo em 4K e Sala Cinema 3D com pagamento único sem mensalidade."
            },
            style = MaterialTheme.typography.bodyMedium.copy(
                color = AuthTextSecondary,
                fontSize = (13f * scale).sp,
                lineHeight = (18.5f * scale).sp,
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(16.dp * scale))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0A1326).copy(alpha = 0.72f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp * scale, vertical = 14.dp * scale),
                verticalArrangement = Arrangement.spacedBy(7.dp * scale),
            ) {
                PaywallBenefitItem("Pagamento Único de $priceLabel (Sem mensalidade)", scale)
                PaywallBenefitItem("Teste Grátis de 30 dias no App (1 conta por aparelho)", scale)
                PaywallBenefitItem("Canais Ao Vivo 4K, Filmes, Séries e Sala Cinema 3D", scale)
                PaywallBenefitItem("Liberação automática após o PIX no site", scale)
            }
        }

        if (!hasReferralDiscount && !isTrialExpired && !isWaitingPayment) {
            Spacer(modifier = Modifier.height(10.dp * scale))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF0B1C3A).copy(alpha = 0.58f),
                border = BorderStroke(1.dp, AuthAccentBlueSoft.copy(alpha = 0.24f)),
            ) {
                Text(
                    text = "💡 Dica: inicie o teste grátis de 30 dias e recomende 1 amigo dentro do app para pagar metade do preço ($discountedPriceLabel no lugar de $anchorPriceLabel) + VIP e brinde grátis quando for assinar.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color(0xFFBFDBFE).copy(alpha = 0.90f),
                        fontWeight = FontWeight.Medium,
                        fontSize = (11.5f * scale).sp,
                        lineHeight = (16.5f * scale).sp,
                    ),
                    textAlign = TextAlign.Start,
                    modifier = Modifier.padding(horizontal = 14.dp * scale, vertical = 10.dp * scale),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp * scale))

        if (hasReferralDiscount) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF10B981).copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.44f)),
            ) {
                Text(
                    text = "🎉 Desconto 50% OFF + VIP Ativado! De $anchorPriceLabel por $priceLabel (pagamento único).",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color(0xFF6EE7B7),
                        fontWeight = FontWeight.Bold,
                        fontSize = (12f * scale).sp,
                        lineHeight = (17f * scale).sp,
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp * scale, vertical = 10.dp * scale),
                )
            }
            Spacer(modifier = Modifier.height(12.dp * scale))
        } else if (onValidateReferralCode != null && !isWaitingPayment && confirmedPaidEmail == null) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp * scale),
            ) {
                Text(
                    text = "🎁 Tem código de indicação? Pague $discountedPriceLabel (50% OFF) + VIP + Brinde!",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color(0xFF93C5FD),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (12f * scale).sp,
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        GlassPillInputField(
                            value = referralCode,
                            onValueChange = onReferralCodeChange,
                            label = "Código 50% OFF",
                            placeholder = "Ex: CINE-7K4M9",
                            leadingIcon = Icons.Rounded.CardGiftcard,
                            scale = scale,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { onValidateReferralCode() },
                            ),
                        )
                    }
                    Button(
                        onClick = onValidateReferralCode,
                        enabled = !isValidatingReferral && referralCode.isNotBlank(),
                        modifier = Modifier.height((56f * scale).dp),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AuthAccentBlue,
                            contentColor = Color.White,
                            disabledContainerColor = Color.White.copy(alpha = 0.08f),
                            disabledContentColor = AuthTextMuted,
                        ),
                    ) {
                        Text(
                            text = if (isValidatingReferral) "..." else "Aplicar",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = (12.5f * scale).sp,
                            ),
                        )
                    }
                }
                appliedReferralInfo?.let { infoMsg ->
                    Text(
                        text = infoMsg,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color(0xFF4ADE80),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (12f * scale).sp,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                referralError?.let { errMsg ->
                    Text(
                        text = errMsg,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.error,
                            fontSize = (12f * scale).sp,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp * scale))
        }

        if (!lockedTrialEmail.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF59E0B).copy(alpha = 0.11f),
                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.34f)),
            ) {
                Text(
                    text = "🔒 Aparelho vinculado ao Gmail $lockedTrialEmail. Utilize obrigatoriamente este mesmo Gmail ao pagar no site.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color(0xFFFDE68A),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (12f * scale).sp,
                        lineHeight = (17f * scale).sp,
                    ),
                    modifier = Modifier.padding(horizontal = 13.dp * scale, vertical = 9.dp * scale),
                )
            }
            Spacer(modifier = Modifier.height(12.dp * scale))
        }

        if (isWaitingPayment) {
            if (confirmedPaidEmail != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = AuthAccentBlue.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, AuthAccentBlueSoft.copy(alpha = 0.55f)),
                ) {
                    Text(
                        text = "✓ Pagamento PIX de $priceLabel confirmado para $confirmedPaidEmail! Toque abaixo para prosseguir.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color(0xFFBFDBFE),
                            fontWeight = FontWeight.Bold,
                            fontSize = (12.5f * scale).sp,
                            lineHeight = (17.5f * scale).sp,
                        ),
                        modifier = Modifier.padding(horizontal = 14.dp * scale, vertical = 10.dp * scale),
                    )
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0E1627).copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, AuthAccentBlueSoft.copy(alpha = 0.34f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp * scale, vertical = 10.dp * scale),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp * scale),
                    ) {
                        NuvioLoadingIndicator(
                            size = 18.dp * scale,
                            color = AuthAccentBlueSoft,
                        )
                        Text(
                            text = if (showManualEmailFallback) {
                                "Se já pagou o PIX no site, informe o mesmo Gmail abaixo para confirmar:"
                            } else {
                                "Confirmando seu PIX automaticamente... Assim que aprovado, o botão aparecerá aqui."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color(0xFFBFDBFE),
                                fontSize = (12f * scale).sp,
                                lineHeight = (17f * scale).sp,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (showManualEmailFallback) {
                    Spacer(modifier = Modifier.height(10.dp * scale))
                    GlassPillInputField(
                        value = manualCheckEmail,
                        onValueChange = onManualCheckEmailChange,
                        label = "Gmail do PIX",
                        placeholder = "Gmail usado no PIX do site",
                        leadingIcon = Icons.Rounded.Email,
                        scale = scale,
                        readOnly = !lockedTrialEmail.isNullOrBlank(),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { onProceedPaid() },
                        ),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp * scale))
        }

        authError?.let { errorText ->
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.error,
                    fontSize = (12.5f * scale).sp,
                    lineHeight = (18f * scale).sp,
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(12.dp * scale))
        }

        // Primary payment action pill
        if (isWaitingPayment && (confirmedPaidEmail != null || showManualEmailFallback)) {
            GlassPillActionRow(
                text = "✓ Já fiz o pagamento • Prosseguir →",
                leadingIcon = Icons.Rounded.CheckCircle,
                primary = true,
                enabled = !isConfirmingPayment,
                isLoading = isConfirmingPayment,
                height = primaryHeight,
                scale = scale,
                onClick = onProceedPaid,
            )
            Spacer(modifier = Modifier.height(10.dp * scale))
            GlassPillActionRow(
                text = "🌐 Reabrir Site de Pagamento PIX",
                leadingIcon = Icons.Rounded.CreditCard,
                primary = false,
                enabled = !isConfirmingPayment,
                height = primaryHeight,
                scale = scale,
                onClick = onGoToCheckout,
            )
        } else {
            GlassPillActionRow(
                text = if (isWaitingPayment) {
                    "🌐 Reabrir Site de Pagamento PIX"
                } else {
                    "⚡ Pagar $priceLabel no Site e Liberar"
                },
                leadingIcon = Icons.Rounded.CreditCard,
                primary = true,
                height = primaryHeight,
                scale = scale,
                onClick = onGoToCheckout,
            )

            if (!isWaitingPayment && !isTrialExpired) {
                Spacer(modifier = Modifier.height(10.dp * scale))
                GlassPillActionRow(
                    text = if (!lockedTrialEmail.isNullOrBlank()) {
                        "🎁 Entrar no Teste Grátis ($lockedTrialEmail)"
                    } else {
                        "🎁 Teste Grátis de 30 Dias (Criar Conta)"
                    },
                    leadingIcon = Icons.Rounded.CardGiftcard,
                    primary = false,
                    height = primaryHeight,
                    scale = scale,
                    onClick = onStartFreeTrial,
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp * scale))

        AuthDivider(scale = scale)

        Spacer(modifier = Modifier.height(16.dp * scale))

        // Separate Login screen action pill
        GlassPillActionRow(
            text = "Já possui conta e senha cadastradas? Fazer Login",
            leadingIcon = Icons.Rounded.Person,
            primary = false,
            height = metrics.secondaryHeight,
            scale = scale,
            onClick = onOpenExistingAccountLogin,
        )
    }
}

@Composable
private fun PaywallBenefitItem(text: String, scale: Float) {
    val cleanLabel = text.removePrefix("✓ ").removePrefix("✓").trimStart()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "✓",
            style = MaterialTheme.typography.bodySmall.copy(
                color = AuthAccentBlueSoft,
                fontWeight = FontWeight.Bold,
                fontSize = (12.5f * scale).sp,
            ),
        )
        Text(
            text = cleanLabel,
            style = MaterialTheme.typography.bodySmall.copy(
                color = Color(0xFFE2E8F0),
                fontWeight = FontWeight.Medium,
                fontSize = (12.5f * scale).sp,
                lineHeight = (17f * scale).sp,
            ),
        )
    }
}
