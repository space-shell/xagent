package sh.paseochat.launcher.model

data class WorkspaceOption(
    val id: String,
    val projectId: String,
    val label: String,
    val rootPath: String,
    /** ISO 8601 — null when the workspace is not pinned. */
    val pinnedAt: String? = null,
)
