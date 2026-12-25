# Darmowe AI bez klucza dla odwiedzających — instrukcja uruchomienia (3 kroki)

Ten folder zawiera darmowe proxy **Cloudflare Worker**, które pozwala każdemu odwiedzającemu stronę **Atlas Prawa Pracy** zadawać pytania wysokiej jakości darmowym modelom **OpenRouter `:free`** (`GLM 5.3`, `Nemotron Ultra`, `openrouter/free`) — **bez ujawniania Twojego klucza API w przeglądarce ani w GitHubie**.

Koszt: **0 zł** (darmowy plan Cloudflare Workers + darmowe modele OpenRouter).

---

## Krok 1: Utwórz klucz OpenRouter z limitem wydatków `0 $`
1. Wejdź na [openrouter.ai/keys](https://openrouter.ai/keys) i zaloguj się (np. kontem Google lub GitHub).
2. Kliknij **Create Key**.
3. Ustaw nazwę np. `Atlas Prawa Proxy` i **Credit limit = `0`** (dzięki temu konto nigdy nie wyda ani grosza na płatne modele).
4. Skopiuj wygenerowany klucz (`sk-or-v1-...`).

> Wskazówka: darmowe modele OpenRouter mają limit **50 pytań dziennie** (20/min) bez żadnych wpłat. Po jednorazowym doładowaniu konta `10 $` limit dzienny modeli `:free` rośnie do **1000 pytań dziennie**.

---

## Krok 2: Wgraj proxy do Cloudflare Workers i dodaj sekret
1. Załóż darmowe konto na [dash.cloudflare.com](https://dash.cloudflare.com).
2. Przejdź do **Storage & Databases → KV** i utwórz przestrzeń nazw (np. `atlas-quota-kv`).
3. Przejdź do **Compute (Workers) → Workers & Pages → Create → Create Worker**.
4. Nadaj nazwę (np. `atlas-prawa-ai-proxy`), kliknij **Deploy**, a następnie **Edit code**.
5. Wklej zawartość pliku `worker.js` z tego folderu i kliknij **Deploy**.
6. W ustawieniach Workera (**Settings**) dodaj **runtime** sekret (uważaj, żeby nie wpisać go wyłącznie w sekcji *Build variables*!):
   - W sekcji **Variables and secrets → Add** wybierz typ **Secret**, nazwa `OPENROUTER_API_KEY` → wklej nowy klucz `sk-or-v1-...` z kroku 1 i kliknij **Deploy**.
   - *(Opcjonalnie)* **Variable** `ALLOWED_ORIGINS` = `https://michal523.github.io` (uwaga: przeglądarka wysyła w nagłówku `Origin` **samą domenę** bez ścieżki `/Poznaj-swoje-prawa-w-pracy`).
   - *(Opcjonalnie)* **Variable** `RATE_LIMIT_MAX` = `8` i `RATE_LIMIT_WINDOW_SEC` = `21600` (odnowienie co 6 godzin).
7. Baza **`QUOTA_KV`** jest już podpięta automatycznie w `wrangler.toml`.

Strona działa pod adresem `https://michal523.github.io/Poznaj-swoje-prawa-w-pracy`, a adres Workera to np. `https://atlas-prawa-ai-proxy.twoja-nazwa.workers.dev`.

---

## Krok 3: Wpisz adres Workera w pliku strony
1. Otwórz plik `web/js/config.js`.
2. Wklej adres swojego Workera do stałej `DEFAULT_PROXY_URL`:
   ```js
   export const DEFAULT_PROXY_URL = 'https://atlas-prawa-ai-proxy.twoja-nazwa.workers.dev';
   ```
3. Zrób commit i `git push` na GitHuba — GitHub Pages automatycznie opublikuje stronę z działającym darmowym AI.

---

## Jakie zabezpieczenia są wbudowane?
- **Klucz nigdy nie trafia do przeglądarki ani GitHuba** — żyje tylko jako zaszyfrowany sekret Cloudflare.
- **Wyłącznie modele `:free`** — Worker odrzuca każdy model, który nie kończy się na `:free` (lub nie jest `openrouter/free`).
- **Ochrona przed nadużyciem** — domyślnie **8 pytań na 6 godzin na urządzenie** (hash SHA-256 bez zapisywania surowego IP) oraz limit chwilowy **4 pytania/min**.
- **Brak możliwości podmiany instrukcji systemowej** — serwer wymusza własny prompt z polskiego prawa pracy.
- **Bezpieczny CORS** — odpowiada wyłącznie dla domen z `ALLOWED_ORIGINS`.
