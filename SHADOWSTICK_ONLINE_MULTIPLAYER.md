# ShadowStick Online Multiplayer

## Architecture

Online play is an optional mode. The Android client connects over WebSocket; HTTPS service URLs are upgraded to WSS. The standalone Java 21 service under `multiplayer-server/` owns 1v1 matchmaking, private room codes, match timing, player movement, hit range, damage, health, outcomes, and a 20-second reconnect reservation. It broadcasts match snapshots at 30 Hz. The game retains its existing offline modes and their local simulation.

The service currently supports stick, AK47, katana, and shotgun damage/ranges. Blocking reduces damage and dodge prevents hits during its server-side window. Client input is sequenced and damage fields from a client are ignored. This is a playable baseline, not production anti-cheat: authentication, abuse/rate controls, durable player identity, and operational monitoring still need product-specific design before public release. Matchmaking and reconnect reservations are in memory, so this version should run as one server instance; horizontal scaling or resuming after an instance replacement requires shared state.

## Build and test

From the project root, Android compilation is `gradlew.bat :core:compileJava :android:assembleDebug`; backend tests are `multiplayer-server\gradlew.bat test` from `multiplayer-server`. The backend has separate tests for matchmaking, private rooms, authority checks, reconnect behavior, health endpoint lifecycle, and a two-client WebSocket flow. Android `:core:test` currently contains no game logic tests.

## Android client setup

Open the Online mode lobby, choose **SET SERVER URL**, and enter a service base URL. For a server running on the host while using the Android emulator, use `http://10.0.2.2:8080`. Quick Match queues a client; Create Private Room shows a six-character code; Join Room accepts that code. The client stores its reconnect token in app preferences. During play, the existing controls map to movement, jump, attack, block, and dodge. Server state drives both fighters' positions, health, weapon, and match phase.

## Standalone deployment

The separate project and Docker build instructions are in `multiplayer-server/README.md`. The prototype is now deployed at `https://shadowstick-multiplayer-server.onrender.com` with WSS at `/ws`. This deployment is still single-instance and uses in-memory room state. Public operation needs deployment-specific access and abuse controls.

## Verification report (2026-11-10)

**Backend:** After the authorized workspace-only knockback fix, Gradle `test --rerun-tasks` passed (8 tests; 0 failures/errors). Tests cover matchmaking, private rooms, countdown, movement and server-owned damage, stale inputs, knockback under neutral/stale input, reconnect expiry, health/restart, and a two-client Java WebSocket flow. A local TLS-terminating reverse proxy also passed with two WSS clients through to private-room countdown. The test used a temporary self-signed certificate and Node clients with certificate checks disabled; live Render WSS was separately tested below.

**Deployment checks:** The installed distribution started with `PORT=10000` on Android Studio JDK 21, logged a `0.0.0.0:10000` listener, and returned HTTP 200 from `/health`. The Dockerfile's `installDist` build target passes, but a Docker image build cannot be run because Docker is unavailable here.

**Android:** `:core:test :android:lint :android:assembleDebug --rerun-tasks` exited successfully and produced the debug APK. `:core:test` contains no test sources (0 game unit tests). Lint passed with 0 errors and 7 warnings. The APK installed and launched on the Pixel 10 Pro XL API 37.1 emulator. The online lobby displayed the live URL; the Android client connected to Render, queued, paired with a temporary Node companion, and its movement input changed its server-reported position. The URL is saved in `ShadowStickOnline` preferences; HTTPS input is normalized to WSS `/ws`. No production localhost endpoint was found.

**Live Render tests:** `/health` returned the expected service status and metrics. Two independent Node WSS clients completed Quick Match (shared room, COUNTDOWN, RUNNING) and Private Room (six-character code, lowercase join, same room). Protocol checks observed movement/jump, AK47 damage, block reduction, dodge prevention, duplicate sequence rejection, and match completion. Warm ping/pong latency was about 134 ms in the recorded test. The live server failed the knockback test; the workspace fix and regression test are not deployed.

**Not tested:** Two independent Android clients; Android UI attack/damage, block/dodge, weapon switching, death/victory, reconnect after network loss, or complete match. App-focused post-run Logcat filtering had no `AndroidRuntime` or `System.err` error entries. See section 14 of `SHADOWSTICK_CODEBASE_AUDIT.md` for detailed limits. Neither the Node two-client protocol tests nor the Android-plus-Node session are represented as Android-to-Android gameplay verification.

## Online Combat Parity & Best-of-Three Workspace Update

**Date:** 2026-11-10. Workspace implementation only. No GitHub push or Render deployment was performed.

- The Android client now maps server height-above-floor coordinates to the offline arena's `GROUND_Y`, keeping the shadow at the arena floor while the fighter jumps. Online player state drives position, facing, weapon, movement/run/dodge/block presentation, attack angle/variant, AK projectile visuals, health feedback, and server round phase/score. Client presentation does not calculate hit damage.
- Workspace server combat adds server-owned stick, AK47 projectile, katana combo/bleed, shotgun ammo/reload/stun, block reduction, dodge invulnerability, knockback and a charged Kamehameha projectile. It adjudicates best-of-three rounds and broadcasts round/score transitions. The Android online controls expose the special move and round/result HUD.
- Backend `test --rerun-tasks` passed **14 tests** (12 `GameHubTest`, 1 startup, 1 WebSocket; 0 failures/errors/skips). The round-score tests call the authoritative round adjudicator directly; they do not simulate a complete best-of-three match using two clients. The special-move test checks server charging/projectile damage. Other weapon/UI parity is not individually covered end-to-end.
- Android `:core:test :android:lint :android:assembleDebug --rerun-tasks` succeeded. The core module has no game test sources. Lint reported 0 errors and 7 warnings. Debug APK is `android/build/outputs/apk/debug/android-debug.apk` (22,884,571 bytes at the time checked); it installed and launched on the Pixel 10 Pro XL API 37.1 emulator.
- Emulator checks observed the landscape main menu and entered offline Versus gameplay. This is a startup/offline smoke check only; no online gameplay flow was driven through the Android UI in this pass. App-focused Logcat filtering returned no `AndroidRuntime` or `System.err` entries. Rotation changes and per-control UI scaling were not tested.
- The deployed Render server is still the older build. It does not contain this workspace's round model, special move, revised weapon/projectile behavior, or approved knockback source fix. Android-to-Android combat, and the workspace protocol against a newly deployed server, remain unverified. The earlier Node/live endpoint checks recorded in this document apply only to the older deployed protocol.
- Shotgun hit count is a deterministic server approximation of the offline random pellet behavior. Exact randomness parity is not implemented. No production deployment, GitHub push, or backend modification occurred.

See the root `SHADOWSTICK_CODEBASE_AUDIT.md` section 15 for the detailed file, build, test, and remaining-issue record.
