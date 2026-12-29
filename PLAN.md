# Photok Security & Decoy Vault — Working Plan

## Root causes found (Phase 1–2)
- Poison/Decoy credentials limited to 4–8 ASCII digits in `PoisonPinService`, `PoisonPinViewModel`, `PoisonPinSheet`.
- Valid poison PIN wipes everything via `ResetVaultUseCase`, removing primary password/biometric/recovery protections and onboarding state; restart routes to fresh onboarding. It also deliberately shows `wrongPassword=true`.
- `abc123` prefill comes from `UnlockViewModel` under `BuildConfig.DEBUG`; test-vault backdoor in `OnboardingViewModel`. The test APK was a debug build.
- Double 300k PBKDF2 on failed unlock (password + poison verifier); synchronous per-photo wipe; Hilt graph pulls wipe deps into unlock VM.
- Performance/quality bugs found app-wide: `runBlocking` in ImageViewer VM init, unscoped app `CoroutineScope`, Config callbackFlow race, O(n²) startup cleanup, unauthenticated CBC ambiguity for decoy/poison, bitmap recycling, RTL hardcoded directions.
- SnapSafe reference is `SecureCamera/SecureCameraAndroid`: Poison PIN is promoted to primary PIN after wiping real content and promoting encrypted decoy copies; activation looks like normal unlock; old PIN stops working; no first-run reset. Decoy Photos max 10. Do not copy plaintext PIN storage or non-transactional file moves.

## Target architecture
- Three scopes: PRIMARY (existing DB/files unchanged), DECOY (separate Room DB + `vaults/decoy` storage + own random VMK wrapped by Decoy PIN), POISON (separate Room DB + `vaults/poison` storage + own random VMK wrapped by Poison password, stores up to 10 Decoy Photos).
- `VaultSession` carries `scope`; repositories/storage route by active session scope. Separate DB per scope gives stronger isolation than shared tables and avoids migration of real vault.
- Credentials: Primary = Password protection in primary DB; Decoy = Password protection in decoy DB; Poison = Password protection in poison DB. Poison/Decoy key backups encrypted under primary VMK allow management from unlocked primary session.
- Poison activation: authenticate poison scope -> wipe primary/decoy content/caches -> promote poison Decoy Photos + install poison PIN as new primary Password protection wrapping poison VMK -> delete poison scope -> return PRIMARY session. Resumable marker in Config; no wrong-password/first-run.
- Collision prevention across all 3 credentials; alphanumeric/special strings preserved (no digit filter/int conversion).
- Decoy Vault: decoy session uses decoy DB/storage only; security/backup management hidden; decoy content managed from primary settings (copy real photos into decoy, albums CRUD/link/unlink, reorder, remove).
- Persian: complete new strings + RTL fixes; no hardcoded abc123; no debug backdoors.

## Phase plan / parallel ownership
- [x] Phase 3a Foundation (Agent A): VaultScope, Session scope, VaultDatabaseManager, routing repositories, scoped storage, scoped VaultProtectionRepository/VaultService, scoped reset/erase/backup, cancellation safety, AppScope SupervisorJob.
- [x] Phase 3b Quick wins (Agent B, parallel): remove abc123/debug vault backdoor, ImageViewer runBlocking, ThumbnailGenerator recycle, PasswordField a11y/IME, RTL utils/layouts/drawables, allowBackup hardening, RestoreBackup progress.
- [x] Phase 3c Credentials & Poison (Agent C, after A): poison/decoy services/backups, auth resolver, activation use case, collision checks, legacy fallback, reset/change integration, tests.
- [x] Phase 3d Decoy Vault management & UI (Agent D, after A): decoy vault service/repo, management screen, settings entries, session restrictions, copy/import/albums/reorder, RTL.
- [x] Phase 3e Localization (Agent E, after UI): English + fa complete, other locales, RTL strings review, tests.
- [x] Phase 4 Integration: conflict resolution, compile/test via GitHub Actions, fix failures.
- [x] Phase 5 Final review: debug/temp check, security review, docs/PR notes, commits + APK artifact.

## Verification
- Local environment lacks JDK/Android SDK. Use GitHub Actions `CI` workflow dispatch for `testFossDebugUnitTest` + `assembleFossDebug`; download artifact / release APK after green.
- Add/adjust unit tests for PoisonPinService, auth resolver, activation, decoy manager, collision, unlock flows, scoping; keep existing tests green.

## Implementation notes (final)
- Scopes: primary DB `photok.db` untouched; decoy DB `photok_decoy.db` + `files/vaults/decoy` + `cache/vaults/decoy`; poison DB `photok_poison.db` + `files/vaults/poison` + `cache/vaults/poison`.
- Secondary VMK backups wrapped with primary VMK via AES-256-GCM (`v1:<iv>:<ct>`) in Config (`securityDecoyVmkBackup`, `securityPoisonVmkBackup`) with synchronous commit.
- Credentials: opaque strings length 4–128, leading zeros/symbols preserved; collision checks against primary password, other secondary scopes and legacy poison verifier.
- Poison activation: durable stage marker (`wiping`/`installed`) with commit; authenticates poison scope, wipes decoy + primary content/protections, copies poison raw files/DB rows into primary, installs poison credential as primary protection wrapping poison VMK, cleans secondary scopes/backups/legacy secrets; crash recovery finalizes stage `installed` on next primary unlock or clears stale `wiping` marker when old primary still unlocks. Legacy verifier-only poison PIN activates without onboarding and promotes PIN to primary password.
- Poison Decoy Photos: independent encrypted copies in poison scope (fresh UUID, max 10) managed from primary settings via `PoisonDecoyPhotoManager`.
- Decoy Vault: separate credential opens isolated decoy scope; managed from primary settings (`DecoyVaultSheet`) with photo copies via `DecoyVaultContentManager`; decoy session hides security/backup/reset/poison/decoy preferences in `SettingsViewModel` and blocks primary password change; decoy reset only wipes decoy scope.
- Localization: English + Persian complete; all 15 locale files updated for changed/new strings (463/463 keys, placeholders preserved); `supportsRtl=true` already present and RTL-aware padding utils retained.
- Tests: CredentialPolicy, ScopeKeyBackupCrypto, ScopeVaultManager, PoisonPinViewModel, DecoyVaultViewModel, UnlockViewModel (3 outcomes), ResetVaultUseCase, VaultLifecycle.
- Verification: FOSS CI workflow dispatch (`testFossDebugUnitTest` + `assembleFossDebug`), artifact `photok-foss-debug-apk`. Play job requires private pro submodule unavailable in fork.

## Phase 6 Debug/audit pass (post-release hardening)
- Poison activation ordering fixed: old primary protections/legacy secrets are revoked first, then real content/decoy wiped, poison content promoted, new primary protection installed, then secondary cleanup; crashes before install resume with poison credential, crashes after install finalize on next primary unlock.
- `AppNavViewModel` keeps routing to Unlock while a poison activation stage marker is pending (never first-run onboarding after interruption).
- `ScopeVaultManager.wipeScope` now revokes protection, clears VMK backup, erases content and deletes DB strictly, propagating failures (no partial-success reporting).
- `ResetVaultUseCase` revokes protections before erasing content; backup restore and decoy/poison content mutations are guarded to the primary session; decoy settings hide screenshot toggle.
- `UnlockViewModel` guards duplicate/concurrent unlock attempts and lockout; change-password shows distinct collision error for secondary credentials.
- Localized poison wording updated in ru/sv/zh-CN/zh-TW; Play CI gated to upstream repo, FOSS CI remains target.
