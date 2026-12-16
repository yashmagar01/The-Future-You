# ReGain Manifest Analysis (`ai.regainapp` v78.4.2204)

**Evidence ID:** `APK-MANIFEST-001`  
**Sources:** `jadx 1.5.6 --no-src` decoded `AndroidManifest.xml` (86,233 B), `aapt2 dump xmltree`, and REA `inspect_android_package` (`ev_e7755af2f9f47f764bface8bc1b7f5b8913a67e5c6b90dc628dbc2cfc70a02d1`).

---

## 1. Core Package & Application Declarations

| Attribute | Value | Classification |
|---|---|---|
| `package` | `ai.regainapp` | DIRECT (High) |
| `versionCode` / `versionName` | `2204` / `78.4.2204` | DIRECT (High) |
| `minSdkVersion` / `targetSdkVersion` | `24` / `36` | DIRECT (High) |
| `android:name` | `ai.blox100.MyApplication` (JADX prints `p014ai.blox100.MyApplication`) | DIRECT (High) |
| `android:theme` | `@style/AppTheme.Dark.SplashScreen` | DIRECT (High) |
| `android:allowBackup` | `false` | DIRECT (High) |
| `android:supportsRtl` | `true` | DIRECT (High) |
| `android:extractNativeLibs` | `false` (16 KB page-aligned libs) | DIRECT (High) |
| `android:fullBackupContent` | `@xml/backup_rules` (excludes `sharedpref/secure_prefs.xml`) | DIRECT (High) |
| `android:dataExtractionRules` | `@xml/data_extraction_rules` (excludes `sharedpref/secure_prefs.xml` from cloud backup & device transfer) | DIRECT (High) |
| `android:networkSecurityConfig` | `@xml/network_security_config` | DIRECT (High) |
| `android:localeConfig` | `@xml/_generated_res_locale_config` (86 selectable string locales per REA `decode_android_resources`) | DIRECT (High) |
| `android:appComponentFactory` | `androidx.core.app.CoreComponentFactory` | DIRECT (High) |

### Network Security Config (`res/xml/network_security_config.xml`)
- `<base-config cleartextTrafficPermitted="false">` trusting `system` CAs only.
- `<domain-config cleartextTrafficPermitted="false">` for `regainapp.ai` (`includeSubdomains="true"`), trusting `system`, `@raw/lets_encrypt_roots`, and **`user`** certificates (notably permissive for a production domain — likely for QA/debugging proxies; **do not copy** `user` trust anchor in Future You release builds).

---

## 2. Component Counts & Exported Surface (REA `inspect_android_package`)

| Kind | Count | Notes |
|---|---:|---|
| `activity` | 34 | Core app activities + overlays + billing/auth/Showkase |
| `activity-alias` | 28 | Dynamic streak app icons targeting `ai.blox100.HomePageActivity` (only `StreakIcon_default` enabled by default) |
| `service` | 28 | Monitoring, accessibility, overlays, media playback, alarm, Glance widgets, WorkManager, Firebase |
| `receiver` | 56 | Widgets, alarms, notification dismiss/restart, WorkManager, Razorpay, Facebook, Firebase |
| `provider` | 8 | FileProvider, InitializationProvider (**declared twice**), WidgetVisibilityProvider, PaymentsFileProvider, CropFileProvider, FirebaseInitProvider, FacebookInitProvider |
| **Total** | **154** | `exported`: `71` true, `78` false, `5` unknown (`4` components set nonliteral `android:enabled`) |

---

## 3. Permissions (29 Declared)

- **Core Digital Wellbeing / Blocking (out of scope for Future You):** `PACKAGE_USAGE_STATS`, `SYSTEM_ALERT_WINDOW`, `QUERY_ALL_PACKAGES`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `USE_EXACT_ALARM`, `SCHEDULE_EXACT_ALARM` (`maxSdkVersion=32`), `USE_FULL_SCREEN_INTENT`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE_SPECIAL_USE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`.
- **Standard App / Media:** `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `POST_NOTIFICATIONS`, `VIBRATE`, `WAKE_LOCK`, `CAMERA`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion=28`), `READ_BASIC_PHONE_STATE`.
- **Monetization / Attribution / Ads / Push:** `com.android.vending.BILLING`, `com.google.android.gms.permission.AD_ID`, `ACCESS_ADSERVICES_ATTRIBUTION`, `ACCESS_ADSERVICES_AD_ID`, `ACCESS_ADSERVICES_CUSTOM_AUDIENCE`, `ACCESS_ADSERVICES_TOPICS`, `com.google.android.c2dm.permission.RECEIVE`, `BIND_GET_INSTALL_REFERRER_SERVICE`, `ai.regainapp.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.

*(Future You only needs `INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, `WAKE_LOCK`, and optionally `POST_NOTIFICATIONS` if reminders are added later.)*

---

## 4. Key App-Owned Activities & Deep Links

| Activity | Exported | LaunchMode / Orient | Deep Links / Purpose |
|---|---|---|---|
| `ai.blox100.HomePageActivity` | `true` | standard / portrait | Main Compose host (`AppTheme.Dark.SplashScreen`). Handles `https://link.regainapp.ai`, `join.regainapp.ai`, `gift.regainapp.ai`, `invite.regainapp.ai`, `regainapp://internal`. Target of all 28 `StreakIcon_*` launcher aliases. |
| `ai.blox100.SubscriptionActivity` | `true` | standard / portrait | `https://subscription.regainapp.ai`, `regainapp://subscription`. |
| `ai.blox100.OverlayActivity` | `true` | `singleInstance` / portrait | `regainapp://overlay` (`Theme.Transparent`). |
| `ai.blox100.OverlayActivitySupportsLandscape` | `true` | `singleInstance` | `regainapp://overlay_supports_landscape`. |
| `ai.blox100.PermissionStepsOverlayActivity` | `true` | `singleInstance` / portrait | `regainapp://permission_steps_overlay`. |
| `ai.blox100.PMTagOverlayActivity` | `true` | `singleInstance` / portrait | `regainapp://pm_tag_overlay` (`Theme.Transparent_80`). |
| `ai.blox100.AccessibilityPermissionActivity` | `true` | `singleInstance` / portrait | `regainapp://accessibility_permission`. |
| `ai.blox100.BlockShortsOverlayActivity` | `true` | `singleInstance` / portrait | `regainapp://bl_overlay`. |
| `ai.blox100.FTOverlayActivity` | `true` | `singleTop` / user | `regainapp://ft_overlay` (Focus Timer overlay). |
| `ai.blox100.BlockProtectionActivity` | `true` | `singleInstance` / portrait | `regainapp://block_protection`. |
| `ai.blox100.ProxyLauncherActivity` | `true` (`enabled=false`) | `Theme.NoDisplay` | Launcher proxy (`MAIN`). |
| `ai.blox100.feature_c68.alarm.C68AlarmActivity` | `false` | `singleTop` / portrait | Alarm screen. |
| `ai.blox100.feature_creator_mode.presentation.CreatorDemoToggleActivity` | `false` | — | Internal creator demo toggle. |
| `ai.blox100.core_analytics.presentation.AnalyticsScreenshotPreviewActivity` | `false` | `singleTop` | Analytics screenshot preview. |
| `ai.regainapp.showcase.MainActivity` / `CustomBrowserActivity` | `false` | — | Showcase / preview activities. |
| `com.airbnb.android.showkase.ui.ShowkaseBrowserActivity` | `null` (implicit false on API 31+) | — | **Design-system catalog browser** (Airbnb Showkase) left compiled into the APK. |

*(Third-party billing/auth/cropper activities omitted from core flow: RevenueCat Paywall/CustomerCenter/Amazon, Play Billing ProxyBillingActivity, Facebook SDK, CanHub CropImageActivity.)*

---

## 5. Key App-Owned Services

- `ai.blox100.services.MyMonitorService` (`exported=true`, `fgs=specialUse`)
- `ai.blox100.services.MyMonitorInAppBlockService` (`BIND_ACCESSIBILITY_SERVICE`, `res/xml/accessibility_service_config.xml`)
- `ai.blox100.NotificationListener` (`BIND_NOTIFICATION_LISTENER_SERVICE`)
- `ai.blox100.services.FocusTimerNotificationService` (`fgs=specialUse`)
- `ai.blox100.services.MediaPlayerService` (`fgs=specialUse`)
- `ai.blox100.services.MyFirebaseMessagingService`
- `ai.blox100.floating_bubble.{FTOverlayService,PMFloatingButtonService,ActiveBlocksFloatingButtonService}`
- `ai.blox100.feature_c68.alarm.C68AlarmService` (`fgs=mediaPlayback`)
- `ai.blox100.feature_user_signin.service.RestoreBackupService` (`fgs=specialUse`)

---

## 6. Notable Meta-Data Keys (Secret Values Redacted)

- `com.facebook.sdk.ApplicationId`, `com.facebook.sdk.ClientToken` (resource refs)
- `google_analytics_adid_collection_enabled`
- `com.google.android.play.billingclient.version` (`8.0.0` per `billing.properties`)
- `com.google.android.gms.version`
- `com.android.vending.merged.merged__`, `com.android.vending.merged` (`@xml/splits0`), `com.android.vending.derived.apk.id` (split-merge provenance indicators)
- `com.android.stamp.source`, `com.android.stamp.type`
