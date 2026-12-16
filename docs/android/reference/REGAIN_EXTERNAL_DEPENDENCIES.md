# ReGain External Dependencies (`ai.regainapp` v78.4.2204)

**Document ID:** `DEP-INV-001`  
**Sources:** `jadx_res/resources/*.properties`, `zip_inventory.json`, raw DEX `class_defs` package counts, `AndroidManifest.xml`, and `MyApplication.onCreate()` (`ev_56c22670...`).

---

## 1. Version-Verified Google Play / Firebase Libraries (`*.properties`)

| Library | Version | Purpose |
|---|---|---|
| `billing` | `8.0.0` | Google Play Billing |
| `app-update` / `app-update-ktx` | `2.1.0` | Play In-App Updates (used in `HomePageActivity`) |
| `review` / `review-ktx` | `2.0.2` | Play In-App Review |
| `firebase-analytics` | `22.1.2` | Analytics |
| `firebase-annotations` | `16.2.0` | Firebase annotations |
| `firebase-measurement-connector` / `play-services-measurement*` | `20.0.1` / `22.1.2` | Measurement SDK |
| `play-services-cloud-messaging` | `17.2.0` | Push notifications (FCM) |
| `play-services-auth` / `auth-api-phone` / `auth-blockstore` | `21.1.1` / `18.0.2` / `16.4.0` | Google Sign-In & Credential backup |
| `googleid` | `1.1.1` | Credential Manager Google ID token |
| `play-services-ads-identifier` | `18.0.0` | Advertising ID |
| `play-services-base` / `basement` / `tasks` / `stats` | `18.5.0` / `18.5.0` / `18.2.0` / `17.0.2` | Play Services core |
| `play-services-location` / `maps` / `places-placereport` | `19.0.0` / `17.0.0` / `17.0.0` | Location / maps SDKs |
| `play-services-wallet` / `fido` / `identity` / `time` | `18.1.3` / `21.0.0` / `17.0.0` / `16.0.1` | Wallet / passkeys / time |

---

## 2. Other Packaged Third-Party SDKs (Verified by DEX / Assets / Manifest)

| SDK / Library | Evidence | DEX Class Defs | Purpose |
|---|---|---:|---|
| RevenueCat (`com.revenuecat`) | DEX + Manifest (`PaywallActivity`, `CustomerCenterActivity`) + `HomePageActivity` | 3,601 | Subscriptions & paywalls |
| Razorpay (`com.razorpay`) | DEX + `res/raw/rzp_config_customui.json` + `otpelf.js` + `UpiChooserSelectionReceiver` | 219 | India/UPI payments |
| Logback / SLF4J (`ch.qos`, `org.slf4j`) | DEX + `assets/logback.xml` + `MyApplication.onCreate()` | 460 + 57 | Structured logging |
| PostHog (`com.posthog`) | DEX | 49 | Product analytics / feature flags |
| Segment (`com.segment`) | DEX | 33 | Event routing |
| OpenPanel & Jitsu | `MyApplication.onCreate()` (`logMetaIdentifiersToOpenPanel`, `jitsuStaging`) | obfuscated | Dual-write analytics |
| Facebook SDK (`com.facebook`) | DEX + Manifest (`FacebookActivity`, `FacebookInitProvider`) | 27 | Attribution / SSO |
| AndroidX Glance (`androidx.glance`) | DEX + `res/layout/box_*` + receivers | 74 | Compose-style home widgets |
| AndroidX CameraX (`androidx.camera`) | DEX + `libimage_processing_util_jni.so`, `libsurface_util_jni.so` | 103 | Study stamp capture |
| AndroidX Media3 (`androidx.media3`) | DEX | 60 | Audio/video playback |
| AndroidX DataStore / Work / Credentials / Lifecycle / Compose | DEX | 82 / 21 / 30 / 70 / 24 | Core Jetpack stack |
| Retrofit (`retrofit2.http`) + OkHttp (`okhttp3/`) | DEX + archive root | 25 | REST networking |
| Kotlinx Serialization / Coroutines | DEX | 20 / 11 | Serialization & async |
| Glide (`com.bumptech`) | DEX | 34 | Image loading |
| CanHub Image Cropper (`com.canhub`) | DEX + `CropImageActivity` | 10 | Image cropping |
| Airbnb Showkase (`com.airbnb.android.showkase`) | Manifest + strings | obfuscated | Compose component catalog |
| AndroidSVG (`p694y3.c`) | `Nv.g.c()` | obfuscated | Runtime Open Peeps SVG rendering |
| Lottie Compose | `U.k.e()`, `Uf.c.m`, `Ug.g.p` | obfuscated | dotLottie / Lottie rendering |
| `io.michaelrocks.libphonenumber` | `assets/io/michaelrocks/libphonenumber/` (543 files) | obfuscated | Phone number parsing |
| Three.js `r128` (MIT) | `assets/ob_hammer/scene.html` | JS in WebView | 3D hammer offer scene |

*(Exact versions for non-`.properties` third-party libraries are UNKNOWN unless embedded in `META-INF/*.version` files; not expanded in Gate 1.)*

---

## 3. Recommendation for The Future You

Do **not** adopt ReGain's analytics/monetization bloat (RevenueCat, Razorpay, PostHog, Segment, OpenPanel, Jitsu, Facebook SDK, Showkase, libphonenumber, CameraX, Glance, Three.js). Future You already has Hilt, Compose, Navigation Compose, Room, DataStore, WorkManager, Media3, Coil, Retrofit, and OkHttp — sufficient for P0 and P1.
