package app.tela.sms.ui.contact

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tela.sms.data.Conversation
import app.tela.sms.telephony.SimInfo
import app.tela.sms.ui.components.CategoryBadge
import app.tela.sms.ui.components.TelaAvatar

/**
 * A local contact card for a conversation. It never writes to the system contacts
 * app; the per-contact SIM choice only affects messages Tela sends from this chat.
 */
@Composable
fun ContactCardDialog(
    conversation: Conversation,
    activeSims: List<SimInfo>,
    contactSim: Int?,
    isTrusted: Boolean,
    reputation: app.tela.sms.telephony.SenderReputation? = null,
    onTrustSender: () -> Unit,
    onBlockSender: () -> Unit,
    onSetSim: (Int) -> Unit,
    onClearSim: () -> Unit,
    onOpenDnd: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val incomingCount = conversation.messages.count { !it.isOutgoing }
    val outgoingCount = conversation.messages.count { it.isOutgoing }
    val mmsCount = conversation.messages.count { it.isMms }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TelaAvatar(
                    initials = conversation.initials,
                    colorIndex = conversation.avatarColorIndex,
                    size = 42.dp,
                    photoUri = conversation.contactPhotoUri,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = conversation.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                    )
                    Text(
                        text = conversation.address.ifBlank { "No phone number" },
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryBadge(category = conversation.category, showIcon = false)
                    if (isTrusted) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = scheme.secondaryContainer,
                            contentColor = scheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = "Trusted",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                ContactStatRow("Messages", "$incomingCount in • $outgoingCount out")
                if (mmsCount > 0) {
                    ContactStatRow("MMS", "$mmsCount picture / group message${if (mmsCount == 1) "" else "s"}")
                }
                ContactStatRow("Current SIM", conversation.simLabel)
                reputation?.let { rep ->
                    ContactStatRow(
                        "Your history",
                        "${rep.label} — ${rep.trustedCount} trusted, ${rep.blockedCount} blocked" +
                            if (rep.flaggedCount > 0) ", ${rep.flaggedCount} flagged" else "",
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Default SIM for new messages",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                if (activeSims.isEmpty()) {
                    Text(
                        text = "No active SIMs could be read. Tela will use the system default.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                } else {
                    val effective = contactSim ?: conversation.subscriptionId.takeIf { it >= 0 }
                    activeSims.forEach { sim ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = effective == sim.subscriptionId,
                                onClick = { onSetSim(sim.subscriptionId) },
                            )
                            Text(
                                text = sim.label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (contactSim != null) {
                        TextButton(
                            onClick = onClearSim,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp),
                        ) {
                            Text("Follow thread / default SIM")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenDnd()
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsPaused,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp).height(16.dp),
                    )
                    Text("Contact DND / silence window")
                }
                TextButton(
                    onClick = {
                        onDismiss()
                        onTrustSender()
                    },
                    enabled = !isTrusted,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp).height(16.dp),
                    )
                    Text(if (isTrusted) "Already trusted" else "Trust sender")
                }
                TextButton(
                    onClick = {
                        onDismiss()
                        onBlockSender()
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = scheme.error,
                        modifier = Modifier.padding(end = 6.dp).height(16.dp),
                    )
                    Text("Block sender and delete thread", color = scheme.error)
                }
                Text(
                    text = "Tela does not edit your system contacts. SIM and DND choices stay encrypted on this phone.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}

@Composable
private fun ContactStatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}