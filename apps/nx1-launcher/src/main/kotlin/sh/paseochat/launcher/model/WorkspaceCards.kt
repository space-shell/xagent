package sh.paseochat.launcher.model

/**
 * The deck shows one card per PINNED workspace. The card surfaces the
 * workspace's lead agent (state, summary, PTT, permissions); every other
 * agent in the workspace counts toward the sub-agent badge.
 */
data class WorkspaceCard(
    val connectionId: String,
    val workspace: WorkspaceOption,
    val lead: AgentSession?,
    val agentCount: Int,
    val attention: Boolean,
)

/**
 * Build the pinned-workspace card list from the merged agent snapshot and
 * the per-connection workspace lists. Cards are ordered most-recently-pinned
 * first; workspaces duplicated across connections are deduplicated by id.
 */
fun buildWorkspaceCards(
    sessions: List<AgentSession>,
    workspacesByConnection: Map<String, List<WorkspaceOption>>,
): List<WorkspaceCard> {
    val agentsByWorkspace = sessions.groupBy { it.workspaceId }
    val seen = HashSet<String>()
    return workspacesByConnection.entries
        .flatMap { (connId, list) -> list.map { connId to it } }
        .filter { (_, ws) -> ws.pinnedAt != null }
        .sortedByDescending { (_, ws) -> ws.pinnedAt }
        .filter { (_, ws) -> seen.add(ws.id) }
        .map { (connId, ws) ->
            val agents = agentsByWorkspace[ws.id].orEmpty()
            WorkspaceCard(
                connectionId = connId,
                workspace = ws,
                lead = selectLeadAgent(agents),
                agentCount = agents.size,
                attention = agents.any {
                    it.state == AgentState.AwaitingInput || it.state == AgentState.Error
                },
            )
        }
}

/**
 * Lead = the oldest root agent in the workspace. An agent is a root when it
 * has no `paseo.parent-agent-id` label, or when its parent is not itself in
 * the workspace (detached/orphaned children lead rather than hide). If no
 * root exists, the oldest agent overall leads. Unknown createdAt sorts last.
 */
fun selectLeadAgent(agents: List<AgentSession>): AgentSession? {
    if (agents.isEmpty()) return null
    val present = agents.mapTo(HashSet()) { it.id }
    val roots = agents.filter { it.parentAgentId == null || it.parentAgentId !in present }
    return (roots.ifEmpty { agents })
        .sortedWith(compareBy({ it.createdAt.ifEmpty { "9999" } }, { it.id }))
        .first()
}
