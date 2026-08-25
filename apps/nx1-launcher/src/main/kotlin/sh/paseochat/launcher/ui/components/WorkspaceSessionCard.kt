package sh.paseochat.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import sh.paseochat.launcher.model.AgentMode
import sh.paseochat.launcher.model.AgentSession
import sh.paseochat.launcher.model.AgentState
import sh.paseochat.launcher.model.PermOption
import sh.paseochat.launcher.model.PendingPermission
import sh.paseochat.launcher.model.PendingQuestion
import sh.paseochat.launcher.model.WorkspaceCard
import sh.paseochat.launcher.model.WorkspaceOption
import sh.paseochat.launcher.ui.rememberHaptics
import sh.paseochat.launcher.ui.theme.DoneContainerDark
import sh.paseochat.launcher.ui.theme.DoneContainerLight
import sh.paseochat.launcher.ui.theme.OnDoneDark
import sh.paseochat.launcher.ui.theme.OnDoneLight
import sh.paseochat.launcher.ui.theme.PaseoTheme

/**
 * One card per pinned workspace. The card surfaces the workspace's LEAD
 * agent (root of the agent hierarchy): its state colours the card, its
 * summary streams, its permissions gate, its mic talks. The sub-agent count
 * badge (bottom-left) shows how many other agents run in the workspace.
 * There is deliberately no archive action — the launcher has no archival
 * authority over workspaces.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WorkspaceSessionCard(
    card: WorkspaceCard,
    serverName: String,
    listening: Boolean = false,
    partialText: String = "",
    pendingTranscript: String? = null,
    onMicDown: () -> Unit = {},
    onMicUp: () -> Unit = {},
    onCycleMode: () -> Unit = {},
    onApprove: (String) -> Unit = {},
    onDeny: (String) -> Unit = {},
    onSelectOption: (String, PermOption) -> Unit = { _, _ -> },
    onAnswerQuestion: (String, Map<String, String>) -> Unit = { _, _ -> },
    onConfirmTranscript: () -> Unit = {},
    onCancelTranscript: () -> Unit = {},
    onOpenInPaseo: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val session = card.lead
    val meta = stateMeta(session?.state ?: AgentState.Idle)
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val borderColor = MaterialTheme.colorScheme.onSurface

    val modeDotColor = if (session?.mode == AgentMode.Plan) {
        Color(0xFFC9A227)
    } else {
        Color(0xFF666666)
    }

    val perms = session?.pendingPermissions.orEmpty()
    var permIndex by remember(session?.id) { mutableIntStateOf(0) }
    LaunchedEffect(perms.size) {
        if (permIndex >= perms.size) permIndex = 0
    }
    val currentPerm = perms.getOrNull(permIndex.coerceIn(0, maxOf(0, perms.lastIndex)))
    val isQuestionPerm = currentPerm?.kind == "question"
    var qIdx by remember(session?.id, currentPerm?.id) { mutableIntStateOf(0) }
    val questionAnswers = remember(session?.id, currentPerm?.id) { mutableStateMapOf<String, String>() }
    val currentQuestion = currentPerm?.questions?.getOrNull(qIdx)

    Box(modifier.fillMaxSize()) {
        Card(
            modifier = Modifier
                .fillMaxSize()
                .border(2.dp, borderColor, RoundedCornerShape(28.dp))
                .let { m ->
                    if (session == null) {
                        m
                    } else {
                        m.combinedClickable(
                            onClick = {
                                haptics.tick()
                                onOpenInPaseo()
                            },
                            onLongClick = {
                                haptics.longPress()
                                onCycleMode()
                            },
                        )
                    }
                },
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = meta.containerColor),
        ) {
            Column(Modifier.fillMaxHeight()) {
                Column(
                    Modifier
                        .fillMaxHeight()
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (session != null) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(modeDotColor)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            session?.title ?: card.workspace.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = meta.onContainerColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val workspaceName = card.workspace.rootPath.substringAfterLast('/').ifBlank { card.workspace.label }
                    val modelName = session?.model?.substringAfterLast('/') ?: ""
                    Text(
                        listOfNotNull(
                            serverName.ifBlank { null },
                            workspaceName.ifBlank { null },
                            modelName.ifBlank { null },
                        ).joinToString(" \u00b7 "),
                        style = MaterialTheme.typography.labelSmall,
                        color = meta.onContainerColor.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))

                    val contentScroll = rememberScrollState()
                    val followThresholdPx = with(density) { 48.dp.toPx() }
                    LaunchedEffect(session?.id, session?.summary, session?.userInput) {
                        if (contentScroll.maxValue - contentScroll.value <= followThresholdPx) {
                            contentScroll.animateScrollTo(contentScroll.maxValue)
                        }
                    }
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(contentScroll)
                    ) {
                        if (isQuestionPerm && currentQuestion != null) {
                            QuestionCard(
                                perm = currentPerm,
                                question = currentQuestion,
                                qIdx = qIdx,
                                onQIdx = { qIdx = it },
                                answers = questionAnswers,
                                onAnswer = onAnswerQuestion,
                                onContainerColor = meta.onContainerColor,
                                haptics = haptics,
                            )
                        } else if (currentPerm != null) {
                            PermissionCard(
                                perms = perms,
                                permIndex = permIndex,
                                onPermIndex = { permIndex = it },
                                currentPerm = currentPerm,
                                onApprove = onApprove,
                                onDeny = onDeny,
                                onSelectOption = onSelectOption,
                                onContainerColor = meta.onContainerColor,
                                haptics = haptics,
                            )
                        } else {
                            Text(
                                session?.summary ?: "No active agents in this workspace.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = meta.onContainerColor,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        if (listening) {
                            ListeningLine(partialText)
                        } else if (pendingTranscript != null) {
                            TranscriptBubble(pendingTranscript, meta.onContainerColor)
                        } else if (!session?.userInput.isNullOrBlank()) {
                            TranscriptBubble(session!!.userInput, meta.onContainerColor)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (pendingTranscript != null && session != null) {
                        ConfirmCancelBar(
                            onConfirm = {
                                haptics.confirm()
                                onConfirmTranscript()
                            },
                            onCancel = { haptics.reject(); onCancelTranscript() },
                        )
                    } else if (currentPerm != null && !isQuestionPerm) {
                        if (currentPerm.options.isNotEmpty()) {
                            OptionBar(
                                options = currentPerm.options,
                                onContainerColor = meta.onContainerColor,
                                onSelect = { option ->
                                    if (option.allow) haptics.confirm() else haptics.reject()
                                    onSelectOption(currentPerm.id, option)
                                },
                            )
                        } else {
                            ApprovalBar(
                                onApprove = { haptics.confirm(); onApprove(currentPerm.id) },
                                onDeny = { haptics.reject(); onDeny(currentPerm.id) },
                            )
                        }
                    } else if (currentPerm == null && session != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            MicButton(
                                listening = listening,
                                onMicDown = { haptics.tick(); onMicDown() },
                                onMicUp = onMicUp,
                            )
                        }
                    }
                }
            }
        }

        // Sub-agent count badge, bottom-left: every agent in the workspace
        // except the surfaced lead. Detached roots also count.
        val subAgentCount = card.agentCount - (if (card.lead != null) 1 else 0)
        if (subAgentCount > 0) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 20.dp, bottom = 20.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(meta.onContainerColor.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = meta.onContainerColor.copy(alpha = 0.7f),
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "$subAgentCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = meta.onContainerColor.copy(alpha = 0.8f),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun QuestionCard(
    perm: PendingPermission,
    question: PendingQuestion,
    qIdx: Int,
    onQIdx: (Int) -> Unit,
    answers: MutableMap<String, String>,
    onAnswer: (String, Map<String, String>) -> Unit,
    onContainerColor: Color,
    haptics: sh.paseochat.launcher.ui.Haptics,
) {
    if (perm.questions.size > 1) {
        PagerRow(
            index = qIdx,
            count = perm.questions.size,
            onContainerColor = onContainerColor,
            prevEnabled = qIdx > 0,
            nextEnabled = qIdx < perm.questions.size - 1,
            onPrev = { onQIdx(qIdx - 1) },
            onNext = { onQIdx(qIdx + 1) },
            haptics = haptics,
        )
    }
    Text(
        question.question,
        style = MaterialTheme.typography.bodyMedium,
        color = onContainerColor,
        fontWeight = FontWeight.Medium,
        maxLines = 5,
        overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(10.dp))
    question.options.forEach { choice ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(onContainerColor.copy(alpha = 0.10f))
                .clickable {
                    haptics.confirm()
                    answers[question.header] = choice.label
                    if (qIdx < perm.questions.size - 1) {
                        onQIdx(qIdx + 1)
                    } else {
                        onAnswer(perm.id, answers.toMap())
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                choice.label,
                color = onContainerColor,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            choice.description?.let { d ->
                if (d != choice.label) {
                    Text(
                        d,
                        style = MaterialTheme.typography.labelSmall,
                        color = onContainerColor.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    perms: List<PendingPermission>,
    permIndex: Int,
    onPermIndex: (Int) -> Unit,
    currentPerm: PendingPermission,
    onApprove: (String) -> Unit,
    onDeny: (String) -> Unit,
    onSelectOption: (String, PermOption) -> Unit,
    onContainerColor: Color,
    haptics: sh.paseochat.launcher.ui.Haptics,
) {
    if (perms.size > 1) {
        PagerRow(
            index = permIndex,
            count = perms.size,
            onContainerColor = onContainerColor,
            prevEnabled = permIndex > 0,
            nextEnabled = permIndex < perms.size - 1,
            onPrev = { onPermIndex(permIndex - 1) },
            onNext = { onPermIndex(permIndex + 1) },
            haptics = haptics,
        )
    }
    Text(
        currentPerm.title ?: "Permission required",
        style = MaterialTheme.typography.bodyMedium,
        color = onContainerColor,
        fontWeight = FontWeight.Medium,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
    )
    currentPerm.description?.let { desc ->
        if (desc != currentPerm.title) {
            Spacer(Modifier.height(4.dp))
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = onContainerColor.copy(alpha = 0.7f),
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PagerRow(
    index: Int,
    count: Int,
    onContainerColor: Color,
    prevEnabled: Boolean,
    nextEnabled: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    haptics: sh.paseochat.launcher.ui.Haptics,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(onContainerColor.copy(alpha = 0.12f))
                .let { if (prevEnabled) it.clickable { haptics.tick(); onPrev() } else it },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.KeyboardArrowLeft,
                contentDescription = "Previous",
                tint = onContainerColor.copy(alpha = if (prevEnabled) 0.9f else 0.3f),
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            "${index + 1} / $count",
            style = MaterialTheme.typography.labelMedium,
            color = onContainerColor.copy(alpha = 0.7f),
            fontWeight = FontWeight.SemiBold,
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(onContainerColor.copy(alpha = 0.12f))
                .let { if (nextEnabled) it.clickable { haptics.tick(); onNext() } else it },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.KeyboardArrowRight,
                contentDescription = "Next",
                tint = onContainerColor.copy(alpha = if (nextEnabled) 0.9f else 0.3f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Server-provided permission actions. Uniform styling — the option's label
 * carries the outcome; the full PermOption (id + allow) is forwarded so the
 * wire response encodes the action's actual behavior (F-01).
 */
@Composable
private fun OptionBar(
    options: List<PermOption>,
    onContainerColor: Color,
    onSelect: (PermOption) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 200.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        options.forEach { option ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(onContainerColor.copy(alpha = 0.12f))
                    .clickable { onSelect(option) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    option.label,
                    color = onContainerColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun ApprovalBar(
    onApprove: () -> Unit,
    onDeny: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(cs.primary)
                .clickable(onClick = onApprove),
            contentAlignment = Alignment.Center,
        ) {
            Text("Allow", color = cs.onPrimary, fontWeight = FontWeight.SemiBold)
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(cs.error)
                .clickable(onClick = onDeny),
            contentAlignment = Alignment.Center,
        ) {
            Text("Deny", color = cs.onError, fontWeight = FontWeight.SemiBold)
        }
    }
}

private data class StateMeta(
    val icon: ImageVector,
    val containerColor: Color,
    val onContainerColor: Color,
)

@Composable
private fun stateMeta(state: AgentState): StateMeta {
    val cs = MaterialTheme.colorScheme
    val dark = cs.surface.luminance() < 0.5f
    return when (state) {
        AgentState.Idle -> StateMeta(
            icon = Icons.Outlined.HourglassEmpty,
            containerColor = cs.surfaceVariant,
            onContainerColor = cs.onSurfaceVariant,
        )
        AgentState.Queued -> StateMeta(
            icon = Icons.Outlined.HourglassEmpty,
            containerColor = cs.tertiaryContainer,
            onContainerColor = cs.onTertiaryContainer,
        )
        AgentState.Running -> StateMeta(
            icon = Icons.Outlined.Bolt,
            containerColor = cs.primaryContainer,
            onContainerColor = cs.onPrimaryContainer,
        )
        AgentState.AwaitingInput -> StateMeta(
            icon = Icons.Outlined.PauseCircleOutline,
            containerColor = cs.secondaryContainer,
            onContainerColor = cs.onSecondaryContainer,
        )
        AgentState.Done -> StateMeta(
            icon = Icons.Outlined.CheckCircle,
            containerColor = if (dark) DoneContainerDark else DoneContainerLight,
            onContainerColor = if (dark) OnDoneDark else OnDoneLight,
        )
        AgentState.Error -> StateMeta(
            icon = Icons.Outlined.ErrorOutline,
            containerColor = cs.errorContainer,
            onContainerColor = cs.onErrorContainer,
        )
    }
}

@Preview(showBackground = true, widthDp = 270, heightDp = 584, name = "Workspace cards (light)")
@Composable
private fun WorkspaceCardsPreview() {
    PaseoTheme(darkTheme = false) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WorkspaceSessionCard(
                card = previewCard(
                    leadState = AgentState.Running,
                    agentCount = 4,
                ),
                serverName = "jn-server",
            )
            WorkspaceSessionCard(
                card = previewCard(leadState = AgentState.Done, agentCount = 1),
                serverName = "jn-server",
            )
            WorkspaceSessionCard(
                card = WorkspaceCard(
                    connectionId = "c1",
                    workspace = WorkspaceOption("w1", "", "xagent", "/home/james/xagent", pinnedAt = "now"),
                    lead = null,
                    agentCount = 0,
                    attention = false,
                ),
                serverName = "jn-server",
            )
        }
    }
}

private fun previewCard(leadState: AgentState, agentCount: Int) = WorkspaceCard(
    connectionId = "c1",
    workspace = WorkspaceOption("w1", "", "xagent", "/home/james/xagent", pinnedAt = "now"),
    lead = AgentSession(
        id = "lead",
        title = "Refactor auth module",
        provider = "opencode",
        model = "glm-5.2",
        state = leadState,
        summary = "Splitting the monolithic AuthController into per-concern files.",
        workspaceId = "w1",
        cwd = "/home/james/xagent",
    ),
    agentCount = agentCount,
    attention = false,
)
