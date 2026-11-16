# M0 Feasibility Spike — Coverage Truth Layer

This is a standalone, lightweight technical feasibility spike built to empirically verify Android API behaviour on physical test devices **before** developing the full Coverage Truth Layer application.

---

## 🎯 Objectives

1. Verify TelephonyManager `CellInfo` availability for LTE and 5G NR on physical hardware.
2. Determine whether RSRP, RSRQ, and RSSNR return valid metrics or `Integer.MAX_VALUE` (sentinel values).
3. Validate staged HTTPS connectivity probe execution with timing (DNS -> TCP -> TLS -> HTTP).
4. Verify `FusedLocationProviderClient` acquisition time and accuracy.
5. Benchmark basic Room database read/write roundtrips.
6. Verify battery metrics and power-save status detection.

---

## ⚠️ Important Hardware Notice

> [!CAUTION]
> **Do NOT run this spike solely on an Android Emulator.**  
> The Android emulator does not implement real cellular baseband radio interfaces: `getAllCellInfo()` returns null or empty, and signal metrics are simulated or unavailable. You **must** run this spike on a physical Android smartphone with an active SIM card and mobile data enabled.

---

## 🚀 How to Build and Run

### Prerequisites
- Android Studio Ladybug (2024.2.1) or newer / Gradle 8.7+
- JDK 17 or JDK 21
- Physical Android device with Android 8.0 (API 26) or higher, connected via USB debugging or wireless ADB

### Steps
1. Open Android Studio.
2. Select **Open** and navigate to `spike/m0-feasibility`.
3. Wait for Gradle sync to complete.
4. Connect your physical test phone.
5. Click **Run 'app'** (`Shift + F10`).
6. On your phone:
   - Grant the requested permissions: Location (`ACCESS_FINE_LOCATION`) and Phone (`READ_PHONE_STATE`).
   - Tap **Run Feasibility Check**.
   - Wait ~10 to 60 seconds while location and network checks complete.

---

## 📊 How to Interpret Results

| Icon | Status | Meaning |
|---|---|---|
| ✅ | `AVAILABLE` | Metric returned a valid, usable value from the baseband. |
| ⚠️ | `SENTINEL_VALUE` | API returned `Integer.MAX_VALUE` or equivalent sentinel. The metric is unsupported by this device's baseband/OEM implementation. |
| ❌ | `UNAVAILABLE` | Object or metric was null/absent. |
| 🔒 | `PERMISSION_DENIED` | Required runtime permission was not granted. |
| 💥 | `EXCEPTION` | An uncaught error or `SecurityException` was thrown. |

---

## 📝 Documenting Your Findings

Once the check completes, transcribe the displayed metrics directly into:
[`docs/m0-feasibility-report.md`](file:///c:/Users/rajva/OneDrive/Desktop/truthLayer/docs/m0-feasibility-report.md)

Commit the filled report to the repository before proceeding to **Milestone 1**.
