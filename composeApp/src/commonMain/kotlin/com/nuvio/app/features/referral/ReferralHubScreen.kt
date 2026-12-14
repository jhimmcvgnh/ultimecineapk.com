package com.nuvio.app.features.referral

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.CineAuthClient
import com.nuvio.app.core.auth.CinePlanInfo
import com.nuvio.app.core.auth.SavedHostSession
import com.nuvio.app.core.network.CineBackendConfig
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.NuvioScreen
import com.nuvio.app.core.ui.NuvioScreenHeader
import com.nuvio.app.core.ui.NuvioSurfaceCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

private val ReferralAccentBlue = Color(0xFF2563EB)
private val ReferralAccentSoft = Color(0xFF60A5FA)
private val ReferralGreen = Color(0xFF4ADE80)
private val ReferralAmber = Color(0xFFFBBF24)

@Composable
fun ReferralHubScreen(
    modifier: Modifier = Modifier,
    scrollToTopRequests: Flow<Unit> = emptyFlow(),
) {
    val listState = rememberLazyListState()
    val hostSession by AuthRepository.hostSession.collectAsStateWithLifecycle()
    val planInfo by CineAuthClient.planInfo.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current

    var friendCodeInput by remember { mutableStateOf("") }
    var isApplyingCode by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }
    var showCpfDialog by remember { mutableStateOf(false) }
    var isVerifyingCpf by remember { mutableStateOf(false) }
    var cpfErrorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(scrollToTopRequests) {
        scrollToTopRequests.collect {
            listState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(Unit) {
        CineAuthClient.refreshPlanInfo()
        AuthRepository.refreshReferralAndAccessStatus()
    }

    ReferralHubContent(
        session = hostSession,
        planInfo = planInfo,
        friendCodeInput = friendCodeInput,
        isApplyingCode = isApplyingCode,
        isRefreshing = isRefreshing,
        feedbackMessage = feedbackMessage,
        feedbackIsError = feedbackIsError,
        onFriendCodeChange = {
            friendCodeInput = it
            feedbackMessage = null
        },
        onCopyCode = { code ->
            clipboard.setText(AnnotatedString(code))
            feedbackMessage = "✓ Código $code copiado! Envie para seu amigo."
            feedbackIsError = false
        },
        onCopyInviteMessage = { code ->
            val inviteText = "Baixe o Cine Ultimate e teste GRÁTIS por 30 dias! Use meu código de indicação $code para ganhar 50% OFF (pagar ${planInfo.formattedDiscountedPrice} no lugar de ${planInfo.formattedPrice}, pagamento único) + VIP (${planInfo.vipMaxScreens} telas simultâneas, ${planInfo.vipMaxProfiles} perfis, 6 ícones e temas exclusivos) + brinde grátis!"
            clipboard.setText(AnnotatedString(inviteText))
            feedbackMessage = "✓ Mensagem pronta copiada! Cole no WhatsApp, Instagram ou Telegram."
            feedbackIsError = false
        },
        onRefreshStatus = {
            if (!isRefreshing) {
                isRefreshing = true
                feedbackMessage = null
                scope.launch {
                    val res = AuthRepository.refreshReferralAndAccessStatus()
                    isRefreshing = false
                    if (res.isSuccess) {
                        feedbackMessage = "✓ Status e indicações atualizados!"
                        feedbackIsError = false
                    } else {
                        feedbackMessage = res.exceptionOrNull()?.message ?: "Não foi possível atualizar agora."
                        feedbackIsError = true
                    }
                }
            }
        },
        onApplyFriendCode = {
            val cleanCode = friendCodeInput.trim().uppercase()
            if (cleanCode.length < 4 || isApplyingCode) {
                feedbackMessage = "Digite um código válido (ex: CINE-7K4M9)."
                feedbackIsError = true
            } else {
                isApplyingCode = true
                feedbackMessage = null
                scope.launch {
                    val res = AuthRepository.applyReferralCode(cleanCode)
                    isApplyingCode = false
                    if (res.isSuccess) {
                        friendCodeInput = ""
                        feedbackMessage = res.getOrNull() ?: "✓ Código aplicado! 50% OFF + VIP + brinde liberados!"
                        feedbackIsError = false
                    } else {
                        feedbackMessage = res.exceptionOrNull()?.message ?: "Código inválido ou já utilizado."
                        feedbackIsError = true
                    }
                }
            }
        },
        onOpenCheckout = { email ->
            val checkoutUrl = buildString {
                append(CineBackendConfig.checkoutUrl)
                if (!email.isNullOrBlank()) {
                    append("?email=$email&lockEmail=1")
                }
            }
            uriHandler.openUri(checkoutUrl)
        },
        onOpenAdultCpfVerification = {
            cpfErrorMessage = null
            showCpfDialog = true
        },
        onToggleAdultContent = { enabled ->
            val applied = AuthRepository.setAdultContentEnabled(enabled)
            feedbackMessage = if (applied) {
                "✓ Catálogos e busca +18 ativados (3 addons exclusivos carregados)."
            } else {
                "✓ Conteúdo +18 ocultado da Home e da Busca."
            }
            feedbackIsError = false
        },
        listState = listState,
        modifier = modifier,
    )

    if (showCpfDialog) {
        AdultCpfVerificationDialog(
            isSubmitting = isVerifyingCpf,
            errorMessage = cpfErrorMessage,
            onDismiss = {
                showCpfDialog = false
                cpfErrorMessage = null
            },
            onSubmit = { cpf, day, month, year ->
                if (isVerifyingCpf) return@AdultCpfVerificationDialog
                isVerifyingCpf = true
                cpfErrorMessage = null
                scope.launch {
                    val result = AuthRepository.verifyAge18WithCpf(
                        cpf = cpf,
                        day = day,
                        month = month,
                        year = year,
                    )
                    isVerifyingCpf = false
                    if (result.isSuccess) {
                        showCpfDialog = false
                        cpfErrorMessage = null
                        feedbackMessage = result.getOrNull()
                            ?: "✓ Idade +18 verificada! Os 3 addons +18 foram liberados na Home e Busca."
                        feedbackIsError = false
                    } else {
                        cpfErrorMessage = result.exceptionOrNull()?.message
                            ?: "Não foi possível confirmar o CPF e a data de nascimento."
                    }
                }
            },
        )
    }
}

@Composable
internal fun ReferralHubContent(
    session: SavedHostSession?,
    planInfo: CinePlanInfo,
    friendCodeInput: String,
    isApplyingCode: Boolean,
    isRefreshing: Boolean,
    feedbackMessage: String?,
    feedbackIsError: Boolean,
    onFriendCodeChange: (String) -> Unit,
    onCopyCode: (String) -> Unit,
    onCopyInviteMessage: (String) -> Unit,
    onRefreshStatus: () -> Unit,
    onApplyFriendCode: () -> Unit,
    onOpenCheckout: (String?) -> Unit,
    onOpenAdultCpfVerification: () -> Unit = {},
    onToggleAdultContent: (Boolean) -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val hasDiscount = (session?.discountPercent ?: 0) >= 50 || session?.vipUnlocked == true
    val vipUnlocked = session?.vipUnlocked == true || hasDiscount
    val age18Verified = vipUnlocked && session?.age18Verified == true
    val adultEnabled = age18Verified && session?.adultContentEnabled == true
    val screensLimit = if (vipUnlocked) maxOf(session?.maxScreens ?: planInfo.vipMaxScreens, planInfo.vipMaxScreens) else planInfo.standardMaxScreens
    val myCode = session?.referralCode?.takeIf { it.isNotBlank() }
    val effectivePrice = if (hasDiscount) planInfo.formattedDiscountedPrice else planInfo.formattedPrice

    NuvioScreen(
        listState = listState,
        modifier = modifier,
    ) {
        stickyHeader {
            NuvioScreenHeader(title = "Indicar e Ganhar")
        }

        // 1. Hero status card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0A1429),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (hasDiscount) ReferralGreen.copy(alpha = 0.45f) else ReferralAccentSoft.copy(alpha = 0.35f),
                ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    (if (hasDiscount) Color(0xFF0F2E24) else Color(0xFF0F234A)).copy(alpha = 0.72f),
                                    Color(0xFF070D1B),
                                ),
                            ),
                        )
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = (if (hasDiscount) ReferralGreen else ReferralAccentSoft).copy(alpha = 0.18f),
                            ) {
                                Text(
                                    text = if (hasDiscount) "✓ 50% OFF + VIP + BRINDE ATIVOS" else "🎁 PAGUE METADE DO PREÇO",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (hasDiscount) ReferralGreen else ReferralAccentSoft,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.4.sp,
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            if (session?.isTrial == true) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = ReferralAmber.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "Teste • ${session.trialDaysRemaining}d restantes",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = ReferralAmber,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        Text(
                            text = if (hasDiscount) {
                                "Seu desconto de 50% está garantido!"
                            } else {
                                "Indique 1 amigo e pague metade"
                            },
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            ),
                        )

                        Text(
                            text = if (hasDiscount) {
                                "Você desbloqueou ${planInfo.formattedDiscountedPrice} (no lugar de ${planInfo.formattedPrice}, pagamento único) e todas as recompensas VIP automáticas: até $screensLimit telas simultâneas, ${planInfo.vipMaxProfiles} perfis, 6 ícones, temas/cores VIP e acesso à verificação +18!"
                            } else {
                                "Divulgue seu código para 1 amigo baixar o Cine Ultimate em outro aparelho. Assim que ele usar seu código, vocês dois pagam ${planInfo.formattedDiscountedPrice} no lugar de ${planInfo.formattedPrice} e liberam automaticamente ${planInfo.vipMaxScreens} telas simultâneas, ${planInfo.vipMaxProfiles} perfis, mais ícones, temas VIP e addons +18 (com verificação CPF)!"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = Color(0xFFCBD5E1),
                                lineHeight = 20.sp,
                            ),
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ReferralMetricTile(
                                label = "Valor ao assinar",
                                value = effectivePrice,
                                valueColor = if (hasDiscount) ReferralGreen else Color.White,
                                modifier = Modifier.weight(1f),
                            )
                            ReferralMetricTile(
                                label = "Telas simultâneas",
                                value = "Até $screensLimit",
                                valueColor = if (vipUnlocked) ReferralGreen else ReferralAccentSoft,
                                modifier = Modifier.weight(1f),
                            )
                            ReferralMetricTile(
                                label = "Perfis VIP",
                                value = if (vipUnlocked) "Até ${maxOf(session?.maxProfiles ?: planInfo.vipMaxProfiles, planInfo.vipMaxProfiles)}" else "Até ${planInfo.standardMaxProfiles}",
                                valueColor = if (vipUnlocked) ReferralAccentSoft else Color(0xFF94A3B8),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // 2. Easy sharing code card
        item {
            NuvioSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = ReferralAccentSoft,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Seu Código de Divulgação",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF091326))
                            .border(1.dp, ReferralAccentSoft.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "SEU CÓDIGO EXCLUSIVO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = ReferralAccentSoft,
                                    letterSpacing = 0.8.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = myCode ?: "Carregando...",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.6.sp,
                                ),
                            )
                        }
                        Button(
                            onClick = { myCode?.let(onCopyCode) },
                            enabled = myCode != null,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ReferralAccentBlue,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copiar", fontWeight = FontWeight.Bold)
                        }
                    }

                    NuvioPrimaryButton(
                        text = "Copiar Mensagem Pronta para Divulgar",
                        enabled = myCode != null,
                        onClick = { myCode?.let(onCopyInviteMessage) },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onRefreshStatus,
                            enabled = !isRefreshing,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRefreshing) "Atualizando..." else "Atualizar Status",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (session?.isTrial == true) {
                            Button(
                                onClick = { onOpenCheckout(session.email) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ReferralAccentBlue.copy(alpha = 0.22f),
                                    contentColor = ReferralAccentSoft,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CreditCard,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Assinar ($effectivePrice)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    feedbackMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = if (feedbackIsError) MaterialTheme.colorScheme.error else ReferralGreen,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
            }
        }

        // 3. Automatic 50% OFF Account Rewards + Secure CPF +18 Addons
        item {
            NuvioSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Recompensas 50% OFF na Conta",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = (if (vipUnlocked) ReferralGreen else ReferralAmber).copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = if (vipUnlocked) "✓ ATIVO" else "🔒 BLOQUEADO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (vipUnlocked) ReferralGreen else ReferralAmber,
                                    fontWeight = FontWeight.Bold,
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Text(
                        text = if (vipUnlocked) {
                            "Todas as recompensas abaixo foram liberadas automaticamente na sua conta por usar ou indicar o código de 50% OFF:"
                        } else {
                            "Quem usa ou indica um código de 50% OFF libera automaticamente todas essas vantagens dentro do app:"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp,
                        ),
                    )

                    VipRewardItemRow(
                        icon = Icons.Rounded.Devices,
                        title = "Mais Telas Simultâneas (${planInfo.vipMaxScreens} telas)",
                        description = "Sobe de ${planInfo.standardMaxScreens} para até ${planInfo.vipMaxScreens} telas simultâneas e até ${planInfo.vipMaxProfiles} perfis com senha.",
                        unlocked = vipUnlocked,
                    )
                    VipRewardItemRow(
                        icon = Icons.Rounded.Apps,
                        title = "Mais Ícones do Aplicativo (6 ícones)",
                        description = "Desbloqueia os 5 ícones exclusivos extras em Configurações → Aparência → Ícone do App.",
                        unlocked = vipUnlocked,
                    )
                    VipRewardItemRow(
                        icon = Icons.Rounded.Palette,
                        title = "Cores, Temas VIP e Personalizações",
                        description = "Libera os 5 temas exclusivos (Ouro, Jade, Rose Gold, Arctic Blue, Grafite), editor de cores com degradê e fundos de perfil.",
                        unlocked = vipUnlocked,
                    )
                    VipRewardItemRow(
                        icon = Icons.Rounded.ViewInAr,
                        title = "Atalho Cine 3D na Barra de Navegação",
                        description = "Libera o botão Cine 3D direto na barra de navegação para baixar e acessar o Cine Ultimate 3D.",
                        unlocked = vipUnlocked,
                    )

                    // 4th Reward: Exclusive +18 Addons gated behind 50% OFF + CPF Age Verification
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF091326),
                        border = BorderStroke(
                            1.dp,
                            if (age18Verified) ReferralGreen.copy(alpha = 0.42f) else ReferralAccentSoft.copy(alpha = 0.28f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = if (age18Verified) Icons.Rounded.VerifiedUser else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (age18Verified) ReferralGreen else ReferralAmber,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Addons e Catálogos +18 (3 addons exclusivos)",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                    Text(
                                        text = if (age18Verified) {
                                            "Maioridade (+18) confirmada com segurança. Os 3 addons exclusivos +18 só aparecem na Home e na Busca enquanto o botão abaixo estiver ligado."
                                        } else {
                                            "Nenhum catálogo ou resultado +18 aparece no app ou na busca antes da verificação de idade (+18) com CPF e data de nascimento (zero armazenamento de dados brutos)."
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = Color(0xFFCBD5E1),
                                            lineHeight = 17.sp,
                                        ),
                                    )
                                }
                            }

                            when {
                                !vipUnlocked -> {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White.copy(alpha = 0.06f),
                                    ) {
                                        Text(
                                            text = "🔒 Disponível após ativar o código de 50% OFF + verificação de idade (+18 com CPF)",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color(0xFF94A3B8),
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                                !age18Verified -> {
                                    Button(
                                        onClick = onOpenAdultCpfVerification,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ReferralAccentBlue,
                                            contentColor = Color.White,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerifiedUser,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Verificar Idade (+18 com CPF)",
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                else -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Exibir catálogos e busca +18",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    color = ReferralGreen,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                            )
                                            Text(
                                                text = if (adultEnabled) "Ativo (3 addons +18 carregados)" else "Oculto da Home e da Busca",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = Color(0xFF94A3B8),
                                                ),
                                            )
                                        }
                                        Switch(
                                            checked = adultEnabled,
                                            onCheckedChange = onToggleAdultContent,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Lightweight 3-step tutorial card
        item {
            NuvioSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = ReferralAccentSoft,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Como funciona (Tutorial Rápido)",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                    }

                    ReferralTutorialStep(
                        number = "1",
                        title = "Envie seu código para 1 amigo",
                        description = "Toque em \"Copiar Mensagem Pronta\" acima e envie pelo WhatsApp, Telegram ou redes sociais.",
                    )
                    ReferralTutorialStep(
                        number = "2",
                        title = "Seu amigo cria a conta no app",
                        description = "Ele instala o Cine Ultimate em outro aparelho, entra no Teste Grátis de 30 dias (ou no checkout) e coloca o seu código.",
                    )
                    ReferralTutorialStep(
                        number = "3",
                        title = "Os dois pagam metade + ganham recompensas VIP",
                        description = "Você e seu amigo liberam automaticamente 50% OFF (${planInfo.formattedDiscountedPrice} pagamento único), até ${planInfo.vipMaxScreens} telas simultâneas, ${planInfo.vipMaxProfiles} perfis, 6 ícones, temas VIP, brinde grátis e acesso à verificação +18!",
                    )
                }
            }
        }

        // 4. Apply a friend's code section
        item {
            NuvioSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Recebeu o código de um amigo?",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                    )

                    if (session?.referredByCode != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ReferralGreen,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Código ${session.referredByCode} já aplicado na sua conta!",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = ReferralGreen,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    } else {
                        Text(
                            text = "Se alguém te indicou o Cine Ultimate, digite o código abaixo para ativar seus 50% OFF + VIP + brinde agora:",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp,
                            ),
                        )
                        val focusRequester = remember { FocusRequester() }
                        val keyboardController = LocalSoftwareKeyboardController.current
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        RoundedCornerShape(14.dp),
                                    )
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
                                    value = friendCodeInput,
                                    onValueChange = onFriendCodeChange,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Ascii,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { onApplyFriendCode() },
                                    ),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    cursorBrush = SolidColor(ReferralAccentSoft),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .focusRequester(focusRequester),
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
                                onClick = onApplyFriendCode,
                                enabled = !isApplyingCode,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ReferralAccentBlue,
                                    contentColor = Color.White,
                                ),
                            ) {
                                Text(
                                    text = if (isApplyingCode) "..." else "Aplicar",
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReferralMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                color = valueColor,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color(0xFF94A3B8),
                fontSize = 10.5.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ReferralTutorialStep(
    number: String,
    title: String,
    description: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(ReferralAccentBlue.copy(alpha = 0.22f))
                .border(1.dp, ReferralAccentSoft.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = ReferralAccentSoft,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                ),
            )
        }
    }
}

@Composable
private fun VipRewardItemRow(
    icon: ImageVector,
    title: String,
    description: String,
    unlocked: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(
                1.dp,
                if (unlocked) ReferralGreen.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f),
                RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (unlocked) ReferralGreen else ReferralAccentSoft,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (unlocked) "✓ Liberado" else "50% OFF",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (unlocked) ReferralGreen else ReferralAmber,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 17.sp,
                ),
            )
        }
    }
}
