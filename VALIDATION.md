# Publication validation

Validated on Windows with Git Bash, JDK 17.0.11, Android Platform 35 and
Build Tools 35.0.0.

- `bash -n build.sh`: passed.
- Default debug build using an isolated SDK, external build directory and
  temporary debug keystore: passed.
- `apksigner verify --verbose`: valid APK, one signer, v2 and v3 verified.
- `SIGN_MODE=unsigned`: passed without signing.
- All 10 unsigned ZIP payload entries match the signed APK; the signed APK
  additionally contains three signing metadata entries.
- `aapt2 dump badging`: package `com.codex.localscheduler`, version 1.0,
  compile/target SDK 35, minimum SDK 26; expected launcher activity present.
- Publication tree excludes generated APKs, SDK components, private keys,
  local settings and device/task records.

The downloaded Platform 35 archive was checked against Google's repository
metadata: `platform-35_r02.zip`, 64,273,788 bytes,
SHA-1 `0bb560a90a7a2cbd0dd8348224d518b638fe7949`.

No device was connected or operated. Installation, permission prompts,
accessibility actions, Root operations and scheduling under vendor background
restrictions were not exercised by this publication check.
