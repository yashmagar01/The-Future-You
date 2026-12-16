# REA Environment Readiness

**Document ID:** `REA-ENV-001`  
**Verified:** 2026-12-14T15:19Z (UTC)  
**Target Reference:** `ai.regainapp_v78.4.2204_merged.apk` (SHA-256 `9457959594a2668c5339483aec03b0d23514cd201eb336bf95d44025b81d79a3`)  
**Official REA Reference Docs Consulted:** `android-analysis.md`, `apktool-resource-analysis.md`, `adb-device-analysis.md`, `installation.md`, `cli.md`, `mcp-contracts.md` (fetched from `github.com/morluto/rea` `main` branch into session scratch).

---

## 1. Capability Readiness Matrix

| Capability | Version | Available | Location / Configuration | Evidence / Exit Status |
|---|---|---|---|---|
| **REA MCP** | N/A (not registered) | No | `C:\Users\Yash\.gemini\config\mcp_config.json` currently has only `supabase`; left unmodified to avoid disrupting active MCP session and requiring client restart | `rea doctor` output (`state: missing` for `antigravity`) |
| **REA CLI** | `7.1.0` | **Yes** | `C:\Users\Yash\AppData\Roaming\npm\rea.cmd` / `rea.ps1` (`rea-agents@7.1.0`, >= `6.2.0` required for Windows x64) | `rea --version` -> `7.1.0` (exit 0) |
| **JADX (`jadx-headless-mcp`)** | `0.8.0` | **Yes** | `C:\Users\Yash\.local\share\rea\android\jadx-headless-mcp-0.8.0-all.jar` (`REA_JADX_MCP_JAR`) | SHA-256 verified exact match: `4b9a01c23845c123c217840182d2b5f2c26a7ca20dec3d08810b310fc80a2372`; `rea doctor` reports `healthy`; `rea inspect-android-package` exit 0 (`ev_e7755af2...`) |
| **JADX CLI (standalone fallback)** | `1.5.6` | **Yes** | `C:\Users\Yash\.local\share\jadx\bin\jadx.bat` | `jadx --version` -> `1.5.6`; `jadx --no-src` decoded manifest + 5,389 resources (exit 0) |
| **JDK** | OpenJDK `17.0.21.1+2-LTS` (Microsoft 64-bit) | **Yes** | `JAVA_HOME=C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot` | `java -version` / `javac` present |
| **Apktool 3.0.3** | `3.0.3` | **Yes (fails on target ARSC)** | `C:\Users\Yash\.local\share\rea\apktool\apktool_3.0.3.jar` (`apktool.bat`), SHA-256 `dbf930b076c6b9be08d57c449cacefc3bdd6b71ebd59b3066fc0e1f5b14f9423` | `rea inspect-apktool-client` exit 0; **decode fails exit 1** on target APK: `Repeated type spec: pkgId=0x7f, typeId=0x08, typeName=drawable` |
| **Apktool 2.12.1 (patched 2.x)** | `2.12.1` | **Yes (working)** | `C:\Users\Yash\.local\share\rea\apktool\apktool_2.12.1.jar` (`apktool2.bat`), SHA-256 `66cf4524a4a45a7f56567d08b2c9b6ec237bcdd78cee69fd4a59c8a0243aeafa` | Patched past CVE-2024-21633 & GHSA-vgwr-4w3p-xmjv, unaffected by 3.0.0-3.0.1 CVE-2026-39973. `apktool2.bat d -f -s` exit 0 (warns duplicate `drawable` & `style` ignored). **`rea decode-android-resources` exit 0** (`ev_937ae91f...`, 5,731 decoded files, 86 locales) |
| **ADB** | `37.0.0-14910828` | **Yes** | `C:\Users\Yash\AppData\Local\Android\Sdk\platform-tools\adb.exe` (`REA_ADB_PATH`) | `rea inspect-adb-client` exit 0 (`ev_34c9b463...`) |
| **Android Build-Tools (`aapt2`, `apksigner`)** | `36.0.0` (also 34/35/36.1/37) | **Yes** | `C:\Users\Yash\AppData\Local\Android\Sdk\build-tools\36.0.0\` | `aapt2 dump badging/xmltree/resources/configurations` exit 0; `apksigner verify --verbose --print-certs` exit 0 |
| **Bundletool** | N/A | No | Not installed (not required: target is a single merged APK, not `.apks`/`.aab`) | Command probe `MISSING` |
| **Android Emulator** | Present | **Yes (ABI check pending Gate 2)** | `C:\Users\Yash\AppData\Local\Android\Sdk\emulator\emulator.exe`; AVD `TFY_Acceptance_Pixel` (`x86_64`, API 37.0 Play Store 16KB) | `emulator -list-avds` -> `TFY_Acceptance_Pixel` |
| **Optional Frida** | N/A | No | Not installed; not required for Gate 1 static analysis | Command probe `MISSING` |
| **Native Desktop Engines (Ghidra/IDA/Kuna/Hopper)** | N/A | No | Not installed (out of scope for APK analysis; caused `rea doctor` audit-wide exit 1) | `rea doctor` |

---

## 2. Tool Selection & Security Advisory Compliance

1. **Apktool 3.0.3 vs 2.12.1:** Per REA's `apktool-resource-analysis.md`, historical advisories apply to `< 2.9.2` (CVE-2024-21633), `< 2.9.3` on Windows (GHSA-vgwr-4w3p-xmjv), and `3.0.0–3.0.1` (CVE-2026-39973). Both `3.0.3` and `2.12.1` are outside those vulnerable windows. Because the target APK was merged by Universal Anti-Split and contains duplicate `RES_TABLE_TYPE_SPEC_TYPE` chunks for `drawable` and `style`, Apktool `3.0.3` strictly rejects it (`exit 1`), whereas Apktool `2.12.1` skips the duplicate type specs with warnings (`exit 0`) and works through REA (`rea decode-android-resources`).
2. **JADX Timeout Observation:** REA's default `REA_JADX_OPERATION_TIMEOUT_MS` is `120000` ms. On this 33,574-class / 94 MB APK, running two REA CLI JADX processes in parallel caused `inspect_android_method` on `HomePageActivity.onCreate` and `Uc.j.p` to hit the 120s deadline (`provider_timeout`), while `MyApplication.onCreate` (`ev_56c22670...`) and `Ct.b.m` (`ev_e40dceb6...`) completed cleanly. Subsequent targeted class reads use `REA_JADX_OPERATION_TIMEOUT_MS` (serialized) or standalone `jadx 1.5.6 --no-res --single-class`, explicitly marked by provider in each finding.
3. **PowerShell Redirection Encoding:** Windows PowerShell 5.1 `>` writes UTF-16LE by default; captured REA JSON outputs in `.reverse-engineering/regain-78.4.2204/meta/` were decoded accordingly during parsing.
4. **Why REA MCP was not written to `mcp_config.json`:** Modifying `C:\Users\Yash\.gemini\config\mcp_config.json` requires restarting Antigravity before MCP tools register and risks disturbing the active session. REA CLI `7.1.0` provides identical underlying workflows and Evidence format 2 bundles inline.

---

## 3. Verified REA Evidence Operations Recorded So Far

| Operation | Tool / Provider | Evidence ID | Exit | Output Location |
|---|---|---|---|---|
| `inspect_adb_client` | REA CLI `7.1.0` / `adb` | `ev_34c9b46334c98d40d9905c4025654b5b4c8757043b92c5259ee65e2004406359` | 0 | inline (logged) |
| `inspect_apktool_client` | REA CLI `7.1.0` / `apktool 3.0.3` | `ev_8f732aa352b85f39753ba32febf528fc26302302d87fc3bd718e79d6a670b694` | 0 | inline (logged) |
| `inspect_android_package` | REA CLI `7.1.0` / `jadx-headless-mcp 0.8.0` | `ev_e7755af2f9f47f764bface8bc1b7f5b8913a67e5c6b90dc628dbc2cfc70a02d1` | 0 | `.reverse-engineering/regain-78.4.2204/meta/rea_package_evidence.json` |
| `decode_android_resources` | REA CLI `7.1.0` / `apktool 2.12.1` | `ev_937ae91fdd51c3eace2566a105124f1434d40bacfe41aa5966d423d351cc4324` | 0 | `C:\Users\Yash\.cache\rea\evidence\3a51c711...json` |
| `inspect_android_class` (`HomePageActivity`) | REA CLI `7.1.0` / `jadx-headless-mcp 0.8.0` | `ev_f11a23a85d3bbbf95d6ad8f85a5ed8f8b23d652796b065dd313e115e45576aa5` | 0 | `.reverse-engineering/regain-78.4.2204/meta/rea_homepage_class_ev.json` |
| `inspect_android_method` (`MyApplication.onCreate`) | REA CLI `7.1.0` / `jadx-headless-mcp 0.8.0` | `ev_56c226701228bef43882f474a01a0b6bfce4e0ce6dc02dd1b77f9a335ed1b20f` | 0 | `.reverse-engineering/regain-78.4.2204/meta/rea_app_oncreate.json` |
| `inspect_android_method` (`Ct.b.m`) | REA CLI `7.1.0` / `jadx-headless-mcp 0.8.0` | `ev_e40dceb6f2484fe3e11c16aaeff448b4b420ecb49b0542a295ff600885f7e9e1` | 0 | `.reverse-engineering/regain-78.4.2204/meta/rea_emoji_anims.json` |
| `inspect_android_method` (`HomePageActivity.onCreate`) | REA CLI `7.1.0` / `jadx-headless-mcp 0.8.0` | N/A (`provider_timeout` @ 120s) | 1 | Fallback: `jadx 1.5.6 --single-class` -> `src_targeted/ai_blox100_HomePageActivity.java` |
| `inspect_android_method` (`Uc.j.p`) | REA CLI `7.1.0` / `jadx-headless-mcp 0.8.0` | N/A (`provider_timeout` @ 120s) | 1 | Queued in `jadx 1.5.6 --single-class` |
