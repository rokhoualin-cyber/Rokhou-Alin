package com.example.ui.components

import com.example.ui.components.dpadKeyboardOnOk
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiChatMessage
import com.example.ai.SmartPreferenceEngine
import com.example.ai.SmartUserProfile
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.SoftGold

/**
 * Floating luminous pill button available across every section of the app so intelligence
 * is always one tap away, aware of the active screen, preferences, and subscription health.
 */
@Composable
fun FloatingSmartAiPill(
    hasIssueAlert: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spectral = LocalSpectralPalette.current
    val pillShape = RoundedCornerShape(50)
    Surface(
        color = Color.Transparent,
        shape = pillShape,
        shadowElevation = 10.dp,
        modifier = modifier
            .clip(pillShape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        RoyalBluePrimary.copy(alpha = 0.94f),
                        spectral.secondaryGlow.copy(alpha = 0.88f),
                        RoyalPurple.copy(alpha = 0.92f)
                    )
                )
            )
            .border(
                1.2.dp,
                Brush.horizontalGradient(
                    listOf(
                        if (hasIssueAlert) SoftGold else SkyBlueBright,
                        SoftGold.copy(alpha = 0.9f),
                        SkyBlueGlow
                    )
                ),
                pillShape
            )
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .testTag("global_ai_assistant_fab")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "المساعد الذكي ROKHOU AI",
                tint = SoftGold,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (hasIssueAlert) "تنبيه ذكي" else "اسأل AI",
                style = MaterialTheme.typography.labelLarge,
                color = SilverCrisp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/**
 * Contextual Smart Assistant Bottom Sheet accessible from every single section of the app.
 * Automatically shares current section context, learned user preferences, and live catalog health.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalAiAssistantSheet(
    sectionKey: String,
    profile: SmartUserProfile,
    messages: List<AiChatMessage>,
    isLoading: Boolean,
    errorMessage: String?,
    onSendPrompt: (sectionLabel: String, prompt: String) -> Unit,
    onClearChat: () -> Unit,
    onOpenFullAiHub: () -> Unit,
    onOpenSmartDoctor: () -> Unit,
    onDismiss: () -> Unit
) {
    val spectral = LocalSpectralPalette.current
    val sectionLabel = remember(sectionKey) { SmartPreferenceEngine.sectionDisplayNameAr(sectionKey) }
    val quickPrompts = remember(sectionKey) { SmartPreferenceEngine.sectionQuickPrompts(sectionKey) }
    var draft by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = RoyalCanvas,
        contentColor = SilverCrisp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header with section awareness & quick actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(RoyalBluePrimary, spectral.primaryGlow, RoyalPurple))
                            )
                            .border(1.dp, SoftGold.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = SoftGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "مساعد ROKHOU الذكي",
                            style = MaterialTheme.typography.titleMedium,
                            color = SilverCrisp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "يفهم الآن: $sectionLabel • ${profile.timeHabitLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyBlueGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (messages.isNotEmpty()) {
                        IconButton(onClick = onClearChat) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "مسح المحادثة",
                                tint = SilverMuted
                            )
                        }
                    }
                    IconButton(onClick = onOpenFullAiHub) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "فتح مركز الذكاء الكامل",
                            tint = SoftGold
                        )
                    }
                }
            }

            // Learned user insight strip
            RoyalGlassCard(
                highlightAccent = profile.issueSubsCount > 0,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = profile.smartHeadline,
                            style = MaterialTheme.typography.labelLarge,
                            color = SilverCrisp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = profile.smartDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (profile.issueSubsCount > 0) {
                        TextButton(onClick = onOpenSmartDoctor) {
                            Icon(Icons.Rounded.Healing, contentDescription = null, tint = SoftGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("فحص", color = SoftGold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Section-aware quick prompts
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickPrompts) { promptText ->
                    Surface(
                        color = RoyalBluePrimary.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .border(0.9.dp, SkyBlueGlow.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .heightIn(min = 48.dp)
                            .clickable(enabled = !isLoading) {
                                onSendPrompt(sectionLabel, promptText)
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = promptText,
                                style = MaterialTheme.typography.labelMedium,
                                color = SilverCrisp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Live conversation thread
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 270.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Text(
                            text = "اسألني أي شيء عن «$sectionLabel»، أو عن مكتبتك، أو عن مشكلة في اشتراك أو بث مباشر، وسأقترح عليك الحل المناسب فوراً.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMuted,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                } else {
                    items(messages.takeLast(8), key = { it.id }) { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                        ) {
                            RoyalGlassCard(
                                highlightAccent = !msg.isUser,
                                contentPadding = PaddingValues(12.dp),
                                modifier = Modifier.fillMaxWidth(0.90f)
                            ) {
                                if (msg.isStreaming && msg.text.isBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = SkyBlueGlow
                                        )
                                        Text("يفكّر المساعد الذكي...", color = SilverText, style = MaterialTheme.typography.bodySmall)
                                    }
                                } else {
                                    Text(
                                        text = msg.text,
                                        color = SilverCrisp,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftGold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // Input bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("اكتب سؤالك هنا...", color = SilverMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (draft.isNotBlank() && !isLoading) {
                                onSendPrompt(sectionLabel, draft.trim())
                                draft = ""
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SkyBlueBright,
                        unfocusedBorderColor = SilverBorder,
                        focusedTextColor = SilverCrisp,
                        unfocusedTextColor = SilverCrisp
                    ),
                    modifier = Modifier.dpadKeyboardOnOk()
                        .weight(1f)
                        .testTag("global_ai_input")
                )
                IconButton(
                    enabled = draft.isNotBlank() && !isLoading,
                    onClick = {
                        val toSend = draft.trim()
                        draft = ""
                        onSendPrompt(sectionLabel, toSend)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (draft.isNotBlank() && !isLoading) RoyalBluePrimary else RoyalBluePrimary.copy(alpha = 0.35f)
                        )
                        .testTag("global_ai_send_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "إرسال",
                        tint = SoftGold
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
