// Konfiguracja wbudowanego darmowego AI (Cloudflare Worker -> OpenRouter :free).
// Właściciel strony wkleja adres swojego Workera raz po wdrożeniu z folderu /cloudflare-worker/.
// NIGDY nie wpisuj tutaj klucza API (np. sk-or-v1-...). Klucz żyje wyłącznie w Cloudflare Secret.

export const DEFAULT_PROXY_URL = 'https://atlas-prawa-ai-proxy.michaljaracz11.workers.dev';

export const PUBLIC_FREE_PROVIDER_ID = 'PUBLIC_FREE';
export const DEFAULT_FREE_MODEL_LABEL = 'Darmowe AI (OpenRouter Free)';
export const LOW_QUOTA_THRESHOLD = 2;
export const DEFAULT_QUOTA_LIMIT = 8;
export const DEFAULT_QUOTA_WINDOW_SEC = 21600; // 6 godzin

const FRIENDLY_MODEL_NAMES = {
  'z-ai/glm-5.3:free': 'GLM 5.3 Free',
  'z-ai/glm-latest:free': 'GLM Free',
  'nvidia/nemotron-3-ultra-550b-a55b:free': 'Nemotron Ultra Free',
  'openrouter/free': 'OpenRouter Free'
};

export function formatFreeModelName(modelId) {
  if (!modelId) return 'OpenRouter Free';
  if (FRIENDLY_MODEL_NAMES[modelId]) return FRIENDLY_MODEL_NAMES[modelId];
  const short = String(modelId).split('/').pop() || String(modelId);
  return short.replace(/:free$/i, ' Free');
}

export const BYOK_PROVIDER_LINKS = [
  {
    providerId: 'GEMINI_API',
    name: 'Google AI Studio (Gemini)',
    badge: 'Polecane • darmowy próg',
    url: 'https://aistudio.google.com/apikey',
    description: 'Logowanie kontem Google, szybkie utworzenie klucza Gemini 2.5 Flash bez karty.'
  },
  {
    providerId: 'OPENROUTER',
    name: 'OpenRouter',
    badge: 'Wiele modeli :free',
    url: 'https://openrouter.ai/keys',
    description: 'Dostęp do GLM 5.3 Free, Nemotron Ultra Free i openrouter/free (możesz ustawić limit 0 $).'
  },
  {
    providerId: 'GROQ',
    name: 'Groq',
    badge: 'Bardzo szybkie odpowiedzi',
    url: 'https://console.groq.com/keys',
    description: 'Błyskawiczne modele Llama z wygodnym darmowym progiem dla nauki.'
  }
];
