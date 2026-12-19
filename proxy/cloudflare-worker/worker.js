/**
 * AURUM INTELLIGENCE — Live XAU/USD, DXY & Macro Backend Proxy (Cloudflare Worker)
 *
 * Serves:
 *   GET /health
 *   GET /v1/quotes/gold-dashboard
 *
 * Required/Optional Cloudflare Worker Secrets (set with `wrangler secret put`):
 *   - TWELVE_DATA_API_KEY : Licensed quote API key for XAU/USD (Twelve Data)
 *   - FRED_API_KEY        : Optional St. Louis Fed FRED key for DTWEXBGS, T10YIE, DFEDTARU
 *   - PROXY_BEARER_TOKEN  : Optional bearer token checked against Authorization header
 *
 * Vendor API keys stay strictly inside Worker secrets — never shipped in the Android APK.
 * This proxy never fabricates market prices. Missing sources return null fields.
 */

const CACHE_TTL_SECONDS = 60;

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization",
};

function jsonResponse(payload, status = 200, extraHeaders = {}) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...CORS_HEADERS,
      ...extraHeaders,
    },
  });
}

function timingSafeEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  if (a.length !== b.length) return false;
  let mismatch = 0;
  for (let i = 0; i < a.length; i++) {
    mismatch |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return mismatch === 0;
}

function parseFinite(raw) {
  if (raw === null || raw === undefined || raw === "" || raw === ".") return null;
  const n = Number(raw);
  return Number.isFinite(n) ? n : null;
}

async function fetchTwelveDataXau(apiKey) {
  const url =
    "https://api.twelvedata.com/quote?symbol=XAU/USD&apikey=" +
    encodeURIComponent(apiKey);
  const res = await fetch(url, { cf: { cacheTtl: CACHE_TTL_SECONDS } });
  if (!res.ok) {
    throw new Error(`Twelve Data HTTP ${res.status}`);
  }
  const data = await res.json();
  if (data.status === "error" || data.code) {
    throw new Error("Twelve Data returned an error status.");
  }
  const price = parseFinite(data.close ?? data.price);
  if (price === null || price <= 0) {
    return null;
  }
  return {
    price,
    change: parseFinite(data.change),
    changePercent: parseFinite(data.percent_change),
  };
}

async function fetchFredSeriesLatest(seriesId, apiKey, limit = 2) {
  const url =
    "https://api.stlouisfed.org/fred/series/observations" +
    `?series_id=${encodeURIComponent(seriesId)}` +
    `&api_key=${encodeURIComponent(apiKey)}` +
    `&file_type=json&sort_order=desc&limit=${limit}`;
  const res = await fetch(url, { cf: { cacheTtl: 300 } });
  if (!res.ok) {
    throw new Error(`FRED ${seriesId} HTTP ${res.status}`);
  }
  const data = await res.json();
  const obs = Array.isArray(data.observations) ? data.observations : [];
  const valid = obs
    .map((o) => ({ date: o.date, value: parseFinite(o.value) }))
    .filter((o) => o.value !== null);
  return valid;
}

function toQuoteFromFred(validObs) {
  if (!validObs || validObs.length === 0) return null;
  const latest = validObs[0].value;
  const prev = validObs.length > 1 ? validObs[1].value : null;
  const change = prev !== null ? latest - prev : null;
  const changePercent =
    prev !== null && prev !== 0 ? ((latest - prev) / prev) * 100 : null;
  return {
    price: latest,
    change: change !== null ? Number(change.toFixed(4)) : null,
    changePercent: changePercent !== null ? Number(changePercent.toFixed(4)) : null,
  };
}

export default {
  async fetch(request, env, ctx) {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    if (request.method !== "GET") {
      return jsonResponse({ error: "Method not allowed" }, 405);
    }

    const url = new URL(request.url);

    if (url.pathname === "/health") {
      return jsonResponse({
        status: "ok",
        service: "aurum-market-proxy",
        configured: {
          twelveData: Boolean(env.TWELVE_DATA_API_KEY),
          fred: Boolean(env.FRED_API_KEY),
          bearerAuth: Boolean(env.PROXY_BEARER_TOKEN),
        },
        timestamp: Date.now(),
      });
    }

    if (url.pathname !== "/v1/quotes/gold-dashboard") {
      return jsonResponse({ error: "Not found" }, 404);
    }

    // Optional bearer token authentication
    if (env.PROXY_BEARER_TOKEN) {
      const authHeader = request.headers.get("Authorization") || "";
      const expected = `Bearer ${env.PROXY_BEARER_TOKEN}`;
      if (!timingSafeEqual(authHeader, expected)) {
        return jsonResponse({ error: "Unauthorized" }, 401);
      }
    }

    if (!env.TWELVE_DATA_API_KEY && !env.FRED_API_KEY) {
      return jsonResponse(
        {
          error:
            "Proxy has no upstream secrets configured. Set TWELVE_DATA_API_KEY and/or FRED_API_KEY via `wrangler secret put`.",
        },
        503
      );
    }

    // Check Cloudflare edge cache
    const cache = caches.default;
    const cacheKey = new Request(url.toString(), { method: "GET" });
    const cached = await cache.match(cacheKey);
    if (cached) {
      return cached;
    }

    const errors = [];
    const providers = [];
    let xauusd = null;
    let dxy = null;
    let breakeven10y = null;
    let fedFundsUpper = null;

    const tasks = [];

    if (env.TWELVE_DATA_API_KEY) {
      tasks.push(
        fetchTwelveDataXau(env.TWELVE_DATA_API_KEY)
          .then((q) => {
            if (q) {
              xauusd = q;
              providers.push("Twelve Data");
            }
          })
          .catch((e) => errors.push(e.message || "Twelve Data error"))
      );
    }

    if (env.FRED_API_KEY) {
      tasks.push(
        Promise.allSettled([
          fetchFredSeriesLatest("DTWEXBGS", env.FRED_API_KEY, 2),
          fetchFredSeriesLatest("T10YIE", env.FRED_API_KEY, 2),
          fetchFredSeriesLatest("DFEDTARU", env.FRED_API_KEY, 2),
        ]).then(([usdRes, beRes, ffRes]) => {
          let fredHit = false;
          if (usdRes.status === "fulfilled") {
            dxy = toQuoteFromFred(usdRes.value);
            if (dxy) fredHit = true;
          } else {
            errors.push(usdRes.reason?.message || "FRED DTWEXBGS error");
          }
          if (beRes.status === "fulfilled" && beRes.value.length > 0) {
            breakeven10y = beRes.value[0].value;
            fredHit = true;
          } else if (beRes.status === "rejected") {
            errors.push(beRes.reason?.message || "FRED T10YIE error");
          }
          if (ffRes.status === "fulfilled" && ffRes.value.length > 0) {
            fedFundsUpper = ffRes.value[0].value;
            fredHit = true;
          } else if (ffRes.status === "rejected") {
            errors.push(ffRes.reason?.message || "FRED DFEDTARU error");
          }
          if (fredHit) providers.push("FRED");
        })
      );
    }

    await Promise.all(tasks);

    const payload = {
      xauusd,
      dxy,
      macro: {
        breakeven10y,
        fedFundsUpper,
      },
      provider: providers.length > 0 ? providers.join(" + ") : "Cloudflare Proxy",
      timestamp: Date.now(),
      ...(errors.length > 0 ? { warnings: errors } : {}),
    };

    const status = xauusd || dxy || breakeven10y !== null || fedFundsUpper !== null ? 200 : 502;
    const response = jsonResponse(payload, status, {
      "Cache-Control": status === 200 ? `public, max-age=${CACHE_TTL_SECONDS}` : "no-store",
    });

    if (status === 200) {
      ctx.waitUntil(cache.put(cacheKey, response.clone()));
    }

    return response;
  },
};
