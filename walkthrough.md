# Security Summary

**Reviewed Files**: 14
**Issues Resolved**: 8

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Email Verification Enforcement | `firestore.rules` | 33 | Signed-in accounts without `email_verified == true` could claim admin codes, register as workspace members, or write access logs using an unverified token email. | Critical | Fixed | Added `hasVerifiedEmail()` requiring `request.auth.token.email_verified == true` and enforced it across all admin activation, member join/update, and access-log rules. |
| Client Auth & Test-Hook Guard | `app/src/main/java/com/example/ui/PersonnelViewModel.kt` | 201 | `isRobolectricRuntime()` checked only `Build.FINGERPRINT` without `BuildConfig.DEBUG`, and `enterAuthenticatedAdministrator()` / `resolveAdminAccessAfterAuth()` accepted caller emails when `Firebase.auth.currentUser` was missing or unverified. | High | Fixed | Guarded `isRobolectricRuntime()` and `setRobolectricTestRole()` with `BuildConfig.DEBUG`, required verified `Firebase.auth.currentUser` matching the email, and reset admin state on failure. |
| Unverified Email Sign-In Gate | `app/src/main/java/com/example/auth/UserAuthHelper.kt` | 70 | Email/password sign-in and auto sign-in allowed sessions whose `isEmailVerified` flag was `false` to proceed into authenticated flows. | High | Fixed | Rejected unverified accounts with `ERROR_EMAIL_NOT_VERIFIED` during email sign-in and auto sign-in and mapped the error in the portal UI. |
| Persona Lock Bypass | `firestore.rules` | 627 | An approved member could reset `boundPersonnelId` back to `0` on the same workspace key and select a different colleague profile on next launch. | Critical | Fixed | Restricted member self-updates on the same `joinedKeyCode` to keep `boundPersonnelId` immutable once bound (`> 0`), allowing reset to `0` only when joining a different key. |
| Suspended Admin Member Read Access | `firestore.rules` | 118 | `isActiveApprovedMember()` checked only workspace and member approval status, so members of a paused or revoked sub-admin workspace could still read data. | High | Fixed | Added a check in `isActiveApprovedMember()` denying reads whenever `approved_admins/{adminUid}` exists with `status != 'ACTIVE'`. |
| Capacity Limit Enforcement | `app/src/main/java/com/example/cloud/FirestoreCloudSyncManager.kt` | 1947 | Manual approval of pending workspace members and rejoining on existing keys needed strict `maxMembers` slot checks consistent across server rules and client logic. | Medium | Fixed | Added active-member capacity validation before approving a member and added `isValidRejoinForKey()` in rules so returning approved members keep their seat without exceeding `maxMembers`. |
| Locked Screen Deep-Link Dispatch | `app/src/main/java/com/example/MainActivity.kt` | 691 | Notification deep-link extras could mutate navigation state and consume pending notification keys before the user finished role selection or PIN/biometric unlock. | Medium | Fixed | Deferred `pendingNotificationKey` clearing and deep-link navigation until `currentAccessRole != AppAccessRole.UNSELECTED && !isLocked`. |
| Cache Sharing & Device-Transfer Backup Exposure | `app/src/main/res/xml/file_paths.xml` | 3 | `FileProvider` exposed the entire app `cacheDir` root (`path="."`), and `data_extraction_rules.xml` omitted explicit `<device-transfer>` exclusions for app preferences and database files. | Medium | Fixed | Moved report/backup exports into `cacheDir/reports`, restricted `file_paths.xml` to `reports/` and `updates/`, and excluded all sensitive `sharedpref` files and `personnel_leaves_db*` under `<device-transfer>`. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Cloud Sync Reconciliation | `app/src/main/java/com/example/cloud/FirestoreCloudSyncManager.kt` | Clean Admin cloud reconciliation checks `!snapshot.metadata.isFromCache` before allowing local deletion of missing leaves or permanence rows so offline cache snapshots never wipe local records. |
| Server-Side Role & Key Authorization | `firestore.rules` | Super Admin access is bound to the exact verified email and UID rules; sub-admins require an active approved code or Super Admin grant; single-key reads prevent listing activation keys. |
| Appearance & Optics Cloud Sync | `app/src/main/java/com/example/cloud/FirestoreSyncModels.kt` | Admin appearance settings (`personnelViewMode` and `liquidGlassOpticsJson`) are validated by schema and synced across all 24 settings fields in `preferences/app_settings`. |
| Exported Component Isolation | `app/src/main/AndroidManifest.xml` | Internal receivers and `FileProvider` are non-exported; `FileProvider` URI grants are temporary and scoped strictly to `reports/` and `updates/`. |
| Local Test & Emulator Coverage | `firestore.test.js` | Verified by 13 Firestore Security Rules emulator tests covering role isolation, email verification enforcement, persona binding lock, and revoked-admin lockouts. |

## PoC Verification

### 1. Unverified Email Token Rejected Across Server Rules and Client Sign-In

#### Summary
| Field | Value |
|---|---|
| Issue Type | Missing Email Verification Enforcement |
| Impact | Critical |
| Affected File | `firestore.rules:33`, `app/src/main/java/com/example/auth/UserAuthHelper.kt:70`, `app/src/main/java/com/example/ui/PersonnelViewModel.kt:1784` |
| Test Scenario | A Firebase user authenticates with `{ uid: 'attacker-uid', email: 'victim@example.com', email_verified: false }` and attempts to claim an admin activation code, join a workspace as a member, or enter Admin mode on the client. |

#### How It Was Fixed
Added `hasVerifiedEmail()` in `firestore.rules` requiring `request.auth.token.email_verified == true` on all email-matched rules, and blocked unverified Firebase users inside `UserAuthHelper`, `FirestoreCloudSyncManager`, and `PersonnelViewModel`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Unverified request writes to `/admin_activation_codes/{code}`, `/approved_admins/{uid}`, or `/users/{adminUid}/members/{uid}`. | Request enters Firestore rules |
| 2 | Evaluates `hasVerifiedEmail()` at `firestore.rules:33` (`request.auth.token.email_verified == true`). | Condition returns `false` |
| 3 | On the Android client, `UserAuthHelper.kt:70` and `PersonnelViewModel.kt:1784` inspect `user.isEmailVerified`. | Session is rejected (`PERMISSION_DENIED` on server, signed-out / error returned on client) — **Handled Safely** |

#### Conclusion
**Fix Verified** - Neither direct Firestore API calls nor client sign-in flows accept unverified email claims.

---

### 2. Persona Lock Cannot Be Reset Within the Same Workspace Key

#### Summary
| Field | Value |
|---|---|
| Issue Type | Improper Access Control on Self-Update Rule |
| Impact | Critical |
| Affected File | `firestore.rules:627` |
| Test Scenario | An `APPROVED` member with `boundPersonnelId = 1` sends a Firestore update setting `boundPersonnelId = 0` while keeping the same `joinedKeyCode` and `joinedKeyEpoch`. |

#### How It Was Fixed
Restricted member self-update rules on the same `joinedKeyCode` so `boundPersonnelId` can transition only from `0` to `> 0` once, and reset to `0` is permitted only when switching to a different `joinedKeyCode`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Member attempts `update({ boundPersonnelId: 0 })` on `/users/{adminUid}/members/{memberUid}` with unchanged `joinedKeyCode`. | Request reaches `members` update rule |
| 2 | Same-key branch checks `incoming().boundPersonnelId == existing().boundPersonnelId` or (`existing().boundPersonnelId == 0 && incoming().boundPersonnelId > 0`) at `firestore.rules:627-632`; rejoin branch checks `incoming().joinedKeyCode != existing().joinedKeyCode` at `firestore.rules:638`. | Both branches evaluate to `false` |
| 3 | Firestore rejects the write with `PERMISSION_DENIED` (verified in `firestore.test.js`). | **Handled Safely** |

#### Conclusion
**Fix Verified** - Approved users remain strictly locked to their bound colleague profile within the active workspace key.

---

### 3. Paused or Revoked Sub-Admin Immediately Blocks Member Data Reads

#### Summary
| Field | Value |
|---|---|
| Issue Type | Incomplete Workspace Revocation Check |
| Impact | High |
| Affected File | `firestore.rules:118` |
| Test Scenario | A Super Admin updates `/approved_admins/{subAdminUid}` to `status: 'PAUSED'` or `'REVOKED'`, and an `APPROVED` member of `{subAdminUid}` attempts to read `/users/{subAdminUid}/personnel/p1`. |

#### How It Was Fixed
Updated `isActiveApprovedMember(adminUid)` to deny reads if an `/approved_admins/{adminUid}` record exists whose `status` is anything other than `'ACTIVE'`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Member requests `get` on `/users/{subAdminUid}/personnel/p1`. | Request enters `canReadSharedDoc` at `firestore.rules:98` |
| 2 | Calls `isActiveApprovedMember(subAdminUid)` at `firestore.rules:114`, which evaluates `(!exists(approvedAdminPath(adminUid)) || get(approvedAdminPath(adminUid)).data.status == 'ACTIVE')` at line 118. | `status == 'PAUSED'` fails check and returns `false` |
| 3 | Firestore rejects the read (`PERMISSION_DENIED`, verified in `firestore.test.js`). | **Handled Safely** |

#### Conclusion
**Fix Verified** - Suspending or revoking a sub-administrator immediately revokes read access for all linked members in that workspace.

---

### 4. Client Test Backdoors & Admin Escalation Fail Closed in Non-Test Builds

#### Summary
| Field | Value |
|---|---|
| Issue Type | Authentication Bypass via Test Hooks |
| Impact | High |
| Affected File | `app/src/main/java/com/example/ui/PersonnelViewModel.kt:201`, `app/src/main/java/com/example/MainActivity.kt:211` |
| Test Scenario | A non-debug runtime receives an intent with `EXTRA_ROBOLECTRIC_TEST_ROLE = "ADMINISTRATOR"` or invokes `enterAuthenticatedAdministrator()` with no verified `Firebase.auth.currentUser`. |

#### How It Was Fixed
Gated `isRobolectricRuntime()` and `applyRobolectricTestRoleIfAny()` behind `BuildConfig.DEBUG` and required a live verified `Firebase.auth.currentUser` matching the normalized admin email in `enterAuthenticatedAdministrator()`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Intent with test extra or unauthenticated `enterAuthenticatedAdministrator()` call enters `MainActivity.kt:211` / `PersonnelViewModel.kt:1776`. | Enters auth gate |
| 2 | `isRobolectricRuntime()` evaluates `BuildConfig.DEBUG && ...` (`PersonnelViewModel.kt:201`), and `hasVerifiedFirebaseSession` verifies `currentUser != null && currentUser.isEmailVerified` (`PersonnelViewModel.kt:1784`). | Guard fails in production or unauthenticated state |
| 3 | Admin preferences are cleared and the function returns `false`. | **Handled Safely** |

#### Conclusion
**Fix Verified** - Test role overrides are stripped in release builds and Administrator state always fails closed without a verified Firebase session.

---

### 5. Deep Links Wait Until Lock Screen and Role Selection Complete

#### Summary
| Field | Value |
|---|---|
| Issue Type | Lock Screen & Role-Gate Navigation Bypass |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/MainActivity.kt:691` |
| Test Scenario | While the app has `isLocked == true` or `currentAccessRole == UNSELECTED`, an Intent launches `MainActivity` with `open_permanence = true` or `personnel_id = 5` and `notif_key = "..."`. |

#### How It Was Fixed
Added `currentAccessRole` and `isLocked` as keys and preconditions on the `LaunchedEffect` that processes notification navigation and consumes `pendingNotificationKey`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Notification intent arrives at `MainActivity.kt:221` while app is locked. | Deep-link state stored in memory |
| 2 | `LaunchedEffect` in `LeaveTrackerMainApp` (`MainActivity.kt:691`) evaluates `currentAccessRole != AppAccessRole.UNSELECTED && !isLocked`. | Condition is `false`; navigation does not fire |
| 3 | User passes role gate and PIN/biometric unlock, turning condition `true`. | Navigation proceeds safely after unlock — **Handled Safely** |

#### Conclusion
**Fix Verified** - Locked screens and unselected role states cannot be bypassed by notification intents.

---

### 6. Least-Privilege FileProvider Sharing & Device-Transfer Backup Exclusions

#### Summary
| Field | Value |
|---|---|
| Issue Type | Overly Broad Temp-File Sharing and Local Backup Scope |
| Impact | Medium |
| Affected File | `app/src/main/res/xml/file_paths.xml:3`, `app/src/main/java/com/example/util/PdfExporter.kt:232`, `app/src/main/res/xml/data_extraction_rules.xml:12` |
| Test Scenario | Another app receives a temporary `FileProvider` content URI for a generated PDF report, or an Android device-to-device transfer runs backup extraction. |

#### How It Was Fixed
Moved report and JSON export output into `cacheDir/reports`, restricted `file_paths.xml` to `reports/` and `updates/`, and excluded all sensitive preference files and `personnel_leaves_db*` from `<device-transfer>` in `data_extraction_rules.xml`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Report/backup file is created in `PdfExporter.kt:232` / `ExportDialog.kt:729` inside `File(context.cacheDir, "reports")`. | Confined to subdirectory |
| 2 | `FileProvider` resolves URI against `file_paths.xml:3-4` (`reports/` and `updates/` only). | Root cache and unrelated temp files unreachable |
| 3 | Device-transfer extraction evaluates `data_extraction_rules.xml:12-20`. | Auth/session preferences and local Room DB excluded — **Handled Safely** |

#### Conclusion
**Fix Verified** - URI grants are strictly limited to export/update subdirectories and local credentials are excluded from automated transfers.
