// Pure browser BYOK AI client supporting SSE streaming and structured JSON output.
// Supports Gemini API, OpenAI, Groq, OpenRouter, Anthropic Claude, and custom OpenAI-compatible servers.

import { providerById } from './catalog.js';
import { PUBLIC_FREE_PROVIDER_ID } from './config.js';

const SYSTEM_PROMPT = [
  'Jesteś ekspertem polskiego prawa pracy i konkursu Państwowej Inspekcji Pracy „Poznaj swoje prawa w pracy”.',
  'Odpowiadasz wyłącznie po polsku, precyzyjnie i przystępnie dla uczniów szkół ponadpodstawowych, powołując się na konkretne i prawdziwe artykuły ustaw.',
  'Urlop wypoczynkowy (art. 152, 154 KP) to WYŁĄCZNIE 20 dni (<10 lat stażu) lub 26 dni (≥10 lat stażu), a w pierwszej pracy 1/12 po każdym miesiącu (art. 153 KP). Nie myl go z oddzielnymi uprawnieniami work-life balance z 2023 r. (5 dni bezpłatnego urlopu opiekuńczego art. 173¹ KP, 2 dni/16 godz. siły wyższej płatne 50% art. 148¹ KP).',
  'Uwzględniaj aktualne zmiany 2025/2026: uzupełniający urlop macierzyński (art. 180² KP), wolna Wigilia 24 grudnia (od 2025 r.), jawność wynagrodzeń w rekrutacji (od 24.12.2025 r.) i zaliczanie oskładkowanych zleceń/JDG do stażu pracy (art. 302¹ KP, od 2026 r.).',
  'Formatuj czytelnie na ekranie telefonu: używaj krótkich nagłówków i list wypunktowanych zamiast szerokich tabel Markdown i nigdy nie wstawiaj tagów HTML takich jak <br>.',
  'Nie wymyślaj nieistniejących przepisów. Jeśli pytanie wykracza poza prawo pracy, grzecznie to zaznacz.'
].join(' ');

export class AiClientError extends Error {
  constructor(message, code = null, meta = null) {
    super(message);
    this.name = 'AiClientError';
    this.code = code;
    this.meta = meta || {};
  }
}

export function isQuotaLimitError(err) {
  const code = err?.code;
  return code === 'DEVICE_LIMIT' || code === 'GLOBAL_LIMIT' || code === 'BURST_LIMIT';
}

function readProxyQuotaHeaders(headers) {
  if (!headers || typeof headers.get !== 'function') return null;
  const limitRaw = headers.get('X-RateLimit-Limit');
  const remRaw = headers.get('X-RateLimit-Remaining');
  const resetRaw = headers.get('X-RateLimit-Reset');
  const winRaw = headers.get('X-Atlas-Quota-Window-Sec');
  const model = headers.get('X-Atlas-Model') || undefined;
  const hasAny = limitRaw !== null || remRaw !== null || resetRaw !== null || model !== undefined;
  if (!hasAny) return null;
  const resetSec = resetRaw !== null ? Number(resetRaw) : NaN;
  return {
    limit: limitRaw !== null ? Number(limitRaw) : undefined,
    remaining: remRaw !== null ? Number(remRaw) : undefined,
    resetAt: Number.isFinite(resetSec) && resetSec > 0 ? resetSec * 1000 : undefined,
    windowSec: winRaw !== null ? Number(winRaw) : undefined,
    lastModel: model
  };
}

function buildProxyMessages(historyTurns, userMessage) {
  const msgs = [
    ...historyTurns
      .filter((t) => t && t.text && String(t.text).trim())
      .map((t) => ({
        role: t.role === 'user' ? 'user' : 'assistant',
        content: String(t.text).trim()
      })),
    { role: 'user', content: String(userMessage || '').trim() }
  ];
  return msgs.slice(-14);
}

async function parseProxyError(response, onQuotaUpdate) {
  const hdrQuota = readProxyQuotaHeaders(response.headers);
  const raw = await response.text().catch(() => '');
  let parsed = null;
  try {
    parsed = JSON.parse(raw);
  } catch { /* ignore */ }

  const code = parsed?.code || (response.status === 429 ? 'DEVICE_LIMIT' : response.status);
  const resetAt = Number(parsed?.resetAt) || hdrQuota?.resetAt || 0;
  const limit = Number.isFinite(Number(parsed?.limit)) ? Number(parsed.limit) : hdrQuota?.limit;
  const remaining = Number.isFinite(Number(parsed?.remaining)) ? Number(parsed.remaining) : hdrQuota?.remaining;
  const windowSec = Number.isFinite(Number(parsed?.windowSec)) ? Number(parsed.windowSec) : hdrQuota?.windowSec;
  const scope = code === 'GLOBAL_LIMIT' ? 'global' : code === 'BURST_LIMIT' ? 'burst' : 'device';

  if (onQuotaUpdate && (hdrQuota || parsed?.limit !== undefined || parsed?.remaining !== undefined)) {
    onQuotaUpdate({ limit, remaining, resetAt: resetAt || undefined, windowSec, scope });
  }

  const msg = parsed?.error || formatAiError(new Error(raw.slice(0, 220)), response.status);
  return new AiClientError(msg, code, { resetAt, limit, remaining, windowSec, scope, status: response.status });
}

export async function fetchPublicQuota({ proxyUrl, deviceId, signal }) {
  const cleanUrl = validateBaseUrl(proxyUrl);
  const res = await fetch(`${cleanUrl}/v1/quota`, {
    method: 'GET',
    headers: { 'X-Device-Id': String(deviceId || 'anon') },
    signal
  });
  if (!res.ok) return null;
  const data = await res.json().catch(() => null);
  if (!data) return null;
  return {
    limit: Number(data.limit),
    remaining: Number(data.remaining),
    resetAt: Number(data.resetAt) || 0,
    windowSec: Number(data.windowSec) || 21600,
    scope: 'device'
  };
}

export function validateBaseUrl(rawUrl) {
  const cleaned = String(rawUrl || '').trim().replace(/\/+$/, '');
  let parsed;
  try {
    parsed = new URL(cleaned);
  } catch {
    throw new AiClientError('Niepoprawny adres Base URL. Wpisz pełny adres zaczynający się od https://.');
  }
  const isLocalHttp =
    parsed.protocol === 'http:' &&
    (parsed.hostname === 'localhost' ||
      parsed.hostname === '127.0.0.1' ||
      parsed.hostname.startsWith('192.168.'));
  if (parsed.protocol !== 'https:' && !isLocalHttp) {
    throw new AiClientError('Adres API musi używać szyfrowanego protokołu https:// (http:// dozwolone tylko dla localhost).');
  }
  return cleaned;
}

export function extractJsonObject(raw) {
  let trimmed = String(raw || '').trim();
  trimmed = trimmed
    .replace(/^```(?:json|JSON)?\s*/i, '')
    .replace(/\s*```$/, '')
    .trim();
  const start = trimmed.indexOf('{');
  const end = trimmed.lastIndexOf('}');
  if (start >= 0 && end > start) {
    return trimmed.slice(start, end + 1);
  }
  return trimmed;
}

function ensureProfile(profile) {
  if (!profile) {
    throw new AiClientError(
      'Najpierw dodaj własny klucz API (np. darmowy klucz Gemini AI Studio lub Groq). Kliknij „Skonfiguruj API AI” w panelu bocznym lub nagłówku.',
      'NO_PROFILE'
    );
  }
  const provider = providerById(profile.providerType);
  if (provider.requiresApiKey && !String(profile.apiKey || '').trim()) {
    throw new AiClientError(
      `Profil „${profile.name}” nie ma zapisanego klucza API. Uzupełnij klucz w ustawieniach AI.`,
      401
    );
  }
  const baseUrl = validateBaseUrl(profile.baseUrl || provider.defaultBaseUrl);
  return { provider, baseUrl, modelId: profile.modelId || provider.defaultModel, apiKey: String(profile.apiKey || '').trim() };
}

function buildRequest({ provider, baseUrl, modelId, apiKey, historyTurns, userMessage, stream, jsonMode, maxTokens }) {
  if (provider.id === 'GEMINI_API') {
    const cleanModel = modelId.replace(/^models\//, '');
    const action = stream ? 'streamGenerateContent?alt=sse' : 'generateContent';
    const url = `${baseUrl}/models/${encodeURIComponent(cleanModel)}:${action}`;
    const contents = [
      ...historyTurns.map((t) => ({
        role: t.role === 'user' ? 'user' : 'model',
        parts: [{ text: t.text }]
      })),
      { role: 'user', parts: [{ text: userMessage }] }
    ];
    const generationConfig = { maxOutputTokens: maxTokens };
    if (jsonMode) generationConfig.responseMimeType = 'application/json';
    return {
      url,
      headers: {
        'Content-Type': 'application/json',
        'x-goog-api-key': apiKey
      },
      body: JSON.stringify({
        systemInstruction: { parts: [{ text: SYSTEM_PROMPT }] },
        contents,
        generationConfig
      })
    };
  }

  if (provider.id === 'ANTHROPIC') {
    const url = baseUrl.endsWith('/messages') ? baseUrl : `${baseUrl}/messages`;
    const messages = [
      ...historyTurns.map((t) => ({
        role: t.role === 'user' ? 'user' : 'assistant',
        content: t.text
      })),
      { role: 'user', content: userMessage }
    ];
    return {
      url,
      headers: {
        'Content-Type': 'application/json',
        'x-api-key': apiKey,
        'anthropic-version': '2023-06-01',
        'anthropic-dangerous-direct-browser-access': 'true'
      },
      body: JSON.stringify({
        model: modelId,
        system: SYSTEM_PROMPT,
        max_tokens: maxTokens,
        stream,
        messages
      })
    };
  }

  // OpenAI-compatible (OPENAI, GROQ, OPENROUTER, CUSTOM_OPENAI)
  const url = baseUrl.endsWith('/chat/completions') ? baseUrl : `${baseUrl}/chat/completions`;
  const messages = [
    { role: 'system', content: SYSTEM_PROMPT },
    ...historyTurns.map((t) => ({
      role: t.role === 'user' ? 'user' : 'assistant',
      content: t.text
    })),
    { role: 'user', content: userMessage }
  ];
  const headers = { 'Content-Type': 'application/json' };
  if (apiKey) headers['Authorization'] = `Bearer ${apiKey}`;
  if (provider.id === 'OPENROUTER') {
    headers['HTTP-Referer'] = window.location.origin;
    headers['X-Title'] = 'Atlas Prawa Pracy';
  }
  const payload = {
    model: modelId,
    messages,
    stream,
    max_tokens: maxTokens
  };
  if (jsonMode) {
    payload.response_format = { type: 'json_object' };
  }
  return { url, headers, body: JSON.stringify(payload) };
}

function extractSseDelta(providerId, jsonPayload) {
  let obj;
  try {
    obj = JSON.parse(jsonPayload);
  } catch {
    return '';
  }
  if (providerId === 'GEMINI_API') {
    const parts = obj?.candidates?.[0]?.content?.parts;
    return Array.isArray(parts) ? parts.map((p) => p?.text || '').join('') : '';
  }
  if (providerId === 'ANTHROPIC') {
    return obj?.type === 'content_block_delta' ? (obj?.delta?.text || '') : '';
  }
  const choice = obj?.choices?.[0];
  return choice?.delta?.content || choice?.message?.content || '';
}

function extractUnaryText(providerId, rawText) {
  const obj = JSON.parse(rawText);
  if (providerId === 'GEMINI_API') {
    const parts = obj?.candidates?.[0]?.content?.parts;
    return Array.isArray(parts) ? parts.map((p) => p?.text || '').join('') : '';
  }
  if (providerId === 'ANTHROPIC') {
    const content = obj?.content;
    return Array.isArray(content)
      ? content.filter((b) => b?.type === 'text').map((b) => b?.text || '').join('')
      : '';
  }
  return obj?.choices?.[0]?.message?.content || '';
}

async function parseHttpError(response) {
  const raw = await response.text().catch(() => '');
  let detail = raw.slice(0, 220);
  try {
    const json = JSON.parse(raw);
    detail = json?.error?.message || json?.message || detail;
  } catch { /* ignore */ }
  return new AiClientError(formatAiError(new Error(detail), response.status), response.status);
}

export function formatAiError(err, statusCode = null) {
  if (err instanceof AiClientError) return err.message;
  if (err?.name === 'AbortError') return 'Przerwano generowanie odpowiedzi.';
  const raw = String(err?.message || err || '');
  const lower = raw.toLowerCase();
  if (statusCode === 401 || lower.includes('401') || lower.includes('invalid api key')) {
    return 'Nieprawidłowy klucz API (HTTP 401). Sprawdź klucz w oknie „Model i dostawcy AI”.';
  }
  if (statusCode === 403 || lower.includes('403')) {
    return 'Brak dostępu lub błędne uprawnienia klucza API (HTTP 403).';
  }
  if (statusCode === 404 || lower.includes('404')) {
    return 'Nie znaleziono wybranego modelu lub adresu API (HTTP 404). Zweryfikuj nazwę modelu oraz Base URL.';
  }
  if (statusCode === 429 || lower.includes('429') || lower.includes('quota') || lower.includes('rate limit')) {
    return 'Przekroczono limit zapytań wybranego API (HTTP 429). Odczekaj chwilę lub przełącz profil AI.';
  }
  if (lower.includes('failed to fetch') || lower.includes('networkerror') || lower.includes('load failed')) {
    return 'Nie udało się połączyć z serwerem AI z przeglądarki. Sprawdź połączenie z internetem — lub czy własny serwer ma włączony nagłówek CORS (dla Gemini, Groq, OpenRouter i OpenAI działa bezpośrednio).';
  }
  return statusCode ? `Błąd HTTP ${statusCode}: ${raw}` : (raw || 'Nie udało się uzyskać odpowiedzi AI.');
}

export async function streamChatReply({
  profile,
  historyTurns = [],
  userMessage,
  onChunk,
  signal,
  deviceId = '',
  onQuotaUpdate = null,
  onModelResolved = null
}) {
  if (!profile) {
    throw new AiClientError(
      'Dodaj własny klucz API (np. darmowy Gemini z Google AI Studio) lub skorzystaj z trybu offline.',
      'NO_PROFILE'
    );
  }

  // Wbudowane darmowe AI przez Cloudflare Worker proxy (-> OpenRouter :free)
  if (profile.providerType === PUBLIC_FREE_PROVIDER_ID || profile.isPublicFree) {
    if (!profile.baseUrl) {
      throw new AiClientError(
        'Wbudowane darmowe AI nie jest jeszcze podłączone do adresu Cloudflare Worker.',
        'PROXY_UNCONFIGURED'
      );
    }
    const cleanBase = validateBaseUrl(profile.baseUrl);
    let response;
    try {
      response = await fetch(`${cleanBase}/v1/chat`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-Device-Id': String(deviceId || 'anon')
        },
        body: JSON.stringify({
          messages: buildProxyMessages(historyTurns, userMessage),
          stream: true,
          mode: 'chat'
        }),
        signal
      });
    } catch (err) {
      throw new AiClientError(formatAiError(err));
    }

    if (!response.ok) {
      throw await parseProxyError(response, onQuotaUpdate);
    }

    const hdrQuota = readProxyQuotaHeaders(response.headers);
    if (hdrQuota && onQuotaUpdate) {
      onQuotaUpdate({ ...hdrQuota, scope: 'device' });
    }
    if (hdrQuota?.lastModel && onModelResolved) {
      onModelResolved(hdrQuota.lastModel);
    }
    if (!response.body) {
      throw new AiClientError('Przeglądarka nie otrzymała strumienia odpowiedzi z proxy AI.');
    }

    const reader = response.body.getReader();
    const decoder = new TextDecoder('utf-8');
    let pending = '';
    let fullText = '';
    let sawReasoningOnly = false;
    let streamError = null;
    let finishReason = '';

    const processLine = (line) => {
      if (!line.startsWith('data:')) return;
      const payload = line.slice(5).trim();
      if (!payload || payload === '[DONE]') return;
      let obj = null;
      try {
        obj = JSON.parse(payload);
      } catch {
        return;
      }
      if (obj?.error) {
        streamError = obj.error;
        return;
      }
      const choice = obj?.choices?.[0];
      if (choice?.finish_reason) finishReason = String(choice.finish_reason);
      const delta = choice?.delta?.content || choice?.message?.content || choice?.text || '';
      if (delta) {
        fullText += delta;
        if (onChunk) onChunk(fullText);
      } else if (choice?.delta?.reasoning || choice?.delta?.reasoning_content || choice?.delta?.reasoning_details) {
        sawReasoningOnly = true;
      }
    };

    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      pending += decoder.decode(value, { stream: true });
      const lines = pending.split(/\r?\n/);
      pending = lines.pop() || '';
      for (const line of lines) {
        processLine(line);
      }
    }
    if (pending.trim()) {
      processLine(pending);
    }

    if (streamError && !fullText.trim()) {
      const errCode = Number(streamError.code) || null;
      const errMsg = String(streamError.message || 'Błąd strumienia OpenRouter.');
      if (errCode === 429) {
        throw new AiClientError(
          'Wybrany darmowy model jest chwilowo przeciążony (429). Spróbuj ponownie za moment.',
          'GLOBAL_LIMIT'
        );
      }
      throw new AiClientError(formatAiError(new Error(errMsg), errCode), errCode);
    }

    if (!fullText.trim()) {
      const modelNote = hdrQuota?.lastModel ? ` (${hdrQuota.lastModel})` : '';
      if (sawReasoningOnly || finishReason === 'length') {
        throw new AiClientError(
          `Model${modelNote} wykorzystał cały limit tokenów na myślenie i nie zdążył napisać odpowiedzi. Spróbuj zadać pytanie krócej lub ponów za chwilę.`
        );
      }
      throw new AiClientError(`Darmowy model AI${modelNote} zwrócił pustą odpowiedź. Spróbuj ponownie.`);
    }
    return fullText;
  }

  const cfg = ensureProfile(profile);
  const req = buildRequest({
    ...cfg,
    historyTurns,
    userMessage,
    stream: true,
    jsonMode: false,
    maxTokens: 4096
  });

  let response;
  try {
    response = await fetch(req.url, {
      method: 'POST',
      headers: req.headers,
      body: req.body,
      signal
    });
  } catch (err) {
    throw new AiClientError(formatAiError(err));
  }

  if (!response.ok) {
    throw await parseHttpError(response);
  }
  if (!response.body) {
    throw new AiClientError('Przeglądarka nie otrzymała strumienia odpowiedzi z serwera AI.');
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder('utf-8');
  let pending = '';
  let fullText = '';

  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    pending += decoder.decode(value, { stream: true });
    const lines = pending.split(/\r?\n/);
    pending = lines.pop() || '';
    for (const line of lines) {
      if (!line.startsWith('data:')) continue;
      const payload = line.slice(5).trim();
      if (!payload || payload === '[DONE]') continue;
      const delta = extractSseDelta(cfg.provider.id, payload);
      if (delta) {
        fullText += delta;
        if (onChunk) onChunk(fullText);
      }
    }
  }

  if (!fullText.trim()) {
    throw new AiClientError('Model AI zwrócił pustą odpowiedź.');
  }
  return fullText;
}

export async function streamQuestionExplanation({ profile, question, selectedOptionIndex, onChunk, signal }) {
  const letters = ['A', 'B', 'C'];
  const optionText = (idx) => (idx === 0 ? question.optionA : idx === 1 ? question.optionB : question.optionC);
  const selectedLabel =
    selectedOptionIndex !== null && selectedOptionIndex !== undefined
      ? `${letters[selectedOptionIndex] || '?'}) ${optionText(selectedOptionIndex)}`
      : 'brak odpowiedzi';
  const correctLetter = letters[question.correctIndex] || 'A';

  const prompt = [
    'Wyjaśnij poniższe pytanie z konkursu „Poznaj swoje prawa w pracy”.',
    `Pytanie: ${question.questionText}`,
    `A) ${question.optionA}`,
    `B) ${question.optionB}`,
    `C) ${question.optionC}`,
    `Poprawna odpowiedź: ${correctLetter}) ${optionText(question.correctIndex)}`,
    `Odpowiedź użytkownika: ${selectedLabel}`,
    '',
    'Podaj zwięzłą odpowiedź w 3 krótkich częściach:',
    '1. Podstawa prawna (konkretny artykuł i ustawa).',
    `2. Dlaczego odpowiedź ${correctLetter} jest poprawna.`,
    '3. Wskazówka do zapamiętania na konkurs.'
  ].join('\n');

  return streamChatReply({ profile, historyTurns: [], userMessage: prompt, onChunk, signal });
}

async function generateJson({ profile, userPrompt, maxTokens, signal, deviceId = '', onQuotaUpdate = null }) {
  if (!profile) {
    throw new AiClientError(
      'Dodaj własny klucz API lub skorzystaj z wbudowanego darmowego AI.',
      'NO_PROFILE'
    );
  }

  if (profile.providerType === PUBLIC_FREE_PROVIDER_ID || profile.isPublicFree) {
    if (!profile.baseUrl) {
      throw new AiClientError('Wbudowane darmowe AI nie ma jeszcze skonfigurowanego adresu proxy.', 'PROXY_UNCONFIGURED');
    }
    const cleanBase = validateBaseUrl(profile.baseUrl);
    let response;
    try {
      response = await fetch(`${cleanBase}/v1/chat`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-Device-Id': String(deviceId || 'anon')
        },
        body: JSON.stringify({
          messages: [{ role: 'user', content: userPrompt }],
          stream: false,
          mode: 'json'
        }),
        signal
      });
    } catch (err) {
      throw new AiClientError(formatAiError(err));
    }

    if (!response.ok) {
      throw await parseProxyError(response, onQuotaUpdate);
    }

    const hdrQuota = readProxyQuotaHeaders(response.headers);
    if (hdrQuota && onQuotaUpdate) {
      onQuotaUpdate({ ...hdrQuota, scope: 'device' });
    }
    const payload = await response.json();
    const jsonStr = extractJsonObject(payload?.content || '');
    try {
      return JSON.parse(jsonStr);
    } catch {
      throw new AiClientError('Model AI nie zwrócił poprawnego formatu JSON. Spróbuj ponownie.');
    }
  }

  const cfg = ensureProfile(profile);
  const isOpenAiCompat = ['OPENAI', 'GROQ', 'OPENROUTER', 'CUSTOM_OPENAI'].includes(cfg.provider.id);
  const makeReq = (jsonMode) =>
    buildRequest({
      ...cfg,
      historyTurns: [],
      userMessage: userPrompt,
      stream: false,
      jsonMode,
      maxTokens
    });

  const doFetch = async (reqObj) => {
    try {
      return await fetch(reqObj.url, {
        method: 'POST',
        headers: reqObj.headers,
        body: reqObj.body,
        signal
      });
    } catch (err) {
      throw new AiClientError(formatAiError(err));
    }
  };

  let response = await doFetch(makeReq(true));
  if (!response.ok && response.status === 400 && isOpenAiCompat) {
    response = await doFetch(makeReq(false));
  }
  if (!response.ok) {
    throw await parseHttpError(response);
  }
  const rawBody = await response.text();
  const text = extractUnaryText(cfg.provider.id, rawBody);
  const jsonStr = extractJsonObject(text);
  try {
    return JSON.parse(jsonStr);
  } catch {
    throw new AiClientError('Model AI nie zwrócił poprawnego formatu JSON. Spróbuj ponownie lub zmień model.');
  }
}

export async function generateArticleDraft({ profile, topic, categoryName, signal, deviceId = '', onQuotaUpdate = null }) {
  const prompt = [
    `Napisz przystępny, merytoryczny artykuł do poradnika „Atlas Prawa Pracy” dla działu: ${categoryName}.`,
    `Temat artykułu: ${topic}.`,
    'Uwzględnij aktualne polskie prawo pracy, podaj dokładną podstawę prawną oraz 3–4 konkretne punkty „W pigułce”.',
    'Zwróć wyłącznie poprawny obiekt JSON (bez dodatkowego tekstu ani znaczników markdown) o strukturze:',
    '{',
    '  "title": "Zwięzły tytuł artykułu",',
    '  "subtitle": "Jednozdaniowe wprowadzenie",',
    '  "legalBasis": "Konkretne artykuły i ustawy, np. Art. 152-168 Kodeksu pracy",',
    '  "readingMinutes": 4,',
    '  "takeaways": ["Punkt 1", "Punkt 2", "Punkt 3"],',
    '  "content": "Treść podzielona na akapity (użyj \\n\\n między akapitami)"',
    '}'
  ].join('\n');

  const obj = await generateJson({ profile, userPrompt: prompt, maxTokens: 2500, signal, deviceId, onQuotaUpdate });
  return {
    title: String(obj.title || topic).trim(),
    subtitle: String(obj.subtitle || '').trim(),
    legalBasis: String(obj.legalBasis || '').trim(),
    readingMinutes: Math.max(2, Math.min(10, Number(obj.readingMinutes) || 4)),
    takeaways: Array.isArray(obj.takeaways)
      ? obj.takeaways.map((s) => String(s).trim()).filter(Boolean)
      : [],
    content: String(obj.content || '').trim()
  };
}

export async function generateQuizDraft({ profile, topic, categoryName, questionCount = 5, signal, deviceId = '', onQuotaUpdate = null }) {
  const safeCount = Math.max(3, Math.min(10, Number(questionCount) || 5));
  const prompt = [
    `Wygeneruj zestaw ${safeCount} pytań konkursowych w stylu konkursu PIP „Poznaj swoje prawa w pracy” z działu: ${categoryName}.`,
    `Temat przewodni: ${topic}.`,
    'Każde pytanie musi mieć dokładnie 3 opcje (A, B, C), jedną poprawną odpowiedź (correctIndex 0, 1 lub 2), podstawę prawną i krótkie wyjaśnienie.',
    'Zwróć wyłącznie poprawny obiekt JSON (bez dodatkowego tekstu ani znaczników markdown) o strukturze:',
    '{',
    '  "title": "Nazwa testu",',
    '  "description": "Krótki opis zakresu",',
    '  "questions": [',
    '    {',
    '      "questionText": "Treść pytania",',
    '      "optionA": "Odpowiedź A",',
    '      "optionB": "Odpowiedź B",',
    '      "optionC": "Odpowiedź C",',
    '      "correctIndex": 0,',
    '      "legalBasis": "Art. ... Kodeksu pracy",',
    '      "explanation": "Krótkie wyjaśnienie"',
    '    }',
    '  ]',
    '}'
  ].join('\n');

  const obj = await generateJson({ profile, userPrompt: prompt, maxTokens: 2500, signal, deviceId, onQuotaUpdate });
  const rawQuestions = Array.isArray(obj.questions) ? obj.questions : [];
  if (!rawQuestions.length) {
    throw new AiClientError('Model AI nie wygenerował żadnych pytań testu.');
  }
  return {
    title: String(obj.title || topic).trim(),
    description: String(obj.description || '').trim(),
    questions: rawQuestions.map((q) => ({
      questionText: String(q.questionText || '').trim(),
      optionA: String(q.optionA || '').trim(),
      optionB: String(q.optionB || '').trim(),
      optionC: String(q.optionC || '').trim(),
      correctIndex: Math.max(0, Math.min(2, Number(q.correctIndex) || 0)),
      legalBasis: String(q.legalBasis || '').trim(),
      explanation: String(q.explanation || '').trim()
    })).filter((q) => q.questionText && q.optionA && q.optionB && q.optionC)
  };
}
