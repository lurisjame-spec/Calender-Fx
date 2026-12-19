# Aurum Intelligence — Live XAU/USD & DXY Proxy (Cloudflare Worker)

This Worker acts as a secure HTTPS proxy between **AURUM INTELLIGENCE** and licensed market data APIs so that private API keys never live inside the Android APK.

## Endpoints

- `GET /health` — Check whether upstream secrets are configured.
- `GET /v1/quotes/gold-dashboard` — Returns JSON consumed directly by `MarketProxyService.kt`:

```json
{
  "xauusd": { "price": 2650.25, "change": 12.4, "changePercent": 0.47 },
  "dxy": { "price": 126.42, "change": -0.18, "changePercent": -0.14 },
  "macro": { "breakeven10y": 2.34, "fedFundsUpper": 4.5 },
  "provider": "Twelve Data + FRED",
  "timestamp": 1735000000000
}
```

## Deploy

```bash
cd proxy/cloudflare-worker
npm install -g wrangler
wrangler login
wrangler secret put TWELVE_DATA_API_KEY
wrangler secret put FRED_API_KEY
# Optional bearer token (must match MARKET_PROXY_TOKEN at build time if enabled):
# wrangler secret put PROXY_BEARER_TOKEN
wrangler deploy
```

## Connect from the Android App

1. Copy the deployed HTTPS URL (for example `https://aurum-market-proxy.<your-subdomain>.workers.dev`).
2. Open **Settings → Live Market Proxy URL** inside Aurum Intelligence.
3. Paste the public HTTPS URL (no API key goes into the app) and tap **Save URL** then **Test Connection**.
4. Responses are edge-cached for 60 seconds to stay well within free-tier rate limits.
