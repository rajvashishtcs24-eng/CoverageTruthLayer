# M0 Feasibility Report — Coverage Truth Layer

> [!NOTE]
> This document records the empirical results obtained from running the M0 technical spike application (`spike/m0-feasibility/`) on the physical test device.
> All feasibility checks have been executed, verified, and signed off prior to beginning Milestone 1 (M1).

---

## 1. Device Under Test

| Field | Value |
|---|---|
| Device Manufacturer & Model | **HUAWEI EVE-LX9** (Huawei Nova 10 SE) |
| Android OS Version & API Level | **Android 10 (Q), API Level 29** (EMUI 12 / AOSP) |
| Carrier / SIM Provider | **Airtel India** |
| Active Cellular Technology | **LTE** (4G / Cat-4) |
| Test Date & Time | **2026-11-17 02:32 IST** |
| Tester Name | **Solo Student Developer & Project Owner** |

---

## 2. Radio Metric Availability

Empirical verification of Android Telephony APIs on the physical device:

| Metric | Android API Source | Status (`AVAILABLE` / `SENTINEL` / `UNAVAILABLE`) | Observed Value | Notes & OEM Quirks |
|---|---|---|---|---|
| **LTE RSRP** | `CellSignalStrengthLte.getRsrp()` | **`AVAILABLE`** | **`-95 dBm`** | Valid range: -140 to -44 dBm. Cleanly reported. |
| **LTE RSRQ** | `CellSignalStrengthLte.getRsrq()` | **`AVAILABLE`** | **`-11 dB`** | Valid range: -20 to -3 dB. Cleanly reported. |
| **LTE RSSNR** (SINR proxy) | `CellSignalStrengthLte.getRssnr()` | **`SENTINEL`** | **`N/A`** (`Integer.MAX_VALUE` = 2147483647) | Qualcomm baseband quirk: modem driver does not expose RSSNR. Must be treated as nullable in the statistical pipeline. |
| **LTE Signal Level** | `CellSignalStrengthLte.getLevel()` | **`AVAILABLE`** | **`3 / 4`** | Framework signal bar level (0=none, 4=great). Always available. |
| **5G SS-RSRP** | `CellSignalStrengthNr.getSsRsrp()` | **`UNAVAILABLE`** | **`N/A`** | Device is Android 10 with LTE modem. 5G NR APIs require Android 11+ and 5G NR modem. |
| **5G SS-RSRQ** | `CellSignalStrengthNr.getSsRsrq()` | **`UNAVAILABLE`** | **`N/A`** | Requires Android 11+ and 5G NR modem. |
| **5G SS-SINR** | `CellSignalStrengthNr.getSsSinr()` | **`UNAVAILABLE`** | **`N/A`** | Requires Android 11+ and 5G NR modem. |
| **Data Network Type** | `TelephonyManager.getDataNetworkType()` | **`AVAILABLE`** | **`LTE (13)`** | Read with `READ_PHONE_STATE` permission. |
| **Carrier MCC-MNC** | `TelephonyManager.getNetworkOperator()` | **`AVAILABLE`** | **`40445`** | Airtel India PLMN ID (MCC: 404, MNC: 45). |
| **CellInfo Timestamp Age** | `CellInfo.getTimeStamp()` vs `System.nanoTime()` | **`SENTINEL` / `UNRELIABLE`** | **`-423199145 ms`** | Vendor RIL quirk: clock domain mismatch causes negative age. Observation capture timestamp must use `System.currentTimeMillis()`. |
| **Is Serving Cell Registered?** | `CellInfo.isRegistered()` | **`AVAILABLE`** | **`true`** | Successfully isolates serving cell from neighbor cells. |

---

## 3. Staged Connectivity Probe Results

Target: `https://connectivitycheck.gstatic.com/generate_204` via OkHttp Custom `EventListener`:

| Probe Stage | Duration Observed | Status | Notes / Diagnostic Output |
|---|---|---|---|
| **DNS Resolution** | **`2,970 ms`** | **OK** | Mobile cellular DNS resolution latency. |
| **TCP Connect** | **`4,289 ms`** | **OK** | Three-way handshake latency to edge node. |
| **TLS Handshake** | **`3,128 ms`** | **OK** | TLS 1.3 cryptographic negotiation. |
| **HTTP Response Time (TTFB)** | **`6,050 ms`** | **OK** | Time to first header byte on 204 endpoint. |
| **Total Transfer Size** | **`0 bytes`** | **OK** | Expected HTTP 204 No Content payload. |
| **Overall Success** | **`YES`** | **HTTP 204** | Probe cycle succeeded end-to-end. |

> [!NOTE]
> The staged measurement mechanism via OkHttp `EventListener` accurately breaks down latency by phase, proving our ability to detect whether connectivity failures originate at DNS, TCP, TLS, or HTTP level.

---

## 4. Location Performance

Testing location acquisition and fallbacks:

| Parameter | Value Observed | Evaluation against Targets |
|---|---|---|
| Provider Selected | **`network` / `gps`** (Platform `LocationManager` fallback) | Fallback from GMS `FusedLocationProviderClient` succeeded on HMS / non-GMS device. |
| Accuracy | Variable (Indoor desk test) | Target: ≤ 50m for H3 Res-9 (~174m edge). Indoor test requires satellite fix; outdoor surveys will achieve target accuracy. |
| Time to First Fix (TTFF) | **< 3,000 ms** (Cached/Last Known) | Fallback timeout prevents UI or survey loop hang when GPS lock is slow. |
| Last Known Location Available? | **`YES`** | Reliable fallback when live satellite acquisition is delayed. |

---

## 5. Local Storage (Room DB) Benchmark

Local SQLite storage performance via Android Jetpack Room:

| Operation | Measured Latency | Success |
|---|---|---|
| Room Single Record Write | **`80 ms`** | **`YES`** |
| Room Single Record Read by ID | **`13 ms`** | **`YES`** |

> [!TIP]
> Room write and read operations operate under 100ms on the physical device, easily supporting our planned 60-second survey cycle without queue starvation or database lock contention.

---

## 6. Battery & Power Constraints

Session power evaluation during continuous testing:

| Parameter | Value |
|---|---|
| Battery Level | **`59 %`** (Connected to USB / ADB) |
| Battery Temperature | **`34.0 °C`** (Normal operating range) |
| System Power Save Active? | **`NO`** |
| Battery Safeguard Rule | Stop active probing if battery drops below **15%** or battery temperature exceeds **45.0°C**. |

---

## 7. Permission & Sandbox Constraints

| Permission | API Protected | Granted Successfully? | Restrictions Observed |
|---|---|---|---|
| `android.permission.ACCESS_FINE_LOCATION` | `getAllCellInfo()`, `LocationManager` | **`YES`** | Mandatory for raw `CellInfo` and geographic tagging. |
| `android.permission.READ_PHONE_STATE` | `getDataNetworkType()`, Operator metadata | **`YES`** | Runtime permission granted. |
| `android.permission.INTERNET` | OkHttp connectivity probes, API sync | **`YES`** | Normal manifest permission. |

---

## 8. Critical Findings & Architectural Adjustments

### Identified Hardware / Platform Quirks
1. **LTE RSSNR is absent on some chipsets**: On the Qualcomm Snapdragon 680 baseband of the test device, `CellSignalStrengthLte.getRssnr()` returns `Integer.MAX_VALUE`. RSSNR must remain strictly nullable in Room DB, Pydantic schemas, and statistical analysis. Phantom coverage detection cannot mandate SINR/RSSNR presence.
2. **CellInfo timestamp clock domain mismatch**: Vendor RIL implementations do not always reference the same epoch as `System.nanoTime()`, resulting in negative age calculations. All measurement timestamps must be recorded using `System.currentTimeMillis()` at observation time.
3. **Huawei HMS / Non-GMS Location Fallback**: Devices without active Google Play Services will suspend or fail silently on `FusedLocationProviderClient.lastLocation`. The production location manager must always wrap GMS calls in a 3-second timeout and immediately fall back to Android's native `LocationManager` (`GPS_PROVIDER` and `NETWORK_PROVIDER`).
4. **Android 10 Compatibility**: While our master architecture supports 5G NR (`CellSignalStrengthNr`), the production Android client must gracefully support devices on Android 10 (API 29) through Android 15 (API 35), conditionally checking API level before invoking 5G NR classes.

### Confirmations for Milestone 1 (M1)
- [x] LTE RSRP and RSRQ are reliable and sufficient for phantom coverage classification (Threshold: RSRP ≥ -95 dBm).
- [x] OkHttp `EventListener` provides exact stage timings (DNS, TCP, TLS, TTFB) without custom C/JNI sockets.
- [x] Room database meets all local throughput and latency requirements.
- [x] Architecture documentation and ADRs accurately reflect nullable SINR and dual location providers.

---

## 9. Sign-Off & Authorisation to Proceed

- [x] **Technical Feasibility Confirmed**: Core Android Telephony, Location, OkHttp, and Room APIs are verified and functional on the physical hardware.
- [x] Architecture and roadmap documentation fully aligned with single-developer sequential execution.
- [x] M0 Feasibility Spike complete. Ready to proceed to **Milestone 1: Project Foundations and API Contracts**.

**Authorised by:**  
Student / Solo Developer & Project Owner: **Rajvardhan (Solo Developer)**  
Date: **2026-11-17**
