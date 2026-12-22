package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ScheduleSend
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.notifications.AutoReminderChannel
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.formatInr
import com.example.ui.theme.AiAccentIndigo
import com.example.ui.theme.AiBadgeBg
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OnErrorContainerLight
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.OnSoftSlateBadge
import com.example.ui.theme.SoftMintBadge
import com.example.ui.theme.SoftSlateBadge
import com.example.ui.theme.WhatsAppGreenAccent
import com.example.util.PlatformActions

@Composable
internal fun OverdueAutoReminderCard(
    enabled: Boolean,
    preferredChannel: AutoReminderChannel,
    overdueFlats: List<FlatUnit>,
    sentFlatIds: Set<String>,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectChannel: (AutoReminderChannel) -> Unit,
    onOpenQueue: () -> Unit
) {
    val pendingOverdueCount = overdueFlats.count { it.id !in sentFlatIds }
    val hasPendingOverdue = enabled && pendingOverdueCount > 0

    ElevatedLedgerCard(
        accentColor = if (hasPendingOverdue) ErrorRed else MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bills_auto_overdue_reminder_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (hasPendingOverdue) ErrorContainerLight else AiBadgeBg,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ScheduleSend,
                                contentDescription = "Auto rent reminder after 5th",
                                tint = if (hasPendingOverdue) ErrorRed else AiAccentIndigo,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Auto Reminder After 5th",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (enabled) {
                                "Triggers after 5th due date expires via ${preferredChannel.label}"
                            } else {
                                "Paused • Enable to auto-remind unpaid tenants after 5th"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("bills_auto_overdue_toggle")
                )
            }

            if (enabled) {
                // Preferred Channel Selector: WhatsApp or Messages (SMS)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChannelChoicePill(
                        label = "WhatsApp",
                        selected = preferredChannel == AutoReminderChannel.WHATSAPP,
                        activeContainer = SoftMintBadge,
                        activeContent = WhatsAppGreenAccent,
                        onClick = { onSelectChannel(AutoReminderChannel.WHATSAPP) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auto_reminder_channel_whatsapp")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    ChannelChoicePill(
                        label = "Messages (SMS)",
                        selected = preferredChannel == AutoReminderChannel.SMS,
                        activeContainer = AiBadgeBg,
                        activeContent = AiAccentIndigo,
                        onClick = { onSelectChannel(AutoReminderChannel.SMS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auto_reminder_channel_sms")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                if (overdueFlats.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (pendingOverdueCount > 0) ErrorContainerLight else SoftMintBadge,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (pendingOverdueCount > 0) {
                                    "$pendingOverdueCount unpaid tenant(s) past 5th due date"
                                } else {
                                    "All ${overdueFlats.size} overdue reminder(s) sent this month"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (pendingOverdueCount > 0) OnErrorContainerLight else OnMintFixed,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Button(
                        onClick = onOpenQueue,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("bills_open_overdue_queue_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (preferredChannel == AutoReminderChannel.WHATSAPP) {
                                WhatsAppGreenAccent
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = if (preferredChannel == AutoReminderChannel.WHATSAPP) {
                                Icons.AutoMirrored.Rounded.Send
                            } else {
                                Icons.Rounded.Sms
                            },
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (pendingOverdueCount > 0) {
                                "Send Auto Reminders via ${preferredChannel.label} ($pendingOverdueCount)"
                            } else {
                                "Review Overdue Reminders (${overdueFlats.size})"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SoftSlateBadge,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Armed • When the 5th due date expires, unpaid tenants will automatically trigger ${preferredChannel.label} alerts & reminders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSoftSlateBadge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelChoicePill(
    label: String,
    selected: Boolean,
    activeContainer: Color,
    activeContent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) activeContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) activeContent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides if (selected) activeContent else MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                icon()
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun OverdueReminderQueueDialog(
    property: PropertyConfig,
    overdueFlats: List<FlatUnit>,
    sentFlatIds: Set<String>,
    preferredChannel: AutoReminderChannel,
    onSendReminder: (FlatUnit, String) -> Unit,
    onDismiss: () -> Unit
) {
    val nextUnsent = overdueFlats.firstOrNull { it.id !in sentFlatIds }
    val preferredChannelKey = if (preferredChannel == AutoReminderChannel.SMS) "SMS" else "WhatsApp"

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("overdue_reminder_queue_dialog"),
        icon = {
            Surface(
                shape = CircleShape,
                color = ErrorContainerLight,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = "Overdue auto reminders",
                        tint = ErrorRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        },
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Past-5th Auto Reminders",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${overdueFlats.size} unpaid tenant(s) • Short Total Due text",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (nextUnsent != null) {
                    Button(
                        onClick = { onSendReminder(nextUnsent, preferredChannelKey) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("overdue_send_next_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (preferredChannel == AutoReminderChannel.WHATSAPP) {
                                WhatsAppGreenAccent
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = if (preferredChannel == AutoReminderChannel.WHATSAPP) {
                                Icons.AutoMirrored.Rounded.Send
                            } else {
                                Icons.Rounded.Sms
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Send Next: ${nextUnsent.flatNumber} via ${preferredChannel.label}",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    overdueFlats.forEach { flat ->
                        val isSent = flat.id in sentFlatIds
                        val dueAmount = if (flat.effectivePendingAmount > 0L) {
                            flat.effectivePendingAmount
                        } else {
                            flat.totalPayableBill
                        }
                        val previewLine = PlatformActions.buildRentReminderMessageText(property, flat)

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSent) SoftMintBadge.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                if (isSent) OnMintFixed.copy(alpha = 0.28f) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} • ${flat.tenantName.ifBlank { "Tenant" }}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Total Due: ${formatInr(dueAmount)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ErrorRed
                                        )
                                    }
                                    if (isSent) {
                                        Surface(
                                            shape = CircleShape,
                                            color = SoftMintBadge
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "Reminder sent",
                                                    tint = OnMintFixed,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "Sent",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = OnMintFixed
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = previewLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onSendReminder(flat, "WhatsApp") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("overdue_send_whatsapp_${flat.flatNumber}"),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, WhatsAppGreenAccent.copy(alpha = 0.6f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = WhatsAppGreenAccent)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("WhatsApp", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                    FilledTonalButton(
                                        onClick = { onSendReminder(flat, "SMS") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("overdue_send_sms_${flat.flatNumber}"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Sms,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Messages", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("overdue_queue_close_button")
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}
