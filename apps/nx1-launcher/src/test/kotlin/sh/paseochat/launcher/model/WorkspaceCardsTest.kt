package sh.paseochat.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceCardsTest {

    private fun agent(
        id: String,
        workspaceId: String? = "w1",
        parentAgentId: String? = null,
        createdAt: String = "2026-08-15T10:00:00.000Z",
        state: AgentState = AgentState.Running,
    ) = AgentSession(
        id = id,
        title = id,
        provider = "opencode",
        model = "m",
        state = state,
        summary = "",
        workspaceId = workspaceId,
        parentAgentId = parentAgentId,
        createdAt = createdAt,
        cwd = "/x",
    )

    private fun ws(id: String, pinnedAt: String? = null) =
        WorkspaceOption(id, "", id, "/x", pinnedAt)

    @Test
    fun `lead agent is the root when children exist`() {
        val lead = selectLeadAgent(
            listOf(
                agent("child1", parentAgentId = "root"),
                agent("root"),
                agent("child2", parentAgentId = "root"),
            ),
        )
        assertEquals("root", lead?.id)
    }

    @Test
    fun `oldest root wins when multiple roots`() {
        val lead = selectLeadAgent(
            listOf(
                agent("root-b", createdAt = "2026-08-15T12:00:00.000Z"),
                agent("root-a", createdAt = "2026-08-15T09:00:00.000Z"),
            ),
        )
        assertEquals("root-a", lead?.id)
    }

    @Test
    fun `orphaned children can lead when no root present`() {
        val lead = selectLeadAgent(
            listOf(
                agent("orphan-new", parentAgentId = "ghost", createdAt = "2026-08-15T12:00:00.000Z"),
                agent("orphan-old", parentAgentId = "ghost", createdAt = "2026-08-15T08:00:00.000Z"),
            ),
        )
        assertEquals("orphan-old", lead?.id)
    }

    @Test
    fun `unknown createdAt sorts last`() {
        val lead = selectLeadAgent(
            listOf(
                agent("unknown-age", createdAt = ""),
                agent("known", createdAt = "2026-08-15T09:00:00.000Z"),
            ),
        )
        assertEquals("known", lead?.id)
    }

    @Test
    fun `empty workspace has no lead`() {
        assertNull(selectLeadAgent(emptyList()))
    }

    @Test
    fun `only pinned workspaces become cards, most recent pin first`() {
        val cards = buildWorkspaceCards(
            sessions = emptyList(),
            workspacesByConnection = mapOf(
                "c1" to listOf(
                    ws("w-old", pinnedAt = "2026-08-01T00:00:00.000Z"),
                    ws("w-unpinned"),
                    ws("w-new", pinnedAt = "2026-08-15T00:00:00.000Z"),
                ),
            ),
        )
        assertEquals(listOf("w-new", "w-old"), cards.map { it.workspace.id })
        cards.forEach { assertNull(it.lead); assertEquals(0, it.agentCount) }
    }

    @Test
    fun `agents are counted and attention flagged per workspace`() {
        val sessions = listOf(
            agent("root", workspaceId = "w1"),
            agent("sub", workspaceId = "w1", parentAgentId = "root"),
            agent("other", workspaceId = "w2", state = AgentState.Error),
        )
        val cards = buildWorkspaceCards(
            sessions,
            mapOf(
                "c1" to listOf(
                    ws("w1", pinnedAt = "2026-08-15T00:00:00.000Z"),
                    ws("w2", pinnedAt = "2026-08-14T00:00:00.000Z"),
                ),
            ),
        )
        val w1 = cards.first { it.workspace.id == "w1" }
        assertEquals(2, w1.agentCount)
        assertEquals("root", w1.lead?.id)
        assertFalse(w1.attention)
        val w2 = cards.first { it.workspace.id == "w2" }
        assertTrue(w2.attention)
    }

    @Test
    fun `duplicate workspace ids across connections deduplicate`() {
        val cards = buildWorkspaceCards(
            emptyList(),
            mapOf(
                "c1" to listOf(ws("dup", pinnedAt = "2026-08-14T00:00:00.000Z")),
                "c2" to listOf(ws("dup", pinnedAt = "2026-08-15T00:00:00.000Z")),
            ),
        )
        assertEquals(1, cards.size)
    }

    @Test
    fun `agents without workspace are ignored`() {
        val cards = buildWorkspaceCards(
            listOf(agent("loner", workspaceId = null)),
            mapOf("c1" to listOf(ws("w1", pinnedAt = "2026-08-15T00:00:00.000Z"))),
        )
        assertEquals(0, cards.single().agentCount)
    }
}
