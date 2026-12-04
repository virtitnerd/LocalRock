# Debug logging

Debug builds keep a diagnostic log focused on camera remote viewing. Release
builds do nothing: logging is on only when the Android app is debuggable
(`FLAG_DEBUGGABLE`) or the iOS binary is a debug binary, and message text is
never built otherwise.

## Getting the log

- Logcat: `adb logcat -s LocalRockDbg` (iOS: lines start with `[LocalRockDbg]`).
- In the app, without a computer: open a camera live view, tap **Options** or the
  three-dot menu, then **Copy debug log** and paste it into a note or message.
  The same buttons appear on the live view's failure screen, so the log can be
  copied after a session dies. **Clear** empties the buffer.

The app keeps the last 2000 lines in memory. The copied text starts with a short
header (platform, line count).

## Line format

`+  12345ms I cam [a1b2c3d4 +812ms] stage 'Waiting for robot answer'`

The first number is milliseconds on a monotonic clock since the log started. The
tag is the area. Camera lines carry the session id (the preview client id) and
milliseconds since that session began.

| Tag | What it covers |
| --- | --- |
| `cam` | Session start, stop and teardown, each stage, robot RPCs with timing and error codes, `start_camera_preview` retries, TURN polling (server address only), offer and answer steps, remote and local ICE candidates, peer state changes with the previous state and how long it was held, the selected pair at connect and 2 s after each change, stats every 5 s, and the exact condition that ended a session |
| `rtc` | Native peer events: connection, ICE connection, ICE gathering and signaling changes (each with the previous state), local candidates (protocol, type, address), candidate errors, selected pair changes, audio mode and communication device steps |
| `call` | Call button tap, then each step of the call: microphone permission, ownership check, `start_voice_chat`, `startVoiceCall`, and why it ended (including `stop_voice_chat`) |
| `env` | While a session runs: network changes (wifi, cellular, vpn, metered, validated, MTU on Android 10+), audio mode and communication device changes, audio device add and remove |
| `ui` | Live view screen open and close, lifecycle events (start, resume, pause, stop) |
| `map` | Live map poll interval changes and live-rate viewers |

The stats line looks like
`stats pair=host/relay udp rtt=48ms out=1900kbps vin=820kbps vlost=2 vjit=7ms fdec=1210 fdrop=0 fps=15`
and adds `a_in`, `a_out`, `a_lost`, `a_sent` while a call is active.

Existing `[VacLocal]` lines still go through `println` and are not copied into the
in-app buffer.

## Redaction

Call sites log statuses and addresses, never credentials: TURN user and password
are not logged, only the server address. As a backstop every line passes through
`DebugRedactor` before it is stored or printed:

- values after `password`, `pwd`, `token`, `secret`, `credential`, `username`,
  `user`, `auth`, `mac`, `nonce`, `ice-pwd`, `ice-ufrag` and similar keys
- `Hawk id=...`, `Bearer ...` and Basic header values
- JWTs, `user:pass@` in URLs, hex strings of 32 or more characters (such as the
  camera PIN hash) and base64-like blobs of 80 or more characters

IP addresses are kept. Candidate lines include your LAN and public addresses, so
look at a pasted log before sharing it publicly.

## Code

`shared/debug/DebugLog.kt` is the facade (`DebugLog.i(tag) { message }`),
`DebugRedactor.kt` holds the redaction and candidate summary, and the Android
network and audio watchers are in `androidMain/.../shared/debug/DebugWatch.android.kt`.
