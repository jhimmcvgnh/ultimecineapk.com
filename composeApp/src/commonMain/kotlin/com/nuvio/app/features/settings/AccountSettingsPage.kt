package com.nuvio.app.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.auth.CineAuthClient
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.NuvioStatusModal
import com.nuvio.app.core.ui.NuvioSurfaceCard
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.nuvio
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_cancel
import nuvio.composeapp.generated.resources.compose_settings_page_account
import nuvio.composeapp.generated.resources.auth_account_deletion_failed
import nuvio.composeapp.generated.resources.settings_account_delete_account
import nuvio.composeapp.generated.resources.settings_account_delete_account_description
import nuvio.composeapp.generated.resources.settings_account_delete_confirm_message
import nuvio.composeapp.generated.resources.settings_account_delete_confirm_title
import nuvio.composeapp.generated.resources.settings_account_email
import nuvio.composeapp.generated.resources.settings_account_not_signed_in
import nuvio.composeapp.generated.resources.settings_account_sign_out
import nuvio.composeapp.generated.resources.settings_account_sign_out_confirm_message
import nuvio.composeapp.generated.resources.settings_account_sign_out_confirm_title
import nuvio.composeapp.generated.resources.settings_account_status
import nuvio.composeapp.generated.resources.settings_account_status_anonymous
import nuvio.composeapp.generated.resources.settings_account_status_signed_in
import org.jetbrains.compose.resources.stringResource

internal fun LazyListScope.accountSettingsContent(
    isTablet: Boolean,
) {
    item {
        AccountSettingsBody(isTablet = isTablet)
    }
}

@Composable
private fun AccountSettingsBody(
    isTablet: Boolean,
) {
    val authState by AuthRepository.state.collectAsStateWithLifecycle()
    val hostSession by AuthRepository.hostSession.collectAsStateWithLifecycle()
    val planInfo by CineAuthClient.planInfo.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var deleteErrorMessage by remember { mutableStateOf<String?>(null) }
    var friendCodeInput by remember { mutableStateOf("") }
    var isApplyingCode by remember { mutableStateOf(false) }
    var isRefreshingStatus by remember { mutableStateOf(false) }
    var referralFeedback by remember { mutableStateOf<String?>(null) }
    var referralFeedbackIsError by remember { mutableStateOf(false) }
    var copiedCodeLabel by remember { mutableStateOf(false) }
    var copiedInviteLabel by remember { mutableStateOf(false) }
    val deleteAccountFallbackMessage = stringResource(Res.string.auth_account_deletion_failed)
    val canDeleteAccount = AppFeaturePolicy.accountDeletionEnabled && authState is AuthState.Authenticated

    LaunchedEffect((authState as? AuthState.Authenticated)?.userId) {
        val authed = authState as? AuthState.Authenticated
        if (authed != null && !authed.isAnonymous) {
            AuthRepository.refreshReferralAndAccessStatus()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NuvioSurfaceCard {
            Text(
                text = stringResource(Res.string.compose_settings_page_account),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(14.dp))

            when (val state = authState) {
                is AuthState.Authenticated -> {
                    AccountInfoRow(
                        label = stringResource(Res.string.settings_account_status),
                        value = if (state.isAnonymous) {
                            stringResource(Res.string.settings_account_status_anonymous)
                        } else {
                            stringResource(Res.string.settings_account_status_signed_in)
                        },
                        valueColor = MaterialTheme.colorScheme.primary,
                    )
                    state.email?.takeUnless { state.isAnonymous }?.let { email ->
                        Spacer(modifier = Modifier.height(8.dp))
                        AccountInfoRow(
                            label = stringResource(Res.string.settings_account_email),
                            value = email,
                        )
                    }
                    hostSession?.takeUnless { state.isAnonymous }?.let { session ->
                        Spacer(modifier = Modifier.height(8.dp))
                        AccountInfoRow(
                            label = "Plano Atual",
                            value = if (session.isTrial) {
                                "Teste Grátis (${session.trialDaysRemaining}d restantes)"
                            } else {
                                "Licença Vitalícia Ativa"
                            },
                            valueColor = if (session.isTrial) Color(0xFFFBBF24) else Color(0xFF4ADE80),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        AccountInfoRow(
                            label = "Valor da Licença",
                            value = if (session.discountPercent >= 50) {
                                "${session.formattedEffectiveAmount} (50% OFF)"
                            } else {
                                "${planInfo.formattedPrice} (ou ${planInfo.formattedDiscountedPrice} c/ indicação)"
                            },
                            valueColor = if (session.discountPercent >= 50) Color(0xFF4ADE80) else MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val screensLimit = if (session.vipUnlocked) maxOf(session.maxScreens, planInfo.vipMaxScreens) else planInfo.standardMaxScreens
                        AccountInfoRow(
                            label = "Telas Simultâneas",
                            value = if (session.vipUnlocked) {
                                "✓ Até $screensLimit telas (VIP 50% OFF)"
                            } else {
                                "Até $screensLimit telas (VIP libera ${planInfo.vipMaxScreens})"
                            },
                            valueColor = if (session.vipUnlocked) Color(0xFF4ADE80) else MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        AccountInfoRow(
                            label = "Recompensas 50% OFF",
                            value = if (session.vipUnlocked) {
                                "✓ ${session.maxProfiles} perfis • 6 ícones • Temas VIP"
                            } else {
                                "Indique 1 amigo p/ liberar"
                            },
                            valueColor = if (session.vipUnlocked) Color(0xFF60A5FA) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (session.vipUnlocked) {
                            Spacer(modifier = Modifier.height(8.dp))
                            AccountInfoRow(
                                label = "Addons +18 (CPF)",
                                value = if (session.age18Verified) {
                                    if (session.adultContentEnabled) "✓ Verificado • 3 addons ativos" else "✓ Verificado • Oculto"
                                } else {
                                    "Verificar idade na aba Indicar"
                                },
                                valueColor = if (session.age18Verified) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                            )
                        }
                    }
                }
                else -> {
                    Text(
                        text = stringResource(Res.string.settings_account_not_signed_in),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        val authedUser = authState as? AuthState.Authenticated
        if (authedUser != null && !authedUser.isAnonymous && hostSession != null) {
            val session = hostSession!!
            NuvioSurfaceCard {
                Text(
                    text = "🎁 Indique Amigos & Pague Metade (50% OFF)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (session.discountPercent >= 50) {
                        "Você já desbloqueou 50% OFF (${session.formattedEffectiveAmount} em vez de ${planInfo.formattedPrice}) e todos os recursos VIP no app! Continue compartilhando para seus amigos também pagarem metade."
                    } else {
                        "Convide 1 amigo para baixar o Cine Ultimate em outro celular com o seu código abaixo. Assim que ele criar a conta, você e ele ganham 50% OFF (${planInfo.formattedDiscountedPrice}) + VIP liberado!"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(12.dp))
                val myCode = session.referralCode ?: "Gerando..."
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SEU CÓDIGO DE INDICAÇÃO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = myCode,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Button(
                        onClick = {
                            if (!session.referralCode.isNullOrBlank()) {
                                clipboard.setText(AnnotatedString(session.referralCode))
                                copiedCodeLabel = true
                                copiedInviteLabel = false
                            }
                        },
                        enabled = !session.referralCode.isNullOrBlank(),
                    ) {
                        Text(if (copiedCodeLabel) "Copiado!" else "Copiar")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                AccountInfoRow(
                    label = "Indicações confirmadas",
                    value = "${session.referralUsesCount}",
                    valueColor = if (session.referralUsesCount > 0) Color(0xFF4ADE80) else MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            val code = session.referralCode ?: return@Button
                            val inviteText = "Baixe o Cine Ultimate! Use meu código de indicação $code para ganhar 50% de desconto (pagar ${planInfo.formattedDiscountedPrice} no lugar de ${planInfo.formattedPrice}, pagamento único) + VIP liberado no app!"
                            clipboard.setText(AnnotatedString(inviteText))
                            copiedInviteLabel = true
                            copiedCodeLabel = false
                        },
                        enabled = !session.referralCode.isNullOrBlank(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = if (copiedInviteLabel) "Convite Copiado!" else "Copiar Convite",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = {
                            if (isRefreshingStatus) return@Button
                            isRefreshingStatus = true
                            scope.launch {
                                val res = AuthRepository.refreshReferralAndAccessStatus()
                                isRefreshingStatus = false
                                if (res.isFailure) {
                                    referralFeedback = res.exceptionOrNull()?.message ?: "Falha ao atualizar status."
                                    referralFeedbackIsError = true
                                } else {
                                    referralFeedback = "Status atualizado com sucesso."
                                    referralFeedbackIsError = false
                                }
                            }
                        },
                        enabled = !isRefreshingStatus,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        Text(if (isRefreshingStatus) "..." else "Atualizar")
                    }
                }

                if (session.referredByCode == null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Recebeu o código de um amigo?",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val friendCodeFocusRequester = remember { FocusRequester() }
                        val keyboardController = LocalSoftwareKeyboardController.current
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .pointerInput(Unit) {
                                    detectTapGestures {
                                        friendCodeFocusRequester.requestFocus()
                                        keyboardController?.show()
                                    }
                                }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            BasicTextField(
                                value = friendCodeInput,
                                onValueChange = {
                                    friendCodeInput = it
                                    referralFeedback = null
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters,
                                    autoCorrectEnabled = false,
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Done,
                                ),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .focusRequester(friendCodeFocusRequester),
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        if (friendCodeInput.isEmpty()) {
                                            Text(
                                                text = "Ex: CINE-7K4M9",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                            )
                        }
                        Button(
                            onClick = {
                                val cleanCode = friendCodeInput.trim().uppercase()
                                if (cleanCode.length < 4 || isApplyingCode) {
                                    referralFeedback = "Informe um código válido."
                                    referralFeedbackIsError = true
                                    return@Button
                                }
                                isApplyingCode = true
                                referralFeedback = null
                                scope.launch {
                                    val result = AuthRepository.applyReferralCode(cleanCode)
                                    isApplyingCode = false
                                    if (result.isSuccess) {
                                        friendCodeInput = ""
                                        referralFeedback = result.getOrNull() ?: "Código aplicado com sucesso!"
                                        referralFeedbackIsError = false
                                    } else {
                                        referralFeedback = result.exceptionOrNull()?.message ?: "Não foi possível aplicar o código."
                                        referralFeedbackIsError = true
                                    }
                                }
                            },
                            enabled = !isApplyingCode,
                        ) {
                            Text(if (isApplyingCode) "..." else "Aplicar")
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    AccountInfoRow(
                        label = "Código utilizado",
                        value = session.referredByCode,
                        valueColor = Color(0xFF4ADE80),
                    )
                }

                referralFeedback?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (referralFeedbackIsError) MaterialTheme.colorScheme.error else Color(0xFF4ADE80),
                    )
                }
            }
        }

        NuvioPrimaryButton(
            text = stringResource(Res.string.settings_account_sign_out),
            onClick = { showSignOutConfirm = true },
        )

        if (canDeleteAccount) {
            DeleteAccountCard(
                errorMessage = deleteErrorMessage,
                onDeleteClick = {
                    deleteErrorMessage = null
                    showDeleteConfirm = true
                },
            )
        }
    }

    NuvioStatusModal(
        title = stringResource(Res.string.settings_account_sign_out_confirm_title),
        message = stringResource(Res.string.settings_account_sign_out_confirm_message),
        isVisible = showSignOutConfirm,
        confirmText = stringResource(Res.string.settings_account_sign_out),
        dismissText = stringResource(Res.string.action_cancel),
        onConfirm = {
            showSignOutConfirm = false
            scope.launch { AuthRepository.signOut() }
        },
        onDismiss = { showSignOutConfirm = false },
    )

    NuvioStatusModal(
        title = stringResource(Res.string.settings_account_delete_confirm_title),
        message = stringResource(Res.string.settings_account_delete_confirm_message),
        isVisible = showDeleteConfirm,
        isBusy = isDeletingAccount,
        destructive = true,
        confirmText = stringResource(Res.string.settings_account_delete_account),
        dismissText = stringResource(Res.string.action_cancel),
        onConfirm = {
            if (isDeletingAccount) return@NuvioStatusModal
            isDeletingAccount = true
            scope.launch {
                val result = AuthRepository.deleteAccount()
                isDeletingAccount = false
                showDeleteConfirm = false
                deleteErrorMessage = if (result.isSuccess) {
                    null
                } else {
                    AuthRepository.error.value
                        ?: result.exceptionOrNull()?.message
                        ?: deleteAccountFallbackMessage
                }
            }
        },
        onDismiss = {
            if (!isDeletingAccount) {
                showDeleteConfirm = false
            }
        },
    )
}

@Composable
private fun DeleteAccountCard(
    errorMessage: String?,
    onDeleteClick: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio

    NuvioSurfaceCard {
        Text(
            text = stringResource(Res.string.settings_account_delete_account),
            style = MaterialTheme.typography.titleMedium,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(Res.string.settings_account_delete_account_description),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textMuted,
        )
        errorMessage?.let { message ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.danger,
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = onDeleteClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(NuvioTokens.Space.s48 + NuvioTokens.Space.s4),
            shape = tokens.shapes.button,
            colors = ButtonDefaults.buttonColors(
                containerColor = tokens.colors.danger,
                contentColor = tokens.colors.textInverse,
            ),
        ) {
            Text(
                text = stringResource(Res.string.settings_account_delete_account),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AccountInfoRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = valueColor,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
