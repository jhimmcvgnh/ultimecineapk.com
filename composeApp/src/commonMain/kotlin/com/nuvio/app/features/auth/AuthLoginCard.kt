package com.nuvio.app.features.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_auth_create_account
import nuvio.composeapp.generated.resources.compose_auth_email
import nuvio.composeapp.generated.resources.compose_auth_password
import nuvio.composeapp.generated.resources.compose_auth_sign_in
import nuvio.composeapp.generated.resources.compose_auth_sign_in_subtitle
import nuvio.composeapp.generated.resources.compose_auth_store_locally
import nuvio.composeapp.generated.resources.compose_auth_welcome_back
import org.jetbrains.compose.resources.stringResource

internal val GlassCardFillTop = Color(0xFF070D1B).copy(alpha = 0.80f)
internal val GlassCardFillBottom = Color(0xFF040812).copy(alpha = 0.88f)
internal val GlassCardBorderTop = Color.White.copy(alpha = 0.18f)
internal val GlassCardBorderBottom = Color(0xFF3B82F6).copy(alpha = 0.18f)
internal val GlassPillSurface = Color(0xFF0A1120).copy(alpha = 0.76f)
internal val GlassPillFocusedSurface = Color(0xFF0F1B33).copy(alpha = 0.90f)
internal val GlassPillBorder = Color.White.copy(alpha = 0.13f)
internal val GlassPrimaryPillSurface = Color(0xFF102247).copy(alpha = 0.86f)
internal val GlassPrimaryPillBorder = Color(0xFF60A5FA).copy(alpha = 0.42f)

/**
 * Full-bleed dark-blue Glass Ribbons atmosphere wrapping the separated auth screens.
 */
@Composable
internal fun AnimatedLoginAtmosphere(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    GlassRibbonsBackground(
        modifier = modifier,
        palette = CineBlueGlassRibbonsPalette,
        content = content,
    )
}

/**
 * Minimalist frosted dark-blue glass card inspired by the reference login sheet:
 * large 30dp corners, soft translucent dark glass letting the animated ribbons glow through,
 * and a crisp hairline perimeter stroke.
 */
@Composable
internal fun GlassAuthCard(
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardShape = RoundedCornerShape(30.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(GlassCardFillTop, GlassCardFillBottom),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        GlassCardBorderTop,
                        Color.White.copy(alpha = 0.08f),
                        GlassCardBorderBottom,
                    ),
                ),
                shape = cardShape,
            )
            .padding(
                horizontal = (22f * scale).coerceIn(18f, 28f).dp,
                vertical = (26f * scale).coerceIn(22f, 32f).dp,
            ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

/**
 * Segmented dark-glass pill switcher clearly separating the Payment screen and Login screen.
 */
@Composable
internal fun GlassAuthScreenSwitcher(
    isLoginSelected: Boolean,
    onSelectPayment: () -> Unit,
    onSelectLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(pillShape)
            .background(Color(0xFF060B16).copy(alpha = 0.78f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), pillShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassSwitcherTab(
            label = "Pagamento",
            selected = !isLoginSelected,
            onClick = onSelectPayment,
            modifier = Modifier.weight(1f),
        )
        GlassSwitcherTab(
            label = "Login",
            selected = isLoginSelected,
            onClick = onSelectLogin,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun GlassSwitcherTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) AuthAccentBlue else Color.Transparent,
        animationSpec = tween(220),
        label = "switcherBg",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else AuthTextSecondary,
        animationSpec = tween(220),
        label = "switcherText",
    )
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = textColor,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.5.sp,
            ),
            maxLines = 1,
        )
    }
}

/**
 * Pill-shaped frosted-glass input modeled after the reference design:
 * small muted floating label over crisp white text, full-pill click-to-focus with zero
 * semantics interference on BasicTextField, and optional trailing circular arrow or icon.
 */
@Composable
internal fun GlassPillInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    scale: Float,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    readOnly: Boolean = false,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onPasswordVisibilityToggle: () -> Unit = {},
    trailingActionEnabled: Boolean = false,
    trailingActionLoading: Boolean = false,
    onTrailingActionClick: (() -> Unit)? = null,
    focusRequester: FocusRequester = remember { FocusRequester() },
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    var isFocused by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current

    val bgColor by animateColorAsState(
        targetValue = if (isFocused) GlassPillFocusedSurface else GlassPillSurface,
        animationSpec = tween(200),
        label = "pillFieldBg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> AuthAccentBlueSoft.copy(alpha = 0.80f)
            readOnly -> AuthAccentBlueBright.copy(alpha = 0.55f)
            else -> GlassPillBorder
        },
        animationSpec = tween(200),
        label = "pillFieldBorder",
    )
    val labelColor by animateColorAsState(
        targetValue = if (isFocused) AuthAccentBlueSoft else AuthTextSecondary,
        animationSpec = tween(200),
        label = "pillFieldLabel",
    )

    val pillShape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height((60f * scale).coerceIn(56f, 68f).dp)
            .clip(pillShape)
            .background(bgColor)
            .border(
                width = if (isFocused) 1.3.dp else 1.dp,
                color = borderColor,
                shape = pillShape,
            )
            .pointerInput(readOnly) {
                if (!readOnly) {
                    detectTapGestures {
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    }
                }
            }
            .padding(
                start = (20f * scale).dp,
                end = if (onTrailingActionClick != null) 10.dp else (16f * scale).dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size((18f * scale).dp),
                tint = if (isFocused || readOnly) AuthAccentBlueSoft else AuthTextMuted,
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            if (value.isNotEmpty() && label.isNotBlank()) {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = labelColor,
                        fontSize = (11f * scale).sp,
                        lineHeight = (13f * scale).sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { isFocused = it.isFocused },
                readOnly = readOnly,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = AuthTextPrimary,
                    fontSize = (15.5f * scale).sp,
                    lineHeight = (20f * scale).sp,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(AuthAccentBlueSoft),
                visualTransformation = if (isPassword && !passwordVisible) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    color = AuthTextMuted,
                                    fontSize = (15f * scale).sp,
                                    lineHeight = (20f * scale).sp,
                                    fontWeight = FontWeight.Normal,
                                ),
                            )
                        }
                        innerTextField()
                    }
                },
            )
        }

        if (isPassword) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPasswordVisibilityToggle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size((19f * scale).dp),
                    tint = if (isFocused) AuthAccentBlueSoft else AuthTextSecondary,
                )
            }
        }

        if (onTrailingActionClick != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size((40f * scale).coerceIn(38f, 46f).dp)
                    .clip(CircleShape)
                    .background(
                        if (trailingActionEnabled) {
                            Brush.linearGradient(
                                colors = listOf(AuthAccentBlueBright, AuthAccentBlue),
                            )
                        } else {
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.09f),
                                    Color.White.copy(alpha = 0.06f),
                                ),
                            )
                        },
                    )
                    .clickable(enabled = trailingActionEnabled && !trailingActionLoading) {
                        onTrailingActionClick()
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (trailingActionLoading) {
                    NuvioLoadingIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size((18f * scale).dp),
                        tint = if (trailingActionEnabled) Color.White else AuthTextMuted,
                    )
                }
            }
        }
    }
}

/**
 * Pill-shaped action button inspired by the reference UI ("Continue with ... ->"),
 * featuring a dark glass pill surface, optional left icon, crisp centered/aligned label,
 * and a circular right arrow badge (filled cobalt blue when primary, dark glass outline when secondary).
 */
@Composable
internal fun GlassPillActionRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    scale: Float = 1f,
    primary: Boolean = false,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null,
) {
    val pillShape = RoundedCornerShape(999.dp)
    val containerColor = if (primary) GlassPrimaryPillSurface else GlassPillSurface
    val borderColor = when {
        !enabled -> Color.White.copy(alpha = 0.08f)
        primary -> GlassPrimaryPillBorder
        else -> GlassPillBorder
    }

    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = pillShape,
        border = BorderStroke(1.dp, borderColor),
        contentPadding = PaddingValues(start = 18.dp, end = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = AuthTextPrimary,
            disabledContainerColor = containerColor.copy(alpha = 0.55f),
            disabledContentColor = AuthTextPrimary.copy(alpha = 0.60f),
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size((19f * scale).dp),
                    tint = if (primary) AuthAccentBlueSoft else AuthTextPrimary.copy(alpha = 0.88f),
                )
            }
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = (14.5f * scale).sp,
                    lineHeight = (20f * scale).sp,
                    fontWeight = if (primary) FontWeight.Bold else FontWeight.SemiBold,
                    color = AuthTextPrimary,
                ),
                textAlign = if (leadingIcon == null) TextAlign.Center else TextAlign.Start,
            )
            Box(
                modifier = Modifier
                    .size((36f * scale).coerceIn(34f, 42f).dp)
                    .clip(CircleShape)
                    .background(
                        if (primary) {
                            Brush.linearGradient(
                                colors = listOf(AuthAccentBlueBright, AuthAccentBlue),
                            )
                        } else {
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.09f),
                                    Color.White.copy(alpha = 0.05f),
                                ),
                            )
                        },
                    )
                    .border(
                        width = 1.dp,
                        color = if (primary) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.14f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isLoading) {
                    NuvioLoadingIndicator(
                        modifier = Modifier.size(16.dp * scale),
                        color = Color.White,
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size((17f * scale).dp),
                        tint = if (primary) Color.White else AuthTextSecondary,
                    )
                }
            }
        }
    }
}

/**
 * Dedicated Login / Create Account / Free Trial card following the minimalist frosted-glass
 * pill aesthetic over the dark-blue Glass Ribbons background.
 */
@Composable
internal fun AnimatedSignInCard(
    priceLabel: String,
    verifiedPaidEmail: String?,
    isSignUp: Boolean,
    email: String,
    password: String,
    passwordVisible: Boolean,
    isLoading: Boolean,
    authError: String?,
    metrics: AuthFormMetrics,
    scale: Float,
    headingStyle: TextStyle,
    subtitleStyle: TextStyle,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onPasswordVisibilityToggle: () -> Unit,
    onSubmit: () -> Unit,
    onToggleAuthMode: () -> Unit,
    onReturnToPaywall: () -> Unit,
    onEmailBoundsChange: (Rect) -> Unit,
    onPasswordBoundsChange: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    isTrialSignUp: Boolean = false,
    lockedTrialEmail: String? = null,
    referralCode: String = "",
    appliedReferralInfo: String? = null,
    referralError: String? = null,
    isValidatingReferral: Boolean = false,
    onReferralCodeChange: (String) -> Unit = {},
    onValidateReferralCode: () -> Unit = {},
) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing))
    }

    val passwordFocusRequester = remember { FocusRequester() }
    val referralFocusRequester = remember { FocusRequester() }
    val showReferralField = isSignUp && isTrialSignUp && lockedTrialEmail == null
    val emailReadOnly = verifiedPaidEmail != null || (isSignUp && isTrialSignUp && lockedTrialEmail != null)

    GlassAuthCard(
        modifier = modifier.graphicsLayer {
            val p = entrance.value
            alpha = p
            translationY = (1f - p) * 14.dp.toPx()
        },
        scale = scale,
    ) {
        AnimatedContent(
            targetState = Triple(isSignUp, verifiedPaidEmail != null, isTrialSignUp),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "cardHeading",
        ) { (signUp, _, trialMode) ->
            Text(
                text = when {
                    signUp && trialMode -> "Teste Grátis • 20 Dias"
                    signUp -> stringResource(Res.string.compose_auth_create_account)
                    else -> stringResource(Res.string.compose_auth_welcome_back)
                },
                style = headingStyle.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                ),
                color = AuthTextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(6.dp * scale))

        AnimatedContent(
            targetState = Triple(isSignUp, verifiedPaidEmail != null, isTrialSignUp),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "cardSubtitle",
        ) { (signUp, isVerified, trialMode) ->
            Text(
                text = when {
                    isVerified && signUp -> "Pagamento aprovado! Crie uma senha para o seu Gmail."
                    isVerified -> "Pagamento aprovado! Entre com a senha do seu Gmail."
                    signUp && trialMode -> "Cadastre seu Gmail para liberar 20 dias grátis neste aparelho."
                    signUp -> "Informe o mesmo Gmail usado no pagamento PIX do site."
                    else -> stringResource(Res.string.compose_auth_sign_in_subtitle)
                },
                style = subtitleStyle,
                color = AuthTextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (verifiedPaidEmail != null) {
            Spacer(modifier = Modifier.height(14.dp * scale))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = AuthAccentBlue.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, AuthAccentBlueSoft.copy(alpha = 0.36f)),
            ) {
                Text(
                    text = if (isSignUp) {
                        "✓ PIX de $priceLabel aprovado! Crie sua conta com o Gmail $verifiedPaidEmail."
                    } else {
                        "✓ PIX já aprovado para $verifiedPaidEmail! Entre com sua senha abaixo."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color(0xFFBFDBFE),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (12f * scale).sp,
                        lineHeight = (17f * scale).sp,
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        } else if (isTrialSignUp || (isSignUp && lockedTrialEmail != null)) {
            Spacer(modifier = Modifier.height(14.dp * scale))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = AuthAccentBlue.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AuthAccentBlueSoft.copy(alpha = 0.32f)),
            ) {
                Text(
                    text = if (lockedTrialEmail != null) {
                        "🔒 Aparelho vinculado ao Gmail $lockedTrialEmail (1 conta de teste grátis por aparelho)."
                    } else {
                        "🎁 Teste Grátis de 20 Dias: cadastre seu Gmail verdadeiro. Após 20 dias, o pagamento de $priceLabel usa este mesmo Gmail."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color(0xFFBFDBFE),
                        fontWeight = FontWeight.Medium,
                        fontSize = (12f * scale).sp,
                        lineHeight = (17f * scale).sp,
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp * scale))

        // Email pill input
        GlassPillInputField(
            value = email,
            onValueChange = onEmailChange,
            label = stringResource(Res.string.compose_auth_email),
            placeholder = when {
                isSignUp && isTrialSignUp -> "Seu Gmail (@gmail.com) para o Teste Grátis"
                isSignUp -> "Gmail usado na compra PIX"
                else -> stringResource(Res.string.compose_auth_email)
            },
            leadingIcon = Icons.Rounded.Email,
            scale = scale,
            readOnly = emailReadOnly,
            modifier = Modifier.onGloballyPositioned { coordinates ->
                onEmailBoundsChange(coordinates.boundsInRoot())
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(
                onNext = { passwordFocusRequester.requestFocus() },
            ),
        )

        Spacer(modifier = Modifier.height(12.dp * scale))

        // Password pill input
        GlassPillInputField(
            value = password,
            onValueChange = onPasswordChange,
            label = stringResource(Res.string.compose_auth_password),
            placeholder = stringResource(Res.string.compose_auth_password),
            leadingIcon = Icons.Rounded.Lock,
            scale = scale,
            isPassword = true,
            passwordVisible = passwordVisible,
            onPasswordVisibilityToggle = onPasswordVisibilityToggle,
            focusRequester = passwordFocusRequester,
            modifier = Modifier.onGloballyPositioned { coordinates ->
                onPasswordBoundsChange(coordinates.boundsInRoot())
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password,
                imeAction = if (showReferralField) ImeAction.Next else ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onNext = { referralFocusRequester.requestFocus() },
                onDone = { onSubmit() },
            ),
        )

        if (showReferralField) {
            Spacer(modifier = Modifier.height(12.dp * scale))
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
                        placeholder = "Código de indicação (opcional • 50% OFF)",
                        leadingIcon = Icons.Rounded.CardGiftcard,
                        scale = scale,
                        focusRequester = referralFocusRequester,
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
                Spacer(modifier = Modifier.height(8.dp * scale))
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
                Spacer(modifier = Modifier.height(8.dp * scale))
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

        authError?.let { errorText ->
            Spacer(modifier = Modifier.height(12.dp * scale))
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.error,
                    fontSize = (12.5f * scale).sp,
                    lineHeight = (17.5f * scale).sp,
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(18.dp * scale))

        // Primary submit pill with glowing cobalt circular arrow
        GlassPillActionRow(
            text = when {
                isSignUp && isTrialSignUp -> "Ativar Teste Grátis de 20 Dias"
                isSignUp && verifiedPaidEmail != null -> "Criar Conta Principal (Host)"
                isSignUp -> stringResource(Res.string.compose_auth_create_account)
                else -> stringResource(Res.string.compose_auth_sign_in)
            },
            primary = true,
            isLoading = isLoading,
            enabled = !isLoading,
            height = metrics.primaryHeight,
            scale = scale,
            onClick = onSubmit,
        )

        Spacer(modifier = Modifier.height(18.dp * scale))

        AuthDivider(scale = scale)

        Spacer(modifier = Modifier.height(18.dp * scale))

        // Secondary pill linking to the separate Payment screen
        GlassPillActionRow(
            text = "← Voltar para a Tela de Pagamento PIX ($priceLabel)",
            leadingIcon = Icons.Rounded.CreditCard,
            primary = false,
            enabled = !isLoading,
            height = metrics.secondaryHeight,
            scale = scale,
            onClick = onReturnToPaywall,
        )

        Spacer(modifier = Modifier.height(20.dp * scale))

        AuthModeToggle(
            isSignUp = isSignUp,
            scale = scale,
            onToggleAuthMode = onToggleAuthMode,
        )

        Spacer(modifier = Modifier.height(10.dp * scale))

        Text(
            text = stringResource(Res.string.compose_auth_store_locally),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodySmall.copy(
                color = AuthTextMuted,
                fontSize = (11.5f * scale).sp,
                lineHeight = (16f * scale).sp,
                fontWeight = FontWeight.Normal,
            ),
            textAlign = TextAlign.Center,
        )
    }
}
