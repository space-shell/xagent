# xagent

A Rabbit-r1-inspired Android launcher that monitors and steers **Paseo**
coding-agent sessions running on a host machine. (The app is called
**xagent**; **Paseo** is the daemon it talks to.)

xagent is a **control surface for pinned workspaces**: a thin, one-handed
remote for agent activity on physically small Android devices. Session
creation, archival, and workspace pinning happen in the Paseo app/desktop;
the launcher reflects and acts. Agents create sessions (orchestration);
the launcher watches. The device pairs over LAN / Tailscale, or via the
E2EE Paseo relay (QR pairing).

**North star:** rabbitOS (the interaction shell — push-to-talk, scroll/swipe
card nav, card-based state). Not the r1 cloud backend.

## Status

**v0.4.0 released** — 16 KB ELF compatibility, optimistic archive, wizard
feedback, full-response card display.

L0–L3 (UI/stub) and I0a–I0e (daemon integration) are **complete and on-device**.
Multi-connection support (DIRECT + E2EE RELAY) is **complete and verified** —
two simultaneous daemon connections merge their agent decks on-device.

### What's new in v0.4.0

- **16 KB page-size compatibility** — the 16 KB-ELF install warning is gone:
  Lazysodium/JNA replaced with a pure-Java BouncyCastle E2EE implementation
  (byte-identical wire format, libsodium known-answer tested), CameraX
  bumped to 1.4.1, APK ships arm64-v8a only with uncompressed page-aligned
  native libs, and CI now gates on 16 KB ELF alignment.
- **Optimistic archive** — session cards disappear immediately; restored
  only if the daemon rejects the request.
- **Wizard feedback** — a "Creating session…" step shows immediately after
  STT confirmation; open-in-Paseo/restart buttons appear on success; failure
  returns to the prompt with the transcript preserved for retry. Restarting
  the wizard no longer resurrects the final step after navigating away.
- **Full response display** — multi-part streaming assistant responses are
  accumulated into the card summary so the entire last message is visible
  in the scrollable content area; transcript bubbles are unclamped and the
  card auto-follows streaming text.
- **Apps card** — the "All apps" button browses every launchable app
  in-card instead of launching the default launcher.
- **AGENTS.md** — repo glossary (UI surfaces, session lifecycle,
  connectivity).

See [`docs/mvp.md`](docs/mvp.md) for the increment plan (L0–L4 UI → I0–I2
integration), [`docs/card-model.md`](docs/card-model.md) for the card UX spec,
and [`docs/user-testing-protocol.md`](docs/user-testing-protocol.md) for how
each increment is tested.

### Reference canvas

Every composable is previewed at `widthDp = 270, heightDp = 584` — a
representative small-device canvas (~4", xhdpi, one-handed thumb arc). The app
runs on any Android device with `minSdk = 26`; the geometry is tuned for the
small form factor.

## Build

Toolchain is provided by Nix. From the repo root:

```sh
nix develop                         # enter devshell (jdk17, gradle, android-sdk, adb)
gradle :app:assembleDebug           # build the launcher APK
adb install -r apps/nx1-launcher/build/outputs/apk/debug/app-debug.apk
```

Or with the Gradle wrapper (no Nix required — needs JDK 17 and ANDROID_HOME):

```sh
./gradlew :app:assembleDebug
```

CI is configured in [`.github/workflows/android.yml`](.github/workflows/android.yml):
every push to `main` and every PR build a debug APK and upload it as a workflow
artifact; every tag matching `v*` publishes a GitHub Release with the APK
attached.

Previews (no device needed) live in
`apps/nx1-launcher/.../ui/components/WorkspaceSessionCard.kt` — `@Preview(widthDp = 270,
heightDp = 584)`.

## Layout

```
apps/nx1-launcher/      Kotlin + Compose launcher
  src/main/kotlin/sh/paseochat/launcher/
    ui/components/       WorkspaceSessionCard, NoWorkspacesCard, ConnectionCard,
                         QrScanner, AppsCard, SettingsCard
    ui/screens/          LauncherScreen (deck, keyed focus, StatusRail)
    daemon/              PaseoDaemonClient, ConnectionManager, E2eeCrypto,
                         PermissionCodec
    service/             PaseoConnectionService (foreground service, smart wake lock)
    model/               Agent, Workspace, WorkspaceCards, ConnectionProfile
    voice/               VoiceController (SpeechRecognizer wrapper)
  src/main/AndroidManifest.xml   CATEGORY_HOME launcher
docs/                   mvp plan, card-model spec, user-testing protocol
flake.nix               devshell (per AGENTS.md)
```

## License

AGPL-3.0-only — see [`LICENSE`](LICENSE). Matches Paseo (`getpaseo/paseo`).
