// 16 contest categories, pastel styles (mirroring Color.kt), and AI providers catalog.

export const CATEGORIES = [
  { id: 1, name: 'Przepisy ogólne', shortName: 'Ogólne', description: 'Zasady prawa pracy, równe traktowanie, mobbing oraz rola PIP.', legalScope: 'Art. 1–18(3e), Art. 94(3) KP' },
  { id: 2, name: 'Stosunek pracy', shortName: 'Stosunek pracy', description: 'Rodzaje umów, okresy próbne, wypowiedzenia i świadectwo pracy.', legalScope: 'Art. 22–67, Art. 97 KP' },
  { id: 3, name: 'Wynagrodzenia', shortName: 'Wynagrodzenia', description: 'Ochrona pensji, terminy wypłat, minimalna płaca i potrącenia.', legalScope: 'Art. 78–93 KP' },
  { id: 4, name: 'Czas pracy', shortName: 'Czas pracy', description: 'Normy dobowe i tygodniowe, odpoczynki, nadgodziny oraz pora nocna.', legalScope: 'Art. 128–151(12) KP' },
  { id: 5, name: 'Uprawnienia rodzicielskie', shortName: 'Rodzicielstwo', description: 'Ochrona w ciąży, urlopy macierzyńskie, ojcowskie, rodzicielskie i wychowawcze.', legalScope: 'Art. 176–189(1) KP' },
  { id: 6, name: 'Urlopy pracownicze', shortName: 'Urlopy', description: 'Wymiar 20/26 dni, staż urlopowy, urlop na żądanie i okolicznościowy.', legalScope: 'Art. 152–175 KP' },
  { id: 7, name: 'Młodociani', shortName: 'Młodociani', description: 'Zatrudnianie osób 15–18 lat, nauka zawodu i normy ochronne.', legalScope: 'Art. 190–206 KP' },
  { id: 8, name: 'Niepełnosprawni', shortName: 'Niepełnosprawni', description: 'Skrócony czas pracy, dodatkowa przerwa i dodatkowy urlop.', legalScope: 'Ustawa o rehabilitacji zawodowej' },
  { id: 9, name: 'Legalność zatrudnienia obywateli PL', shortName: 'Obywatele PL', description: 'Zgłoszenia do ZUS, status bezrobotnego i walka z pracą na czarno.', legalScope: 'Ustawa o promocji zatrudnienia' },
  { id: 10, name: 'Legalność zatrudnienia cudzoziemców', shortName: 'Cudzoziemcy', description: 'Tytuły pobytowe, zezwolenia, oświadczenia i obowiązki pracodawcy.', legalScope: 'Przepisy dot. cudzoziemców' },
  { id: 11, name: 'Praca tymczasowa', shortName: 'Praca tymczasowa', description: 'Agencja, pracodawca użytkownik, limity 18/36 miesięcy i zakazy.', legalScope: 'Ustawa o pracy tymczasowej' },
  { id: 12, name: 'Agencje zatrudnienia', shortName: 'Agencje', description: 'Wpis do KRAZ, zakaz pobierania opłat od kandydatów i umowy.', legalScope: 'Art. 18–19i Ustawy o promocji' },
  { id: 13, name: 'Delegowanie', shortName: 'Delegowanie', description: 'Warunki zatrudnienia przy świadczeniu usług w UE i zgłoszenia do PIP.', legalScope: 'Ustawa o delegowaniu pracowników' },
  { id: 14, name: 'Kary porządkowe', shortName: 'Kary', description: 'Upomnienie, nagana, kara pieniężna, wysłuchanie i sprzeciw.', legalScope: 'Art. 108–113 KP' },
  { id: 15, name: 'Wykroczenia', shortName: 'Wykroczenia', description: 'Katalog naruszeń z Działu XIII Kodeksu pracy i grzywny.', legalScope: 'Art. 281–283 KP' },
  { id: 16, name: 'Bezpieczeństwo i higiena pracy', shortName: 'BHP', description: 'Szkolenia, badania lekarskie, ryzyko zawodowe, wypadki i ergonomia.', legalScope: 'Art. 207–237(15) KP' }
];

export const ALL_CATEGORIES = [
  ...CATEGORIES,
  { id: 17, name: 'Wiedza ogólna', shortName: 'Poza bazą 407', description: 'Poza bazą 407 • Umowy cywilne, mobbing 2026, sygnaliści, akta A–E, związki i spory zbiorowe.', legalScope: 'Etap okręgowy i centralny', isExtended: true }
];

const PASTELS_LIGHT = [
  { bg: '#E6ECFA', fg: '#1F3054', border: '#CBD7F2', accent: '#4A66A0' },
  { bg: '#E2F2EA', fg: '#183D2D', border: '#C5E3D4', accent: '#3A7B5E' },
  { bg: '#FBF1D8', fg: '#47360E', border: '#F0DFB3', accent: '#9E7B27' },
  { bg: '#E0F1FA', fg: '#14384B', border: '#BEE1F3', accent: '#357699' },
  { bg: '#FAE6EA', fg: '#4D1E28', border: '#F1C9D1', accent: '#A84B5F' },
  { bg: '#FCEADF', fg: '#4E2A15', border: '#F4D1BA', accent: '#B36339' },
  { bg: '#EEE7FA', fg: '#332152', border: '#D9CAF2', accent: '#6B4EA1' },
  { bg: '#DDF3F0', fg: '#123E38', border: '#BAE3DD', accent: '#2D7E73' },
  { bg: '#F4EDE3', fg: '#403121', border: '#E5D7C4', accent: '#8A6B4A' },
  { bg: '#E7EEF2', fg: '#21343E', border: '#CCDADF', accent: '#4D6E7D' },
  { bg: '#FDF0DF', fg: '#4C3112', border: '#F4DBBA', accent: '#A87032' },
  { bg: '#F0EAF6', fg: '#37274A', border: '#DCD0EA', accent: '#725596' },
  { bg: '#ECF3E0', fg: '#2C3E16', border: '#D6E4BF', accent: '#618235' },
  { bg: '#F9E7E3', fg: '#4C221A', border: '#F0C9C1', accent: '#A85242' },
  { bg: '#FBE5E9', fg: '#4F1B26', border: '#F2C6CE', accent: '#A94458' },
  { bg: '#E5F4E8', fg: '#194123', border: '#C8E7CE', accent: '#3B854B' },
  { bg: '#EAE7F7', fg: '#2D2152', border: '#CEC6EE', accent: '#5D48A3' }
];

const PASTELS_DARK = [
  { bg: '#242F47', fg: '#D5E1FA', border: '#39486B', accent: '#8FAEEB' },
  { bg: '#1D362B', fg: '#CDEEE0', border: '#2F5444', accent: '#7AC9A6' },
  { bg: '#3C3016', fg: '#F7E5B7', border: '#5C4A22', accent: '#DDBA63' },
  { bg: '#1A3342', fg: '#CDE9F7', border: '#2B4F66', accent: '#74BAE0' },
  { bg: '#402028', fg: '#FAD8DF', border: '#61313D', accent: '#E0899B' },
  { bg: '#402617', fg: '#FCE0CE', border: '#613B24', accent: '#E39E74' },
  { bg: '#2F2245', fg: '#E6DAF7', border: '#49356B', accent: '#B295E6' },
  { bg: '#183834', fg: '#C9EFEA', border: '#275751', accent: '#6EC9BD' },
  { bg: '#362C20', fg: '#F0E4D5', border: '#524332', accent: '#C7AD8D' },
  { bg: '#233038', fg: '#D8E6EE', border: '#364954', accent: '#8FB0C2' },
  { bg: '#3D2A15', fg: '#FBE5CA', border: '#5E4121', accent: '#DFAC70' },
  { bg: '#322540', fg: '#E9DEF4', border: '#4D3961', accent: '#B596D9' },
  { bg: '#2B381B', fg: '#E3EFCF', border: '#42572A', accent: '#9EC76B' },
  { bg: '#40221C', fg: '#F7DAD4', border: '#61342C', accent: '#E08E7E' },
  { bg: '#421E26', fg: '#FAD5DC', border: '#632E3A', accent: '#E38699' },
  { bg: '#1E3824', fg: '#D4F0D9', border: '#2E5738', accent: '#7CCB8C' },
  { bg: '#2B2445', fg: '#E1DAF8', border: '#463A70', accent: '#A894EB' }
];

export function categoryById(id) {
  return ALL_CATEGORIES.find((c) => c.id === Number(id)) || CATEGORIES[0];
}

export function pastelForCategory(id, isDark) {
  const idx = Math.max(0, Math.min(16, (Number(id) || 1) - 1));
  return isDark ? PASTELS_DARK[idx] : PASTELS_LIGHT[idx];
}

export const AI_PROVIDERS = [
  {
    id: 'GEMINI_API',
    displayName: 'Gemini API (AI Studio)',
    defaultBaseUrl: 'https://generativelanguage.googleapis.com/v1beta',
    defaultModel: 'gemini-2.5-flash',
    suggestedModels: ['gemini-2.5-flash', 'gemini-2.5-pro', 'gemini-2.5-flash-lite'],
    requiresApiKey: true,
    note: 'Darmowy limit dostępny w Google AI Studio (aistudio.google.com).'
  },
  {
    id: 'GROQ',
    displayName: 'Groq',
    defaultBaseUrl: 'https://api.groq.com/openai/v1',
    defaultModel: 'llama-3.3-70b-versatile',
    suggestedModels: ['llama-3.3-70b-versatile', 'llama-3.1-8b-instant'],
    requiresApiKey: true,
    note: 'Bardzo szybkie modele z darmowym progiem w console.groq.com.'
  },
  {
    id: 'OPENAI',
    displayName: 'OpenAI',
    defaultBaseUrl: 'https://api.openai.com/v1',
    defaultModel: 'gpt-4o-mini',
    suggestedModels: ['gpt-4o-mini', 'gpt-4o', 'gpt-4.1-mini'],
    requiresApiKey: true,
    note: 'Wymaga klucza z platform.openai.com.'
  },
  {
    id: 'OPENROUTER',
    displayName: 'OpenRouter',
    defaultBaseUrl: 'https://openrouter.ai/api/v1',
    defaultModel: 'z-ai/glm-5.3:free',
    suggestedModels: ['z-ai/glm-5.3:free', 'nvidia/nemotron-3-ultra-550b-a55b:free', 'openrouter/free', 'google/gemini-2.5-flash'],
    requiresApiKey: true,
    note: 'Jeden klucz do wysokiej jakości modeli :free (GLM 5.3, Nemotron Ultra, openrouter/free) — ustaw limit 0 $ na kluczu.'
  },
  {
    id: 'ANTHROPIC',
    displayName: 'Anthropic (Claude)',
    defaultBaseUrl: 'https://api.anthropic.com/v1',
    defaultModel: 'claude-3-5-haiku-latest',
    suggestedModels: ['claude-3-5-haiku-latest', 'claude-3-7-sonnet-latest'],
    requiresApiKey: true,
    note: 'Wysyła nagłówek bezpośredniego dostępu przeglądarki Anthropic.'
  },
  {
    id: 'CUSTOM_OPENAI',
    displayName: 'Własne API (OpenAI)',
    defaultBaseUrl: 'http://localhost:11434/v1',
    defaultModel: 'llama3.1',
    suggestedModels: ['llama3.1', 'qwen2.5', 'gpt-4o-mini'],
    requiresApiKey: false,
    note: 'Np. lokalna Ollama, LM Studio lub dowolny serwer zgodny z OpenAI (wymaga włączonego CORS).'
  }
];

export function providerById(id) {
  if (id === 'PUBLIC_FREE') {
    return {
      id: 'PUBLIC_FREE',
      displayName: 'Darmowe AI (OpenRouter Free)',
      defaultBaseUrl: '',
      defaultModel: 'z-ai/glm-5.3:free',
      suggestedModels: ['z-ai/glm-5.3:free', 'nvidia/nemotron-3-ultra-550b-a55b:free', 'openrouter/free'],
      requiresApiKey: false,
      note: 'Wbudowane bezkluczowe AI działające przez bezpieczne proxy Cloudflare Worker.'
    };
  }
  return AI_PROVIDERS.find((p) => p.id === id) || AI_PROVIDERS[0];
}

export const QUICK_PROMPTS = [
  'Kiedy umowa na czas określony staje się umową na czas nieokreślony?',
  'Jakie są wymiary i zasady obliczania stażu urlopu wypoczynkowego?',
  'W jakich terminach można odwołać się do sądu pracy od wypowiedzenia?',
  'Jakie normy czasu pracy obowiązują młodocianych i osoby niepełnosprawne?'
];
