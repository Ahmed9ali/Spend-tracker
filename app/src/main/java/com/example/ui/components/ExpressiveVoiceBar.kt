package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.model.ExpenseEntity
import com.example.ui.AutoSavedBanner
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.FormatUtils
import com.example.voice.SpeechUiState
import kotlin.math.sin

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveVoiceBar(
    speechState: SpeechUiState,
    continuousMode: Boolean,
    currencySymbol: String,
    lastAutoSaved: AutoSavedBanner?,
    hasMicPermission: Boolean,
    onMicClick: () -> Unit,
    onToggleContinuousMode: (Boolean) -> Unit,
    onSubmitNaturalText: (String) -> Unit,
    onUndoAutoSave: () -> Unit,
    onEditAutoSaved: (ExpenseEntity) -> Unit,
    onDismissBanner: () -> Unit,
    onDismissSpeechError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var typedInput by remember { mutableStateOf("") }
    val isListening = speechState is SpeechUiState.Listening

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ElevatedCard(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isListening) 0.45f else 0.22f),
                                MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                        ),
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        onClick = onMicClick,
                        shape = RoundedCornerShape(if (isListening) 18.dp else 28.dp),
                        color = if (isListening) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (isListening) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("voice_card_mic_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (isListening) "Stop listening" else "Speak expense",
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (isListening) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = when {
                                    isListening && continuousMode -> "Continuous list listening…"
                                    isListening -> "Listening…"
                                    !hasMicPermission -> "Tap mic to enable voice"
                                    else -> "Speak or type items"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = when (speechState) {
                                is SpeechUiState.Listening ->
                                    speechState.partialText.ifBlank { "Speak items and prices…" }
                                is SpeechUiState.Error -> speechState.message
                                SpeechUiState.Idle -> "Auto-parses items, qtys & prices"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (speechState is SpeechUiState.Error) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }

                    if (isListening) {
                        LoadingIndicator(
                            modifier = Modifier.size(36.dp),
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    } else if (speechState is SpeechUiState.Error) {
                        IconButton(onClick = onDismissSpeechError) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss speech notice",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        FilterChip(
                            selected = continuousMode,
                            onClick = { onToggleContinuousMode(!continuousMode) },
                            label = {
                                Text(
                                    text = "Loop",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = "Continuous voice list mode",
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier.testTag("continuous_voice_chip"),
                        )
                    }
                }

                AnimatedVisibility(visible = isListening) {
                    val rms = (speechState as? SpeechUiState.Listening)?.rmsLevel ?: 0.2f
                    val animatedRms by animateFloatAsState(targetValue = rms, label = "voice_rms")
                    val barColor = MaterialTheme.colorScheme.secondary
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp),
                    ) {
                        val bars = 24
                        val gap = size.width / (bars * 1.6f)
                        val barWidth = (size.width - gap * (bars - 1)) / bars
                        for (i in 0 until bars) {
                            val wave = (0.35f + 0.65f * kotlin.math.abs(sin(i * 0.55f + animatedRms * 5f)))
                            val heightFactor = (0.25f + animatedRms * 0.75f) * wave
                            val h = (size.height * heightFactor).coerceIn(4.dp.toPx(), size.height)
                            val top = (size.height - h) / 2f
                            drawRoundRect(
                                color = barColor.copy(alpha = 0.75f),
                                topLeft = Offset(i * (barWidth + gap), top),
                                size = Size(barWidth, h),
                                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = typedInput,
                        onValueChange = { typedInput = it },
                        placeholder = {
                            Text(
                                text = "e.g., 1 kg sugar 45 and 2 litre milk 60",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                val text = typedInput.trim()
                                if (text.isNotEmpty()) {
                                    onSubmitNaturalText(text)
                                    typedInput = ""
                                }
                            },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("natural_text_input"),
                    )

                    FilledTonalIconButton(
                        onClick = {
                            val text = typedInput.trim()
                            if (text.isNotEmpty()) {
                                onSubmitNaturalText(text)
                                typedInput = ""
                            }
                        },
                        enabled = typedInput.isNotBlank(),
                        modifier = Modifier.testTag("natural_text_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Parse and log expense",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = lastAutoSaved != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            lastAutoSaved?.let { banner ->
                val item = banner.primaryItem
                val qtyLabel = FormatUtils.formatQuantityUnit(item.quantity, item.unit)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (banner.savedIds.size > 1) {
                                    "Saved ${banner.savedIds.size} expenses"
                                } else {
                                    "Saved automatically"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            val detail = if (banner.savedIds.size > 1) {
                                "${banner.summaryText} • Total ${
                                    FormatUtils.formatCurrency(banner.totalCost, currencySymbol)
                                }"
                            } else {
                                buildString {
                                    append(banner.summaryText)
                                    if (qtyLabel != null) {
                                        append(" ($qtyLabel)")
                                    }
                                    append(" • ")
                                    append(FormatUtils.formatCurrency(item.cost, currencySymbol))
                                }
                            }
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFontFamily,
                            )
                        }
                        TextButton(onClick = onUndoAutoSave) {
                            Text("Undo")
                        }
                        if (banner.savedIds.size == 1) {
                            IconButton(onClick = { onEditAutoSaved(item) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit saved expense",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        IconButton(onClick = onDismissBanner) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss confirmation",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
