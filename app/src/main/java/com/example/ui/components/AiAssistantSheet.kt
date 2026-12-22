package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ElectricMeter
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiActionExecutionStatus
import com.example.ai.AiAssistantUiState
import com.example.ai.AiChatMessage
import com.example.ai.AiLedgerAction
import com.example.ai.AiLedgerActionType
import com.example.ui.RentLedgerDashboardData
import com.example.ui.theme.AiAccentIndigo
import com.example.ui.theme.AiBadgeBg
import com.example.ui.theme.AiBorderGlow
import com.example.ui.theme.SoftMintBadge
import com.example.util.PlatformActions

private data class AiQuickChip(
    val label: String,
    val prompt: String,
    val prefillOnly: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RentLedgerAiAssistantSheet(
    data: RentLedgerDashboardData,
    assistantState: AiAssistantUiState,
    messages: List<AiChatMessage>,
    onSendPrompt: (String) -> Unit,
    onClearConversation: () -> Unit,
    onCopyFeedback: (String) -> Unit,
    onDismiss: () -> Unit,
    autoApplyActions: Boolean = true,
    onToggleAutoApply: (Boolean) -> Unit = {},
    onExecuteAction: (messageId: String, actionId: String) -> Unit = { _, _ -> },
    onRetryLastPrompt: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var promptText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val isBusy = assistantState is AiAssistantUiState.Loading ||
        assistantState is AiAssistantUiState.Streaming

    LaunchedEffect(messages.size, messages.lastOrNull()?.text, messages.lastOrNull()?.actions) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val sampleUnitLabel = remember(data.flats) {
        val firstOccupied = data.flats.firstOrNull { it.tenantName.isNotBlank() }
        if (firstOccupied != null) {
            "${firstOccupied.unitCategoryEnum.unitPrefix} ${firstOccupied.flatNumber}"
        } else {
            "Flat 101"
        }
    }

    val quickChips = remember(data.activeProperty.cycleMonth, sampleUnitLabel) {
        listOf(
            AiQuickChip(
                label = "+ Common Current Bill",
                prompt = "Add common current bill of ₹3,000 split equally for residential flats and log expense",
                prefillOnly = true
            ),
            AiQuickChip(
                label = "+ Log Expense",
                prompt = "Log maintenance expense of ₹1,200 for water motor repair paid via UPI",
                prefillOnly = true
            ),
            AiQuickChip(
                label = "+ Record Rent",
                prompt = "Record rent payment of ₹15,000 received from $sampleUnitLabel via UPI",
                prefillOnly = true
            ),
            AiQuickChip(
                label = "+ Update Meter",
                prompt = "Update $sampleUnitLabel electricity meter previous 1200 current 1380 water bill ₹300",
                prefillOnly = true
            ),
            AiQuickChip(
                label = "+ Add Tenant / Shop",
                prompt = "Add residential Flat 205 tenant Kiran Reddy monthly rent ₹18,000 deposit ₹36,000",
                prefillOnly = true
            ),
            AiQuickChip(
                label = "+ Log Repair",
                prompt = "Log urgent plumbing repair for $sampleUnitLabel leaking pipe estimated ₹800",
                prefillOnly = true
            ),
            AiQuickChip(
                label = "Summarize ${data.activeProperty.cycleMonth}",
                prompt = "Give me a concise financial summary of collections, expenses, net margin, and top action items for ${data.activeProperty.cycleMonth}.",
                prefillOnly = false
            )
        )
    }

    val submitCurrentPrompt: () -> Unit = {
        val query = promptText.trim()
        if (query.isNotEmpty() && !isBusy) {
            promptText = ""
            onSendPrompt(query)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, AiBorderGlow),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(aiSurfaceBrush())
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AiBadgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = AiAccentIndigo,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.ai_assistant_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${data.activeProperty.name} • ${data.activeProperty.cycleMonth}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Auto-apply toggle pill
                        Surface(
                            shape = CircleShape,
                            color = if (autoApplyActions) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = BorderStroke(
                                1.dp,
                                if (autoApplyActions) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onToggleAutoApply(!autoApplyActions) }
                                .testTag("ai_auto_apply_toggle")
                        ) {
                            Text(
                                text = if (autoApplyActions) "Auto-apply ON" else "Review first",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (autoApplyActions) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        if (messages.isNotEmpty()) {
                            IconButton(
                                onClick = onClearConversation,
                                modifier = Modifier.testTag("ai_clear_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Clear conversation",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("ai_close_sheet_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close AI assistant"
                            )
                        }
                    }
                }
            }

            // Quick Action & Insight Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickChips.forEachIndexed { index, chip ->
                    Surface(
                        shape = CircleShape,
                        color = if (chip.prefillOnly) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            SoftMintBadge.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(1.dp, AiBorderGlow),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !isBusy) {
                                if (chip.prefillOnly) {
                                    promptText = chip.prompt
                                } else {
                                    onSendPrompt(chip.prompt)
                                }
                            }
                            .testTag("ai_quick_prompt_$index")
                    ) {
                        Text(
                            text = chip.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Full-Height Non-Nested Scrollable Conversation Area
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (messages.isEmpty()) {
                    LazyColumn(
                        contentPadding = PaddingValues(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(AiBadgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = AiAccentIndigo,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        item {
                            Text(
                                text = "Ask AI to update any ledger or analyze finances",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        item {
                            Text(
                                text = "Try commands like:\n" +
                                    "• \"Add common current bill ₹4,500 split equally for residential\"\n" +
                                    "• \"Log plumbing expense ₹1,200 via UPI to Raju\"\n" +
                                    "• \"Received ₹15,000 rent from $sampleUnitLabel via GPay\"\n" +
                                    "• \"Update $sampleUnitLabel meter prev 1200 curr 1380 water ₹300\"\n" +
                                    "• \"Add commercial Shop S-02 tenant Balaji Medicals rent ₹22,000\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_messages_list")
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            AiChatBubble(
                                message = msg,
                                isStreamingThis = isBusy &&
                                    !msg.isUser &&
                                    msg.id == messages.lastOrNull()?.id,
                                onCopy = {
                                    clipboardManager.setText(AnnotatedString(msg.text))
                                    onCopyFeedback("Copied AI response to clipboard")
                                },
                                onShare = {
                                    PlatformActions.sharePlainText(
                                        context = context,
                                        title = "Share Rent Hisab AI Note",
                                        message = msg.text
                                    )
                                },
                                onExecuteAction = { actionId ->
                                    onExecuteAction(msg.id, actionId)
                                },
                                onRetry = onRetryLastPrompt
                            )
                        }
                    }
                }
            }

            if (assistantState is AiAssistantUiState.Error) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_error_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "AI request error",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = assistantState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRetryLastPrompt,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("ai_error_banner_retry")
                        ) {
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Input Row with IME Send support
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = { Text("Add bill, log expense, record rent, or ask...") },
                    maxLines = 3,
                    enabled = !isBusy,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitCurrentPrompt() }),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input")
                )

                FilledIconButton(
                    onClick = submitCurrentPrompt,
                    enabled = !isBusy && promptText.isNotBlank(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("ai_send_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send prompt to Gemini"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiChatBubble(
    message: AiChatMessage,
    isStreamingThis: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onExecuteAction: (String) -> Unit,
    onRetry: () -> Unit
) {
    val bgColor = when {
        message.isUser -> MaterialTheme.colorScheme.primary
        message.isError -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val textColor = when {
        message.isUser -> MaterialTheme.colorScheme.onPrimary
        message.isError -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = bgColor,
            border = if (!message.isUser && !message.isError) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(if (message.isUser) 0.88f else 0.98f)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (message.text.isBlank() && isStreamingThis) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Gemini is processing your ledger request...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor
                    )
                }

                // Ledger Action Cards attached to this AI reply
                if (!message.isUser && message.actions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        message.actions.forEach { action ->
                            AiLedgerActionCard(
                                action = action,
                                onApplyClick = { onExecuteAction(action.id) }
                            )
                        }
                    }
                }

                if (!message.isUser && message.isError && !isStreamingThis) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onRetry,
                            modifier = Modifier.testTag("ai_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Retry request",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Retry", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                if (!message.isUser && !message.isError && !isStreamingThis && message.text.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onCopy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy response",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = onShare,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share response",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Share", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiLedgerActionCard(
    action: AiLedgerAction,
    onApplyClick: () -> Unit
) {
    val containerColor = when (action.status) {
        AiActionExecutionStatus.APPLIED -> SoftMintBadge.copy(alpha = 0.55f)
        AiActionExecutionStatus.FAILED -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when (action.status) {
        AiActionExecutionStatus.APPLIED -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
        AiActionExecutionStatus.FAILED -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
        else -> AiBorderGlow
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_action_card_${action.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = iconForActionType(action.type),
                    contentDescription = null,
                    tint = if (action.status == AiActionExecutionStatus.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = action.type.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = action.summary,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (action.detail.isNotBlank()) {
                        Text(
                            text = action.detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            when (action.status) {
                AiActionExecutionStatus.EXECUTING -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Saving to ledger...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                AiActionExecutionStatus.APPLIED -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Applied to ledger",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = action.resultMessage.ifBlank { "Applied to ledger" },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                AiActionExecutionStatus.FAILED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Action failed",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = action.resultMessage.ifBlank { "Failed to apply update" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        TextButton(
                            onClick = onApplyClick,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("ai_action_retry_${action.id}")
                        ) {
                            Text("Retry", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                AiActionExecutionStatus.PENDING -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = onApplyClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("ai_action_apply_${action.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Apply to Ledger", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

private fun iconForActionType(type: AiLedgerActionType): ImageVector = when (type) {
    AiLedgerActionType.ADD_COMMON_CURRENT_BILL -> Icons.Rounded.Bolt
    AiLedgerActionType.ADD_EXPENSE -> Icons.AutoMirrored.Rounded.ReceiptLong
    AiLedgerActionType.COLLECT_RENT_PAYMENT -> Icons.Rounded.AccountBalanceWallet
    AiLedgerActionType.UPDATE_FLAT_METER -> Icons.Rounded.ElectricMeter
    AiLedgerActionType.ADD_OR_UPDATE_UNIT -> Icons.Rounded.Apartment
    AiLedgerActionType.ADD_MAINTENANCE_REQUEST -> Icons.Rounded.Build
    AiLedgerActionType.GENERATE_CYCLE_BILLS -> Icons.Rounded.CalendarMonth
    AiLedgerActionType.UPDATE_PROPERTY_SETTINGS -> Icons.Rounded.Settings
}
