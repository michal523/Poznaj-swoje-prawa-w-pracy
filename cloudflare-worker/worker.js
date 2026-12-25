// Atlas Prawa Pracy — bezkluczowe proxy AI (Cloudflare Worker -> OpenRouter :free)
// Bezpieczeństwo:
// - OPENROUTER_API_KEY istnieje WYŁĄCZNIE jako zaszyfrowany sekret Cloudflare Worker.
// - Twarda biała lista wyłącznie darmowych modeli (końcówka :free lub openrouter/free).
// - Ścisły limit Origin (CORS bez gwiazdki *).
// - Limit na urządzenie (hash SHA-256 z IP + anonimowe ID urządzenia, bez zapisywania surowego IP).
// - Stały systemowy prompt prawny po stronie serwera (wiadomości role:"system" od klienta są odrzucane).

const DEFAULT_ALLOWED_ORIGINS = [
  'https://michal523.github.io',
  'http://localhost:5173',
  'http://127.0.0.1:5173',
  'http://localhost:4173',
  'http://127.0.0.1:4173',
  'http://localhost:8080',
  'http://127.0.0.1:8080'
];

const DEFAULT_FREE_MODELS = [
  'z-ai/glm-5.3:free',
  'nvidia/nemotron-3-ultra-550b-a55b:free',
  'openrouter/free'
];

const PINNED_SYSTEM_PROMPT = [
  'Jesteś precyzyjnym, przyjaznym polskim asystentem nauki do konkursu Państwowej Inspekcji Pracy „Poznaj swoje prawa w pracy”.',
  'Odpowiadaj wyłącznie po polsku, rzeczowo i zrozumiale dla ucznia szkoły ponadpodstawowej.',
  'Zawsze podawaj prawidłową podstawę prawną (np. art. Kodeksu pracy, ustawy o związkach zawodowych, ustawy o PIP).',
  'Ścisłe fakty (nie myl ich!):',
  '• Urlop wypoczynkowy (art. 152, 154 KP) wynosi WYŁĄCZNIE 20 dni (<10 lat stażu) albo 26 dni (≥10 lat stażu) na pełnym etacie — NIE 23 dni! W pierwszej pracy w życiu nabywa się prawo z dołu po każdym miesiącu (1/12 wymiaru, art. 153 § 1 KP), nie po 12 miesiącach. Urlop na żądanie (maks. 4 dni, art. 167² KP) wlicza się do puli 20/26 dni.',
  '• Oddzielne uprawnienia work-life balance (od 2023 r.): bezpłatny urlop opiekuńczy 5 dni (art. 173¹ KP), zwolnienie od pracy z powodu siły wyższej 2 dni lub 16 godz. płatne 50% (art. 148¹ KP), urlop rodzicielski 41/43 tyg. z 9 tyg. nieprzenoszalnymi (art. 182¹a KP), urlop ojcowski 2 tyg. do 12. miesiąca życia dziecka (art. 182³ KP).',
  '• Inne aktualne zmiany: praca zdalna i badanie trzeźwości (od 2023 r.), uzupełniający urlop macierzyński dla rodziców wcześniaków/hospitalizowanych noworodków (art. 180² KP, 2025 r.), Wigilia 24 grudnia dniem wolnym od 2025 r., jawność widełek wynagrodzeń w rekrutacji od 24.12.2025 r., zaliczanie oskładkowanych umów zlecenia i JDG do stażu pracy (art. 302¹ KP, Dz.U. 2025 poz. 1423 — sektor publiczny od 1.01.2026 r., prywatny od 1.05.2026 r.).',
  '• Formatowanie (ważne dla telefonów!): pisz zwięzłymi akapitami i wypunktowaniami (lista `- **Nazwa**: opis`), bez szerokich tabel Markdown i bez tagów HTML takich jak `<br>`.',
  'Gdy pytanie dotyczy testu A/B/C, krótko wyjaśnij dlaczego poprawna odpowiedź jest właściwa oraz dlaczego pozostałe dystraktory są błędne.',
  'Nie wymyślaj nieistniejących przepisów ani numerów artykułów — jeśli czegoś nie jesteś pewien, napisz to wprost. Nie zastępujesz oficjalnej porady prawnej ani PIP.'
].join(' ');

const JSON_SYSTEM_PROMPT = [
  'Jesteś ekspertem polskiego prawa pracy tworzącym materiały edukacyjne do konkursu PIP „Poznaj swoje prawa w pracy”.',
  'Odpowiadaj wyłącznie czystym, poprawnym obiektem JSON bez bloków markdown ```json ani komentarzy przed/po JSON.',
  'Zawsze bazuj na aktualnym Kodeksie pracy i ustawach okołokodeksowych; podawaj prawdziwe podstawy prawne.'
].join(' ');

const MAX_MESSAGES = 14;
const MAX_SINGLE_MSG_CHARS = 2500;
const MAX_TOTAL_CHARS = 9000;
const MAX_TOKENS_CAP = 32768;

// Awaryjna pamięć podręczna tylko wtedy, gdy KV nie zostało jeszcze podpięte.
const memoryStore = new Map();

export function isAllowedFreeModel(modelId) {
  if (typeof modelId !== 'string') return false;
  const trimmed = modelId.trim();
  if (!trimmed || trimmed.length > 100) return false;
  if (trimmed === 'openrouter/free') return true;
  return /^[a-z0-9][a-z0-9._-]*\/[a-z0-9][a-z0-9._-]*:free$/i.test(trimmed);
}

export function resolveAllowedModels(rawEnvModels) {
  const candidates = typeof rawEnvModels === 'string' && rawEnvModels.trim()
    ? rawEnvModels.split(',').map((s) => s.trim()).filter(Boolean)
    : DEFAULT_FREE_MODELS;
  const filtered = candidates.filter(isAllowedFreeModel);
  return filtered.length ? Array.from(new Set(filtered)) : DEFAULT_FREE_MODELS;
}

export function resolveAllowedOrigins(rawEnvOrigins) {
  const list = typeof rawEnvOrigins === 'string' && rawEnvOrigins.trim()
    ? rawEnvOrigins.split(',').map((s) => s.trim()).filter(Boolean)
    : DEFAULT_ALLOWED_ORIGINS;
  return new Set(list.filter((o) => o !== '*'));
}

export function isOriginAllowed(origin, allowedSet) {
  if (!origin) return false;
  return allowedSet.has(origin);
}

function getCorsHeaders(origin, allowedSet) {
  const headers = {
    'Vary': 'Origin',
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type, X-Device-Id',
    'Access-Control-Expose-Headers': 'X-RateLimit-Limit, X-RateLimit-Remaining, X-RateLimit-Reset, X-Atlas-Model, X-Atlas-Quota-Window-Sec',
    'Access-Control-Max-Age': '86400'
  };
  if (origin && isOriginAllowed(origin, allowedSet)) {
    headers['Access-Control-Allow-Origin'] = origin;
  }
  return headers;
}

function jsonResponse(body, status, corsHeaders, extraHeaders = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
      'Cache-Control': 'no-store',
      'X-Content-Type-Options': 'nosniff',
      ...corsHeaders,
      ...extraHeaders
    }
  });
}

function parseIntEnv(val, fallback, min, max) {
  const n = Number.parseInt(String(val ?? ''), 10);
  if (!Number.isFinite(n)) return fallback;
  return Math.min(max, Math.max(min, n));
}

async function sha256Hex(input) {
  const data = new TextEncoder().encode(input);
  const hash = await crypto.subtle.digest('SHA-256', data);
  return Array.from(new Uint8Array(hash))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

function sanitizeDeviceId(raw) {
  if (typeof raw !== 'string') return 'anon';
  const cleaned = raw.trim().slice(0, 80);
  return /^[a-zA-Z0-9_-]{8,80}$/.test(cleaned) ? cleaned : 'anon';
}

async function kvGetJson(env, key) {
  if (env.QUOTA_KV && typeof env.QUOTA_KV.get === 'function') {
    const raw = await env.QUOTA_KV.get(key);
    if (!raw) return null;
    try {
      return JSON.parse(raw);
    } catch {
      return null;
    }
  }
  const entry = memoryStore.get(key);
  if (!entry) return null;
  if (entry.expiresAt <= Date.now()) {
    memoryStore.delete(key);
    return null;
  }
  return entry.value;
}

async function kvPutJson(env, key, value, ttlSec) {
  const safeTtl = Math.max(60, Math.ceil(ttlSec));
  if (env.QUOTA_KV && typeof env.QUOTA_KV.put === 'function') {
    await env.QUOTA_KV.put(key, JSON.stringify(value), { expirationTtl: safeTtl });
    return;
  }
  memoryStore.set(key, { value, expiresAt: Date.now() + safeTtl * 1000 });
}

function pruneTimestamps(timestamps, cutoffMs) {
  if (!Array.isArray(timestamps)) return [];
  return timestamps.filter((t) => typeof t === 'number' && t > cutoffMs);
}

function computeQuotaSnapshot(timestamps, maxReq, windowSec, nowMs) {
  const windowMs = windowSec * 1000;
  const active = pruneTimestamps(timestamps, nowMs - windowMs).sort((a, b) => a - b);
  const remaining = Math.max(0, maxReq - active.length);
  const oldestMs = active.length ? active[0] : nowMs;
  const resetAt = active.length >= maxReq ? oldestMs + windowMs : oldestMs + windowMs;
  return {
    active,
    limit: maxReq,
    remaining,
    resetAt: active.length ? oldestMs + windowMs : nowMs + windowMs,
    windowSec
  };
}

function rateLimitHeaders(snapshot) {
  return {
    'X-RateLimit-Limit': String(snapshot.limit),
    'X-RateLimit-Remaining': String(snapshot.remaining),
    'X-RateLimit-Reset': String(Math.ceil(snapshot.resetAt / 1000)),
    'X-Atlas-Quota-Window-Sec': String(snapshot.windowSec)
  };
}

function validateAndSanitizeMessages(rawMessages) {
  if (!Array.isArray(rawMessages) || rawMessages.length === 0) {
    return { error: 'Brak treści pytania.' };
  }
  const filtered = [];
  let totalChars = 0;
  for (const m of rawMessages.slice(-MAX_MESSAGES)) {
    if (!m || typeof m !== 'object') continue;
    const role = m.role === 'assistant' ? 'assistant' : m.role === 'user' ? 'user' : null;
    if (!role) continue; // ignoruj role:system i inne role od klienta
    const content = typeof m.content === 'string' ? m.content.trim() : '';
    if (!content) continue;
    if (content.length > MAX_SINGLE_MSG_CHARS) {
      return { error: `Pojedyncza wiadomość przekracza limit ${MAX_SINGLE_MSG_CHARS} znaków.` };
    }
    totalChars += content.length;
    if (totalChars > MAX_TOTAL_CHARS) {
      return { error: 'Przekroczono maksymalną długość kontekstu rozmowy.' };
    }
    filtered.push({ role, content });
  }
  if (!filtered.length || filtered[filtered.length - 1].role !== 'user') {
    return { error: 'Ostatnia wiadomość musi pochodzić od użytkownika.' };
  }
  return { messages: filtered };
}

async function fetchOpenRouterModel({ apiKey, model, messages, stream, maxTokens, temperature, referer, includeReasoning }) {
  const payload = {
    model,
    messages,
    stream,
    temperature
  };
  if (Number.isFinite(maxTokens) && maxTokens > 0) {
    payload.max_tokens = Math.min(MAX_TOKENS_CAP, Math.max(128, Math.floor(maxTokens)));
  }
  if (includeReasoning) {
    // Modele wnioskujące (GLM 5.3, Nemotron Ultra) współdzielą budżet wyjściowy z „myśleniem”.
    // Domyślnie nie wysyłamy max_tokens, aby OpenRouter nie ucinał odpowiedzi w połowie myślenia.
    payload.reasoning = { effort: 'medium' };
  }
  return fetch('https://openrouter.ai/api/v1/chat/completions', {
    method: 'POST',
    headers: {
      'Authorization': `Bearer ${apiKey}`,
      'Content-Type': 'application/json',
      'HTTP-Referer': referer,
      'X-Title': 'Atlas Prawa Pracy'
    },
    body: JSON.stringify(payload)
  });
}

async function callOpenRouterQueue({ apiKey, models, messages, stream, maxTokens, temperature, referer }) {
  let lastStatus = 503;
  let sawRateLimit = false;

  for (const model of models) {
    // Podwójna straż: nawet przy błędnej konfiguracji env nie wywołamy płatnego modelu.
    if (!isAllowedFreeModel(model)) continue;

    try {
      let response = await fetchOpenRouterModel({
        apiKey, model, messages, stream, maxTokens, temperature, referer, includeReasoning: true
      });

      // Jeśli dany dostawca modelu nie akceptuje parametru `reasoning`, ponów bez niego.
      if (response.status === 400) {
        try { await response.body?.cancel(); } catch { /* ignoruj */ }
        response = await fetchOpenRouterModel({
          apiKey, model, messages, stream, maxTokens, temperature, referer, includeReasoning: false
        });
      }

      if (response.ok) {
        return { ok: true, response, model };
      }

      lastStatus = response.status;
      if (response.status === 429) {
        sawRateLimit = true;
      }

      // Przejdź do kolejnego darmowego modelu przy chwilowym przeciążeniu / limicie / niedostępnym slug'u.
      if ([400, 404, 408, 429, 500, 502, 503, 504].includes(response.status)) {
        try { await response.body?.cancel(); } catch { /* ignoruj */ }
        continue;
      }

      // Inne błędy (np. 401/403 zły klucz po stronie właściciela) — nie próbuj dalej.
      try { await response.body?.cancel(); } catch { /* ignoruj */ }
      return { ok: false, status: response.status, sawRateLimit: false };
    } catch {
      lastStatus = 502;
      continue;
    }
  }

  return { ok: false, status: lastStatus, sawRateLimit };
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const origin = request.headers.get('Origin') || '';
    const allowedSet = resolveAllowedOrigins(env.ALLOWED_ORIGINS);
    const corsHeaders = getCorsHeaders(origin, allowedSet);

    if (request.method === 'OPTIONS') {
      if (origin && !isOriginAllowed(origin, allowedSet)) {
        return new Response(null, { status: 403 });
      }
      return new Response(null, { status: 204, headers: corsHeaders });
    }

    if (origin && !isOriginAllowed(origin, allowedSet)) {
      return jsonResponse(
        { error: 'Niedozwolone źródło żądania (Origin).', code: 'ORIGIN_DENIED' },
        403,
        {}
      );
    }

    const maxReq = parseIntEnv(env.RATE_LIMIT_MAX, 8, 1, 100);
    const windowSec = parseIntEnv(env.RATE_LIMIT_WINDOW_SEC, 21600, 60, 86400);
    const burstMax = parseIntEnv(env.BURST_LIMIT_MAX, 4, 1, 30);
    const burstWindowSec = 60;
    const nowMs = Date.now();

    const ip = request.headers.get('CF-Connecting-IP') || '0.0.0.0';
    const deviceId = sanitizeDeviceId(request.headers.get('X-Device-Id'));
    const salt = typeof env.RATE_LIMIT_SALT === 'string' ? env.RATE_LIMIT_SALT : 'atlas-prawa-pracy-v1';
    const deviceHash = await sha256Hex(`${salt}:${ip}:${deviceId}`);
    const quotaKey = `quota:${deviceHash}`;
    const burstKey = `burst:${deviceHash}`;

    // Bezpieczny odczyt aktualnego stanu limitu bez zużywania zapytania.
    if (request.method === 'GET' && url.pathname === '/v1/quota') {
      const saved = await kvGetJson(env, quotaKey);
      const snapshot = computeQuotaSnapshot(saved?.timestamps, maxReq, windowSec, nowMs);
      return jsonResponse(
        {
          limit: snapshot.limit,
          remaining: snapshot.remaining,
          resetAt: snapshot.resetAt,
          windowSec: snapshot.windowSec,
          models: resolveAllowedModels(env.OPENROUTER_MODELS)
        },
        200,
        corsHeaders,
        rateLimitHeaders(snapshot)
      );
    }

    if (request.method !== 'POST' || url.pathname !== '/v1/chat') {
      return jsonResponse({ error: 'Nie znaleziono zasobu.', code: 'NOT_FOUND' }, 404, corsHeaders);
    }

    if (!env.OPENROUTER_API_KEY || typeof env.OPENROUTER_API_KEY !== 'string') {
      return jsonResponse(
        {
          error: 'Proxy AI nie ma jeszcze skonfigurowanego sekretu OPENROUTER_API_KEY po stronie Cloudflare.',
          code: 'SERVER_MISCONFIGURED'
        },
        503,
        corsHeaders
      );
    }

    // 1. Walidacja wejścia
    let body;
    try {
      const rawText = await request.text();
      if (rawText.length > 24000) {
        return jsonResponse({ error: 'Żądanie jest zbyt duże.', code: 'PAYLOAD_TOO_LARGE' }, 413, corsHeaders);
      }
      body = JSON.parse(rawText);
    } catch {
      return jsonResponse({ error: 'Nieprawidłowy format JSON.', code: 'BAD_REQUEST' }, 400, corsHeaders);
    }

    const validated = validateAndSanitizeMessages(body?.messages);
    if (validated.error) {
      return jsonResponse({ error: validated.error, code: 'BAD_REQUEST' }, 400, corsHeaders);
    }

    const mode = body?.mode === 'json' ? 'json' : 'chat';
    const wantStream = mode === 'json' ? false : body?.stream !== false;
    const rawMaxTokens = body?.maxTokens;
    const parsedMaxTokens = rawMaxTokens !== null && rawMaxTokens !== undefined && rawMaxTokens !== ''
      ? Number.parseInt(String(rawMaxTokens), 10)
      : NaN;
    // Domyślnie undefined -> brak sztucznego limitu max_tokens po stronie OpenRouter.
    const maxTokens = Number.isFinite(parsedMaxTokens) && parsedMaxTokens > 0
      ? Math.min(MAX_TOKENS_CAP, Math.max(128, parsedMaxTokens))
      : undefined;
    const temperature = mode === 'json' ? 0.2 : 0.35;

    // 2. Ochrona przed spamem (burst limit)
    const burstSaved = await kvGetJson(env, burstKey);
    const burstActive = pruneTimestamps(burstSaved?.timestamps, nowMs - burstWindowSec * 1000);
    if (burstActive.length >= burstMax) {
      const burstResetAt = Math.min(...burstActive) + burstWindowSec * 1000;
      const quotaSaved = await kvGetJson(env, quotaKey);
      const qSnap = computeQuotaSnapshot(quotaSaved?.timestamps, maxReq, windowSec, nowMs);
      return jsonResponse(
        {
          error: 'Zbyt wiele pytań naraz. Odczekaj chwilę i spróbuj ponownie.',
          code: 'BURST_LIMIT',
          resetAt: burstResetAt,
          limit: qSnap.limit,
          remaining: qSnap.remaining
        },
        429,
        corsHeaders,
        rateLimitHeaders(qSnap)
      );
    }

    // 3. Główny limit kroczący na urządzenie
    const quotaSaved = await kvGetJson(env, quotaKey);
    const preSnap = computeQuotaSnapshot(quotaSaved?.timestamps, maxReq, windowSec, nowMs);
    if (preSnap.remaining <= 0) {
      return jsonResponse(
        {
          error: 'Wyczerpano darmowy limit pytań dla tego urządzenia.',
          code: 'DEVICE_LIMIT',
          limit: preSnap.limit,
          remaining: 0,
          resetAt: preSnap.resetAt,
          windowSec: preSnap.windowSec
        },
        429,
        corsHeaders,
        rateLimitHeaders(preSnap)
      );
    }

    // Zarezerwuj slot przed wywołaniem OpenRouter (zapobiega równoległemu obejściu limitu).
    const reservedQuota = [...preSnap.active, nowMs];
    const reservedBurst = [...burstActive, nowMs];
    await kvPutJson(env, quotaKey, { timestamps: reservedQuota }, windowSec);
    await kvPutJson(env, burstKey, { timestamps: reservedBurst }, burstWindowSec);
    const postSnap = computeQuotaSnapshot(reservedQuota, maxReq, windowSec, nowMs);

    // 4. Stały prompt systemowy po stronie serwera + kolejka modeli :free
    const pinnedPrompt = mode === 'json' ? JSON_SYSTEM_PROMPT : PINNED_SYSTEM_PROMPT;
    const upstreamMessages = [
      { role: 'system', content: pinnedPrompt },
      ...validated.messages
    ];
    const models = resolveAllowedModels(env.OPENROUTER_MODELS);
    const referer = origin && isOriginAllowed(origin, allowedSet)
      ? `${origin}/Poznaj-swoje-prawa-w-pracy`
      : 'https://michal523.github.io/Poznaj-swoje-prawa-w-pracy';

    const result = await callOpenRouterQueue({
      apiKey: env.OPENROUTER_API_KEY,
      models,
      messages: upstreamMessages,
      stream: wantStream,
      maxTokens,
      temperature,
      referer
    });

    if (!result.ok) {
      // Zwrot slotu w limicie użytkownika — awaria dostawcy nie powinna zmniejszać jego puli.
      await kvPutJson(env, quotaKey, { timestamps: preSnap.active }, windowSec);

      if (result.sawRateLimit) {
        const nextUtcMidnight = new Date(nowMs);
        nextUtcMidnight.setUTCHours(24, 0, 0, 0);
        return jsonResponse(
          {
            error: 'Wspólna dzienna pula darmowych modeli OpenRouter została chwilowo wyczerpana.',
            code: 'GLOBAL_LIMIT',
            limit: preSnap.limit,
            remaining: preSnap.remaining,
            resetAt: nextUtcMidnight.getTime(),
            windowSec: preSnap.windowSec
          },
          429,
          corsHeaders,
          rateLimitHeaders(preSnap)
        );
      }

      return jsonResponse(
        {
          error: 'Darmowe modele AI są chwilowo niedostępne. Możesz spróbować za moment, skorzystać z trybu offline albo dodać własny klucz.',
          code: 'UPSTREAM_UNAVAILABLE'
        },
        503,
        corsHeaders,
        rateLimitHeaders(preSnap)
      );
    }

    const extraHeaders = {
      ...rateLimitHeaders(postSnap),
      'X-Atlas-Model': result.model,
      'X-Content-Type-Options': 'nosniff',
      'Cache-Control': 'no-store'
    };

    if (wantStream) {
      return new Response(result.response.body, {
        status: 200,
        headers: {
          'Content-Type': 'text/event-stream; charset=utf-8',
          'Connection': 'keep-alive',
          ...corsHeaders,
          ...extraHeaders
        }
      });
    }

    const data = await result.response.json();
    const content = data?.choices?.[0]?.message?.content || '';
    return jsonResponse(
      {
        content,
        model: result.model,
        limit: postSnap.limit,
        remaining: postSnap.remaining,
        resetAt: postSnap.resetAt,
        windowSec: postSnap.windowSec
      },
      200,
      corsHeaders,
      extraHeaders
    );
  }
};
