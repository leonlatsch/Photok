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
- [ ] Phase 3a Foundation (Agent A): VaultScope, Session scope, VaultDatabaseManager, routing repositories, scoped storage, scoped VaultProtectionRepository/VaultService, scoped reset/erase/backup, cancellation safety, AppScope SupervisorJob.
- [ ] Phase 3b Quick wins (Agent B, parallel): remove abc123/debug vault backdoor, ImageViewer runBlocking, ThumbnailGenerator recycle, PasswordField a11y/IME, RTL utils/layouts/drawables, allowBackup hardening, RestoreBackup progress.
- [ ] Phase 3c Credentials & Poison (Agent C, after A): poison/decoy services/backups, auth resolver, activation use case, collision checks, legacy fallback, reset/change integration, tests.
- [ ] Phase 3d Decoy Vault management & UI (Agent D, after A): decoy vault service/repo, management screen, settings entries, session restrictions, copy/import/albums/reorder, RTL.
- [ ] Phase 3e Localization (Agent E, after UI): English + fa complete, other locales, RTL strings review, tests.
- [ ] Phase 4 Integration: conflict resolution, compile/test via GitHub Actions, fix failures.
- [ ] Phase 5 Final review: debug/temp check, security review, docs/PR notes, commits + APK artifact.

## Verification
- Local environment lacks JDK/Android SDK. Use GitHub Actions `CI` workflow dispatch for `testFossDebugUnitTest` + `assembleFossDebug`; download artifact / release APK after green.
- Add/adjust unit tests for PoisonPinService, auth resolver, activation, decoy manager, collision, unlock flows, scoping; keep existing tests green.
