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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.features.addons.AdultContentPolicy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdultCpfVerificationDialog(
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (cpf: String, day: Int, month: Int, year: Int) -> Unit,
) {
    var cpfInput by remember { mutableStateOf("") }
    var dayInput by remember { mutableStateOf("") }
    var monthInput by remember { mutableStateOf("") }
    var yearInput by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val displayError = localError ?: errorMessage

    BasicAlertDialog(onDismissRequest = { if (!isSubmitting) onDismiss() }) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF0A1429),
            border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.38f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = Color(0xFF60A5FA),
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "Verificação de Idade (+18)",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }

                Text(
                    text = "Os 3 addons e catálogos +18 permanecem 100% ocultos na Home e na Busca até você confirmar maioridade (+18) com CPF e data de nascimento.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color(0xFFCBD5E1),
                        lineHeight = 18.sp,
                    ),
                )

                // LGPD zero-leakage security notice
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0F2E24).copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.35f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp),
                        )
                        Text(
                            text = "Proteção anti-vazamento: seu CPF e data de nascimento NÃO ficam armazenados em texto puro no banco nem no aparelho — apenas um hash criptográfico irreversível confirma a maioridade.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFFD1FAE5),
                                lineHeight = 16.sp,
                            ),
                        )
                    }
                }

                // CPF input
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "CPF (11 dígitos)",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color(0xFF93C5FD),
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        if (cpfInput.isNotEmpty()) {
                            Text(
                                text = AdultContentPolicy.formatCpfDisplay(cpfInput),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color(0xFF94A3B8),
                                ),
                            )
                        }
                    }
                    NumericDialogField(
                        value = cpfInput,
                        onValueChange = { raw ->
                            cpfInput = raw.filter(Char::isDigit).take(11)
                            localError = null
                        },
                        placeholder = "Somente números (ex: 12345678900)",
                        imeAction = ImeAction.Next,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Birthdate inputs: Day / Month / Year
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Data de Nascimento (deve conferir com o CPF)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color(0xFF93C5FD),
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Dia",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF94A3B8)),
                            )
                            NumericDialogField(
                                value = dayInput,
                                onValueChange = { raw ->
                                    dayInput = raw.filter(Char::isDigit).take(2)
                                    localError = null
                                },
                                placeholder = "DD",
                                imeAction = ImeAction.Next,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Mês",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF94A3B8)),
                            )
                            NumericDialogField(
                                value = monthInput,
                                onValueChange = { raw ->
                                    monthInput = raw.filter(Char::isDigit).take(2)
                                    localError = null
                                },
                                placeholder = "MM",
                                imeAction = ImeAction.Next,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Column(modifier = Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Ano",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF94A3B8)),
                            )
                            NumericDialogField(
                                value = yearInput,
                                onValueChange = { raw ->
                                    yearInput = raw.filter(Char::isDigit).take(4)
                                    localError = null
                                },
                                placeholder = "AAAA",
                                imeAction = ImeAction.Done,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                if (!displayError.isNullOrBlank()) {
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color(0xFFFCA5A5),
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSubmitting,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    ) {
                        Text(
                            text = "Cancelar",
                            color = Color(0xFFCBD5E1),
                        )
                    }
                    Button(
                        onClick = {
                            val cpfRes = AdultContentPolicy.validateBrazilianCpfMath(cpfInput)
                            if (!cpfRes.isValid) {
                                localError = cpfRes.errorMessage
                                return@Button
                            }
                            val day = dayInput.toIntOrNull()
                            val month = monthInput.toIntOrNull()
                            val year = yearInput.toIntOrNull()
                            if (day == null || month == null || year == null) {
                                localError = "Preencha dia, mês e ano de nascimento completos."
                                return@Button
                            }
                            val dobRes = AdultContentPolicy.validateBirthDateAndAge18(
                                day = day,
                                month = month,
                                year = year,
                            )
                            if (!dobRes.isValid) {
                                localError = dobRes.errorMessage
                                return@Button
                            }
                            localError = null
                            onSubmit(cpfRes.digits, day, month, year)
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier.weight(1.3f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2563EB),
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(
                            text = if (isSubmitting) "Validando..." else "Confirmar +18",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NumericDialogField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0F1D3A))
            .border(1.dp, Color(0xFF60A5FA).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                detectTapGestures {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                }
            }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                autoCorrectEnabled = false,
                imeAction = imeAction,
            ),
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
            ),
            cursorBrush = SolidColor(Color(0xFF60A5FA)),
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
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B),
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}
