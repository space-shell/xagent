# Glossary

Terminology used in this repo. See `docs/card-model.md` for the original card
UX spec (pre-pivot; superseded in parts by the control-surface model) and
`README.md` for build instructions.

## Product model

The launcher is a **control surface** for pinned Paseo workspaces — a thin,
one-handed remote for monitoring and steering agent activity. Session
creation, archival, and workspace pinning happen in the Paseo app/desktop;
the launcher reflects and acts. Agents create sessions (orchestration); the
launcher watches.

## UI surfaces

- **Card** — generic term for one full-screen panel in the deck. Cards are
  `RoundedCornerShape(28.dp)` with a 2dp border, sized ~270 × 360 dp on the
  reference canvas.
- **Deck (roller deck)** — the card stack / navigation model in
  `LauncherScreen.kt`. The focused card sits centred; up to three previous
  cards fan out above (alpha ramp, lower z-index); the next card slides up
  from below. Vertical drag or nested-scroll overflow pages the deck. Focus
  is tracked by page key, not index, so deck churn never swaps the focused
  card.
- **Workspace card (session card)** — one card per **pinned workspace**
  (`WorkspaceSessionCard.kt`). Surfaces the workspace's lead agent: state
  colour, streaming summary, push-to-talk, permission gates, mode toggle.
  No archive action — the launcher has no archival authority.
- **Sub-agent badge** — bottom-left pill on a workspace card: the number of
  agents in the workspace other than the lead. Derived from
  `paseo.parent-agent-id` labels; detached roots count too.
- **Lead agent** — the agent a workspace card surfaces: the oldest **root**
  agent in the workspace (no `paseo.parent-agent-id` label, or parent absent
  from the workspace). Falls back to the oldest agent overall.
- **Empty card** — placeholder deck card when no workspaces are pinned
  (`NoWorkspacesCard.kt`); directs the user to pin in Paseo.
- **Apps card** — quick-launch app shortcuts plus an "All apps" in-card
  browser of every launchable app on the device (`AppsCard.kt`).
- **Settings card** — toggles (status bar, sidebar side, keep-alive) and the
  add-connection entry point (`SettingsCard.kt`).
- **Connection card** — one per connection profile; host/password entry, QR
  scanner, connect/disconnect/delete (`ConnectionCard.kt`).
- **Sidebar (status rail)** — the vertical icon rail on the screen edge
  (`StatusRail` in `LauncherScreen.kt`): attention dots, Apps, Settings.
  Position is user-configurable (left / right / off).

## Session lifecycle

- **Agent states** — `Idle`, `Queued`, `Running`, `AwaitingInput` (permission
  gate), `Done`, `Error`. Encoded redundantly via card background colour and
  the status rail.
- **Attention dot** — a red dot in the sidebar for a pinned workspace where
  any agent is in `AwaitingInput` or `Error`; tap to jump to that card.
- **Plan / Build modes** — per-session toggle (long-press the card). Plan is
  read-only; Build executes with permission gates.
- **Push-to-talk (PTT)** — hold the mic button to speak to the lead agent;
  input goes through Android `SpeechRecognizer` (`VoiceController.kt`).
- **Transcript** — the recognised speech shown as a bubble for confirmation
  before it is sent to the lead agent.
- **Open in Paseo** — tap a workspace card to deep-link the lead agent in
  the Paseo app (`paseo://h/<serverId>/agent/<agentId>`).

## Connectivity

- **Daemon (Paseo)** — the server-side process that runs agents (Claude
  Code, Codex, OpenCode, Copilot, Pi). The launcher is a thin remote control
  over it.
- **Connection profile** — a saved daemon connection (`ConnectionProfile`).
  Two types:
  - **DIRECT** — WebSocket to `host:port` with optional bearer password
    (LAN / Tailscale).
  - **RELAY** — connection routed through the Paseo relay, end-to-end
    encrypted.
- **QR connection (QR pairing)** — scanning a Paseo offer URL/QR on a
  connection card configures a RELAY profile (server id, daemon public key,
  relay endpoint) and connects.
- **E2EE** — X25519 + XSalsa20-Poly1305 (BouncyCastle, libsodium wire
  compatible) applied to all relay traffic; the relay only sees ciphertext.
- **Remerge** — `ConnectionManager`'s merge of the per-connection agent lists
  into the single deck model (direct connections first, deduplicated).
- **Workspace pinning** — a Paseo-app action (`workspace.pin.set`). The
  launcher subscribes to workspace updates and shows cards for pinned
  workspaces only; pin/unpin in Paseo reflects on the launcher instantly.
