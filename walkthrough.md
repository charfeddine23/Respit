# Security Summary

**Reviewed Files**: 26
**Issues Resolved**: 14

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Email Verification Enforcement | `firestore.rules` | 33 | Signed-in accounts without `email_verified == true` could claim admin codes, register as workspace members, delete pending admin requests, or read approved workspace collections using an unverified token email. | Critical | Fixed | Enforced `hasVerifiedEmail()` across `isActiveApprovedMember()`, `admin_access_requests` delete, and all admin activation, member join/update, and access-log rules. |
| Fail-Closed Biometric Lock Screen | `app/src/main/java/com/example/ui/components/BiometricLockScreen.kt` | 117 | If `LocalContext.current` was wrapped or was not a `FragmentActivity`, `triggerBiometricPrompt()` fell into an `else` branch that invoked `onUnlockSuccess()`, bypassing the lock screen. | Critical | Fixed | Added `findFragmentActivity()` to unwrap `ContextWrapper` chains and changed the fallback branch to fail closed by displaying an error banner without unlocking. |
| Google Sign-In Email Verification & Activity Lookup | `app/src/main/java/com/example/auth/UserAuthHelper.kt` | 48 | `isSignedIn()`, `attemptAutoSignIn()`, and `onGoogleSignInClicked()` accepted unverified Firebase sessions, and direct `context as? Activity` cast failed when Compose wrapped the host context. | High | Fixed | Enforced `isEmailVerified` across `isSignedIn()` and Google Sign-In completions (signing out unverified users) and added `findActivity()` unwrapping. |
| Client Auth & Test-Hook Guard | `app/src/main/java/com/example/ui/PersonnelViewModel.kt` | 201 | `isRobolectricRuntime()` checked only `Build.FINGERPRINT` without `BuildConfig.DEBUG`, and `enterAuthenticatedAdministrator()` accepted caller emails without a matching verified `Firebase.auth.currentUser`. | High | Fixed | Guarded `isRobolectricRuntime()` and `setRobolectricTestRole()` with `BuildConfig.DEBUG`, required verified `Firebase.auth.currentUser` matching the email, and reset admin state on failure. |
| Persona Lock Bypass & Rejoin Status Loss | `firestore.rules` | 606 | An approved member could reset `boundPersonnelId` back to `0` on the same key, mutate `joinedAtMillis`, or be forced back to `PENDING` on same-key rejoin when `requireApproval == true`. | Critical | Fixed | Pinned `joinedAtMillis` and `boundPersonnelId` on same-key member updates, preserved `APPROVED` when rejoining on the same active key epoch (`isValidRejoinForKey`), and mirrored epoch validation on client rejoin. |
| Suspended Admin Member Read Access | `firestore.rules` | 118 | `isActiveApprovedMember()` checked only workspace and member approval status, so members of a paused or revoked sub-admin workspace could still read data. | High | Fixed | Added a check in `isActiveApprovedMember()` denying reads whenever `approved_admins/{adminUid}` exists with `status != 'ACTIVE'`. |
| Durable Offline Deletions & Member Sync | `app/src/main/java/com/example/cloud/FirestoreCloudSyncManager.kt` | 185 | Deleting personnel or permanence rows offline could allow remote snapshots to resurrect deleted entries before deletion propagated, and `ensureAdminWorkspaceInitialized()` temporarily reset `activeAllowedMemberUids` to empty. | High | Fixed | Added durable preference-backed pending delete sets for personnel and permanence keys wired into `PersonnelViewModel` delete/clear/import/undo paths, retained `hasDirtyLocalEdits` until remote deletes succeed, and preserved `approvedUids` on workspace init. |
| CSV Spreadsheet Formula Injection | `app/src/main/java/com/example/ui/PersonnelViewModel.kt` | 3512 | `generateCsvContent()` quoted values without neutralizing leading formula triggers (`=`, `+`, `-`, `@`, tabs, or newlines), risking formula execution when exported CSV files are opened in spreadsheet apps. | Medium | Fixed | Added `formatCsvCell()` to normalize embedded CR/LF newlines and prefix a leading apostrophe before quoting cells starting with formula trigger characters. |
| Dialog Screenshot Shield Consistency | `app/src/main/java/com/example/ui/components/SideNavigationDrawerContent.kt` | 291 | `ThemeEnginePickerDialog` and the access-log confirmation `LiquidGlassConfirmDialog` omitted `isNoScreenshotEnabled`, dropping `FLAG_SECURE` while open. | Medium | Fixed | Forwarded `isNoScreenshotEnabled` to both dialogs so screenshot protection stays active across every drawer modal. |
| Main-Thread & Unbounded JSON Import | `app/src/main/java/com/example/ui/components/ExportDialog.kt` | 136 | Selected backup files were read synchronously on the main thread with no size limit, risking UI freezes or out-of-memory crashes on oversized documents. | Medium | Fixed | Moved document stream reading onto `Dispatchers.IO` inside `scope.launch` and enforced a 5 MB read cap before parsing. |
| Capacity Limit Enforcement | `app/src/main/java/com/example/cloud/FirestoreCloudSyncManager.kt` | 1947 | Manual approval of pending workspace members and rejoining on existing keys needed strict `maxMembers` slot checks consistent across server rules and client logic. | Medium | Fixed | Added active-member capacity validation before approving a member and aligned `isValidRejoinForKey()` so returning approved members keep their seat without exceeding `maxMembers`. |
| Locked Screen Deep-Link Dispatch | `app/src/main/java/com/example/MainActivity.kt` | 691 | Notification deep-link extras could mutate navigation state and consume pending notification keys before the user finished role selection or PIN/biometric unlock. | Medium | Fixed | Deferred `pendingNotificationKey` clearing and deep-link navigation until `currentAccessRole != AppAccessRole.UNSELECTED && !isLocked`. |
| Analytics Localization & DST Countdown & Banner Severity | `app/src/main/java/com/example/data/LeaveAnalytics.kt` | 282 | Orphan historical leave stats omitted `fullNameLatin`, `ScheduledLeavesDialog` divided timestamps by `86_400_000L` (off by 1 across DST transitions), and `UserLoginScreen` styled `infoMessage` as an error while passing revocation notices as `infoMessage`. | Low | Fixed | Populated `fullNameLatin` on orphan stats, switched scheduled-leave countdowns to `Personnel.signedDaysBetween()`, styled `infoMessage` cleanly (`isError = false`), and routed workspace revocation notices through `errorMessage`. |
| Cache Sharing & Device-Transfer Backup Exposure | `app/src/main/res/xml/file_paths.xml` | 3 | `FileProvider` exposed the entire app `cacheDir` root (`path="."`), and `data_extraction_rules.xml` omitted explicit `<device-transfer>` exclusions for app preferences and database files. | Medium | Fixed | Moved report/backup exports into `cacheDir/reports`, restricted `file_paths.xml` to `reports/` and `updates/`, and excluded all sensitive `sharedpref` files and `personnel_leaves_db*` under `<device-transfer>`. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Cloud Sync Reconciliation | `app/src/main/java/com/example/cloud/FirestoreCloudSyncManager.kt` | Clean Admin cloud reconciliation checks `!snapshot.metadata.isFromCache` before allowing local deletion of missing records and filters out durable offline-deleted personnel, leaves, and permanence keys until cloud deletion confirms. |
| Server-Side Role & Key Authorization | `firestore.rules` | Super Admin access is bound to the exact verified email and UID rules; sub-admins require an active approved code or Super Admin grant; approved members require verified emails, valid epochs, and active workspaces. |
| Appearance & Optics Cloud Sync | `app/src/main/java/com/example/cloud/FirestoreSyncModels.kt` | Admin appearance settings (`personnelViewMode` and `liquidGlassOpticsJson`) are validated by schema and synced across all 24 settings fields in `preferences/app_settings`. |
| Exported Component Isolation | `app/src/main/AndroidManifest.xml` | Internal receivers and `FileProvider` are non-exported; `FileProvider` URI grants are temporary and scoped strictly to `reports/` and `updates/`. |
| Local Test & Emulator Coverage | `firestore.test.js` & `SecurityAndBugFixesRobolectricTest.kt` | Verified by 14 Firestore Security Rules emulator tests and 148 passing Android unit and Robolectric tests covering role isolation, email verification enforcement, fail-closed biometric lock, durable offline deletes, CSV sanitization, and DST scheduling. |

## PoC Verification

### 1. Unverified Email Token Rejected Across Server Rules and Client Sign-In

#### Summary
| Field | Value |
|---|---|
| Issue Type | Missing Email Verification Enforcement |
| Impact | Critical |
| Affected File | `firestore.rules:33`, `app/src/main/java/com/example/auth/UserAuthHelper.kt:48`, `app/src/main/java/com/example/ui/PersonnelViewModel.kt:1784` |
| Test Scenario | A Firebase user authenticates with `{ uid: 'attacker-uid', email: 'victim@example.com', email_verified: false }` and attempts to read workspace data even with an `APPROVED` member doc, delete a `PENDING` admin request, or complete Google/email sign-in on the client. |

#### How It Was Fixed
Enforced `hasVerifiedEmail()` in `firestore.rules` (`request.auth.token.email_verified == true`) inside `isActiveApprovedMember()`, `admin_access_requests` delete, and all activation/member rules; updated `UserAuthHelper`, `FirestoreCloudSyncManager`, and `PersonnelViewModel` to sign out and reject any session where `isEmailVerified` is `false`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Unverified user attempts to read `/users/{adminUid}/personnel` or delete `/admin_access_requests/{uid}`. | Request enters Firestore rules |
| 2 | `isActiveApprovedMember()` (`firestore.rules:115`) and `allow delete` (`firestore.rules:495`) evaluate `hasVerifiedEmail()`. | Condition returns `false` |
| 3 | Client Google Sign-In (`UserAuthHelper.kt`) checks `signedInUser != null && signedInUser.isEmailVerified`. | Session is rejected and signed out (`PERMISSION_DENIED` on server, signed-out on client) — **Handled Safely** |

#### Conclusion
**Fix Verified** - Neither direct Firestore API calls nor client Google/email sign-in flows accept unverified email claims.

---

### 2. Fail-Closed Biometric Lock Screen Without FragmentActivity Fallback Unlock

#### Summary
| Field | Value |
|---|---|
| Issue Type | Authentication Lock Screen Bypass |
| Impact | Critical |
| Affected File | `app/src/main/java/com/example/ui/components/BiometricLockScreen.kt:117` |
| Test Scenario | `BiometricLockScreen` is hosted in a wrapped context (`ContextWrapper`) or non-`FragmentActivity` host and the user taps the unlock button. |

#### How It Was Fixed
Added `Context.findFragmentActivity()` to unwrap nested `ContextWrapper` instances and replaced the `else { onUnlockSuccess() }` fallback with an error banner update that leaves the app locked.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | User opens or taps unlock in `BiometricLockScreen.kt`. | `triggerBiometricPrompt()` executes |
| 2 | `context.findFragmentActivity()` unwraps `ContextWrapper` layers; returns `null` when no `FragmentActivity` exists. | Host activity resolved safely |
| 3 | When `null`, `authErrorFeedback` is populated and `onUnlockSuccess()` is never called (verified in `SecurityAndBugFixesRobolectricTest`). | **Handled Safely** |

#### Conclusion
**Fix Verified** - Wrapped contexts resolve the `FragmentActivity` reliably and missing hosts fail closed without unlocking.

---

### 3. Persona Lock, Immutability, and Same-Key Rejoin Approval Preservation

#### Summary
| Field | Value |
|---|---|
| Issue Type | Improper Access Control & State Demotion on Self-Update |
| Impact | Critical |
| Affected File | `firestore.rules:606`, `app/src/main/java/com/example/cloud/FirestoreCloudSyncManager.kt` |
| Test Scenario | An `APPROVED` member updates `boundPersonnelId = 0`, modifies `joinedAtMillis`, or rejoins with the same active key when `requireApproval == true`. |

#### How It Was Fixed
Pinned `joinedAtMillis` and `boundPersonnelId` on same-key member self-updates, checked `prev.joinedKeyEpoch >= keyData.minValidEpoch` in `isValidRejoinForKey()` and `joinWorkspaceByKey()` so already-approved members keep `APPROVED` status, and required key change for persona re-binding.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Member submits `update` on `/users/{adminUid}/members/{memberUid}` resetting `boundPersonnelId` or changing `joinedAtMillis`. | Request enters `members` update rule |
| 2 | Rule checks `incoming().joinedAtMillis == existing().joinedAtMillis` (`firestore.rules:636`) and same-key `boundPersonnelId` immutability. | Disallowed mutations return `false` (`PERMISSION_DENIED`) |
| 3 | Approved member rejoins using the same active `joinedKeyCode` with `requireApproval = true`. | `status` stays `APPROVED` (verified in `firestore.test.js`) — **Handled Safely** |

#### Conclusion
**Fix Verified** - Approved members remain bound to their persona and original join timestamp while retaining access cleanly on same-key rejoins.

---

### 4. Durable Offline Cloud Deletions Prevent Record Resurrection

#### Summary
| Field | Value |
|---|---|
| Issue Type | Offline Sync Resurrection Bug |
| Impact | High |
| Affected File | `app/src/main/java/com/example/cloud/FirestoreCloudSyncManager.kt:185`, `app/src/main/java/com/example/ui/PersonnelViewModel.kt` |
| Test Scenario | An administrator permanently deletes personnel or permanence records while offline, and a cached/remote Firestore snapshot arrives before deletions finish uploading. |

#### How It Was Fixed
Persisted `pendingDeletedPersonnelIds` and `pendingDeletedPermanenceKeys` in `SharedPreferences`, excluded pending deleted IDs inside remote merge/apply paths, and cleared pending IDs and `hasDirtyLocalEdits` only when remote deletes succeed.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Admin permanently deletes personnel, empties trash, clears/resets Room, or replaces data via import/undo. | `markPersonnelDeletedLocally` / `markPermanenceDeletedLocally` persists IDs |
| 2 | Cached/remote snapshot arrives via `applyRemoteStateAuthoritativeToLocal`. | Pending deleted IDs are filtered out (`SecurityAndBugFixesRobolectricTest`) |
| 3 | Connectivity resumes and `pushLocalDeltaToCloud()` deletes remote documents (`deletePersonnelDoc` / `deletePermanenceDoc` returns `true`). | Pending delete markers are cleared only after confirmed deletion — **Handled Safely** |

#### Conclusion
**Fix Verified** - Locally deleted personnel and permanence assignments cannot be resurrected by stale remote snapshots across offline restarts.

---

### 5. CSV Formula Injection Neutralization & Safe File/Window Handling

#### Summary
| Field | Value |
|---|---|
| Issue Type | CSV Formula Injection, Blocking File I/O, and Dialog Security Flags |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/ui/PersonnelViewModel.kt:3512`, `app/src/main/java/com/example/ui/components/ExportDialog.kt:136`, `app/src/main/java/com/example/ui/components/SideNavigationDrawerContent.kt:291` |
| Test Scenario | Exported CSV contains personnel notes or fields starting with `=`, `+`, `-`, `@`, `\t`, or embedded newlines; user imports an oversized backup file; user opens drawer dialogs with screenshot blocking enabled. |

#### How It Was Fixed
Added `PersonnelViewModel.formatCsvCell()` to collapse embedded newlines and prefix `'` before formula triggers; moved backup file reading in `ExportDialog` to `Dispatchers.IO` with a 5 MB cap; propagated `isNoScreenshotEnabled` to `ThemeEnginePickerDialog` and `LiquidGlassConfirmDialog`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `generateCsvContent()` formats each field through `formatCsvCell()`. | Leading triggers (`=`, `+`, `-`, `@`, `\t`, `\r`) prefixed with `'` (verified in `SecurityAndBugFixesRobolectricTest`) |
| 2 | User picks a JSON backup file in `ExportDialog`. | Stream reads on `Dispatchers.IO` and aborts cleanly above 5 MB |
| 3 | User opens Theme Picker or Clear Logs dialog when No-Screenshot is enabled. | `SyncDialogSecureWindow(enabled = true)` keeps `FLAG_SECURE` active — **Handled Safely** |

#### Conclusion
**Fix Verified** - CSV exports cannot trigger spreadsheet formulas, backup imports cannot block or exhaust main-thread memory, and privacy flags remain consistent across dialogs.
