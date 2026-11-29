# ShadowStick Multiplayer Server

Standalone Java 21 authoritative multiplayer service for ShadowStick. It is independently buildable and does not need the Android application modules.

## Local development

Requirements: JDK 21. Ensure `JAVA_HOME` points to the JDK 21 installation if the system `java` command selects an older JDK. From this directory:

```powershell
.\gradlew.bat test
.\gradlew.bat run
```

The service listens on `0.0.0.0:$PORT` (`8080` by default), exposes `GET /health`, and accepts WebSocket connections at `/ws`. The health response reports service status, 30 Hz tick rate, room count, and matchmaking queue size. Example Windows launch when Android Studio JBR 21 is installed at its default path:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:PORT = '8080'
.\gradlew.bat run
```

## Android emulator

Run the service on the development host, then enter `http://10.0.2.2:8080` in ShadowStick's online lobby. Use `Quick Match` on two clients, or create a private room and join with its six-character code. On a physical device, use the host machine's reachable LAN address. Production endpoints should use HTTPS/WSS.

## Protocol overview

Clients send JSON messages: `quick_match`, `create_room`, `join_room` with `inviteCode`, `set_username` with `gamerTag`, `input` with a monotonically increasing `sequence` and controls (`moveX`, `jump`, `attack`, `attackAngle`, `block`, `dodge`, `special`, and `weapon`), `ping`, `leave`, and `resume` with the connection's resume token. The server sends `connected`, `queued`, `room_joined`, `username_set`, `state`, `pong`, `resumed`, `left`, and `error` messages. The server owns movement simulation, match countdown, hit validation, damage, health, match result, and reconnect grace; client-supplied damage is ignored. State broadcasts run at approximately 30 Hz.

The workspace combat model supports stick, AK47, katana, and shotgun. The server simulates AK47 and special-move projectiles, shotgun ammunition/reload timing, katana combo/bleed effects, blocking, dodge invulnerability, and knockback. Match state is best-of-three: each round has a server countdown and result transition, and a player who wins two rounds ends the match. A `state` snapshot includes `phase`, `round`, `roundWins`, `roundWinner`, `arenaId`, and `transitionMs` alongside each player's authoritative ID, slot, gamer tag, position, health, weapon, and combat presentation state. Android uses these fields for presentation and does not apply damage locally.

Gamer tags must be 3–16 ASCII letters, digits, or underscores and are compared case-insensitively. The service rejects a tag already registered to another in-memory player identity and locks tag changes while that identity is queued or in a room. Reconnects retain the tag. This is only uniqueness within one running server process and its reconnect reservation; server restarts or a different instance do not preserve reservations. There is no authentication or durable identity store, so the prototype does not offer permanent global username ownership.

Online Home/leave forfeits the match for that player and broadcasts a finished state with the remaining player as winner. Each new match and round receives a server-selected `arenaId`; successive selections avoid repeating the previous arena when alternatives exist. The Android workspace maps IDs to `assets/backgrounds/arenas/*.jpg`. The ten distinct image files are not present yet, so the app currently shows the existing `assets/backgrounds/arena.png` fallback for all IDs.

These mechanics describe the **workspace source**. The Render service currently deployed at `shadowstick-multiplayer-server.onrender.com` has not been updated with this protocol/model. Do not expect the deployed endpoint to implement the best-of-three rounds, special move, or the workspace weapon tuning until a separately approved release is published.

## Container deployment

`Dockerfile` builds an installable distribution in a Java 21 build stage and runs it on a Java 21 JRE image. It exposes Render's default web port, `10000`. Build locally with `docker build -t shadowstick-multiplayer .` and run with `docker run --rm -e PORT=8080 -p 8080:8080 shadowstick-multiplayer`.

### Separate GitHub repository commands

These steps use a new directory and the `multiplayer-server` subtree only. They do not touch the existing ShadowStickGame repository. Requires GitHub CLI (`gh`) and authentication (`gh auth login`; check with `gh auth status`). The commands create a new **private** GitHub repository named `shadowstick-multiplayer-server`; they do not initialize or overwrite the existing ShadowStickGame repository. In PowerShell, from the ShadowStickGame project root, copy the standalone project into a separate local checkout and push it:

```powershell
$source = (Resolve-Path .\multiplayer-server).Path
$repoDir = Join-Path $env:USERPROFILE 'source\shadowstick-multiplayer-server'
if (Test-Path $repoDir) { throw "Choose a fresh local folder: $repoDir already exists" }
New-Item -ItemType Directory -Force -Path $repoDir | Out-Null
robocopy $source $repoDir /E /XD .gradle build .git
if ($LASTEXITCODE -gt 7) { throw "robocopy failed with exit code $LASTEXITCODE" }
Set-Location $repoDir
git init -b main
git add .
git commit -m "Initial ShadowStick multiplayer server"
gh repo create shadowstick-multiplayer-server --private --source . --remote origin
git remote -v
git status
# Run this final upload only after reviewing the new origin and approving the push.
git push -u origin main
```

The commands create a **new private** repository under the account authenticated with GitHub CLI; use `--public` instead of `--private` only if you want it public. `gh repo create` creates the remote and adds `origin` but does not push without `--push`. Review the origin and working tree, then run the separate final `git push` only after approval. Do not run these commands from the ShadowStickGame root. No repository was created or pushed as part of this implementation. See the [GitHub CLI `gh repo create` reference](https://cli.github.com/manual/gh_repo_create).

For Render Free, create a Web Service from the separate repository, select the Docker runtime, choose the **Free** compute plan, set the Dockerfile path to `./Dockerfile`, and set health check path to `/health`. The Dockerfile exposes `10000`; Render supplies `PORT` (default 10000); the service binds that port on all interfaces. Render terminates HTTPS and supports public WebSocket upgrades. Configure the Android server URL as `https://<service>.onrender.com`; the client upgrades it to WSS and appends `/ws`. Use WSS for public connections. Free services can sleep after 15 minutes without inbound traffic and may restart; the first connection after sleep can take about a minute. Don't choose a paid plan to follow these steps. See Render's [Docker setup](https://render.com/docs/docker), [WebSocket guidance](https://render.com/docs/websocket), and [Free instance limitations](https://render.com/docs/free).

The current matchmaking and room state live in process memory. Run one server instance for this prototype. Multiple instances would need shared matchmaking/session state and routing before they can serve the same matches reliably. Render can replace an instance, so clients must reconnect; the current resume token only helps when the reconnect lands on the same process while its reservation remains alive.

## Current verification scope

The automated tests cover matchmaking, private-room joining, server-owned movement/combat, name validation and collision, stale input and reconnect behavior, explicit leave/forfeit, round scoring and arena selection, special-move projectile damage, HTTP health/restart, and WebSocket flows. See the root `SHADOWSTICK_CODEBASE_AUDIT.md` for latest exact counts and Android/emulator verification scope.
