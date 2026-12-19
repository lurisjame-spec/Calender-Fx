# AURUM INTELLIGENCE

**Professional Gold (XAUUSD) Economic Calendar & Macroeconomic Intelligence Terminal for Android**

> **Disclaimer:** Aurum Intelligence is an analytical macroeconomic tool, **not** an automated trading signal service. It never emits Buy/Sell recommendations, never fabricates live prices, and explicitly labels missing provider data.

---

## Core Architecture

- **UI:** Native Android, Kotlin, Jetpack Compose, Material 3 (AMOLED Black + Bullion Gold palette, optional Institutional Light theme), adaptive `NavigationBar` / `NavigationRail`.
- **Persistence & Offline:** Room Database (events, market quotes, historical series, Fed RSS wire, provider health, notification deduplication) + DataStore Preferences.
- **Background Sync & Alerts:** WorkManager (`SyncWorker`, `EventAlertWorker`), Android Notification Channels (`60m`, `30m`, `15m`, `5m`, and release window notifications with duplicate suppression).
- **AI Commentary:** Gemini via Firebase AI Logic (`gemini-4-hydrogen` with automatic failover to `gemini-3.5-flash-lite`) protected by App Check — **no Gemini API key required**.
- **Localization & Timezones:** English & Myanmar (`မြန်မာ`) with DST-aware conversion from `America/New_York` to `UTC`, `Myanmar Time (UTC+6:30)`, `Malaysia Time (UTC+8)`, and Device Local Time.

---

## Data Sources & API Configuration Guide

### Works Live Immediately (No API Key Required)
1. **U.S. Dept. of the Treasury XML Feeds** (`home.treasury.gov`) — Daily US 2Y, 10Y nominal yields & 10Y TIPS real yields.
2. **Federal Reserve Board RSS** (`federalreserve.gov/feeds`) — Monetary policy statements and official speeches.
3. **U.S. Bureau of Labor Statistics Public API v1** (`api.bls.gov/publicAPI/v1`) — CPI, Core CPI, Nonfarm Payrolls, Unemployment Rate, and PPI.

### Optional Keyed / Backend Proxy Integrations
Never embed private third-party API keys inside distributed APK files. For production releases, place vendor keys behind an HTTPS backend proxy and pass only the proxy endpoint (or pass build-time properties privately in CI).

| Build Variable | Purpose | Recommended Source |
| :--- | :--- | :--- |
| `MARKET_PROXY_BASE_URL` | HTTPS proxy serving `/v1/quotes/gold-dashboard` (`xauusd`, `dxy`) | Licensed vendor (Twelve Data, Polygon, Finnhub, OANDA, etc.) |
| `MARKET_PROXY_TOKEN` | Optional Bearer token for your proxy | Your backend auth layer |
| `FRED_API_KEY` | PCE, Core PCE, Broad USD (`DTWEXBGS`), 10Y Breakevens (`T10YIE`) | St. Louis Fed FRED |
| `BLS_API_KEY` | Upgrades BLS from v1 (25/day) to v2 (500/day) | api.bls.gov |
| `BEA_API_KEY` | Official quarterly Real GDP & NIPA PCE tables | apps.bea.gov |

When optional providers are not configured, the app displays `NOT CONFIGURED` states and setup hints instead of fake prices or fabricated historical ticks.

### Expected Market Proxy JSON Contract
`GET {MARKET_PROXY_BASE_URL}/v1/quotes/gold-dashboard`
```json
{
  "xauusd": { "price": 2650.40, "change": 12.20, "changePercent": 0.46 },
  "dxy": { "price": 106.12, "change": -0.18, "changePercent": -0.17 },
  "provider": "Your Licensed Vendor",
  "timestamp": 1735000000000
}
```

---

## Local Build Instructions

```bash
# Run unit tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Build signed release APK (provide signing env vars)
KEYSTORE_PATH=/path/to/upload.jks \
STORE_PASSWORD=your_store_password \
KEY_PASSWORD=your_key_password \
./gradlew :app:assembleRelease
```

---

## Generating a Signing Keystore & GitHub Actions Secrets

1. Generate an upload keystore locally (never commit it):
   ```bash
   keytool -genkeypair -v -keystore aurum-upload-key.jks \
     -alias upload -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Base64-encode the keystore:
   ```bash
   base64 -w 0 aurum-upload-key.jks > keystore.b64
   ```
3. Add the following **GitHub Repository Secrets** (`Settings → Secrets and variables → Actions`):
   - `KEYSTORE_BASE64` — contents of `keystore.b64`
   - `KEYSTORE_PASSWORD` — keystore store password
   - `KEY_PASSWORD` — key password for alias `upload`
   - *(Optional)* `MARKET_PROXY_BASE_URL`, `MARKET_PROXY_TOKEN`, `FRED_API_KEY`, `BLS_API_KEY`, `BEA_API_KEY`

---

## Automated GitHub Releases

The workflow at `.github/workflows/android-build.yml`:
1. Runs unit tests and uploads test reports on pushes/PRs to `main`.
2. Builds and uploads `AURUM-INTELLIGENCE-<version>-debug.apk` as an artifact.
3. When signing secrets are configured, builds `AURUM-INTELLIGENCE-<version>.apk`.
4. When a version tag (`v1.0.0`) is pushed:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
   It automatically creates a **GitHub Release** with generated release notes and attaches `AURUM-INTELLIGENCE-v1.0.0.apk`.
