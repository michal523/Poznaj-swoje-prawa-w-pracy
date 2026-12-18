# Atlas Prawa Pracy — „Poznaj swoje prawa w pracy”

Aplikacja edukacyjna na Androida (Kotlin + Jetpack Compose + Material 3) przygotowująca do konkursu Państwowej Inspekcji Pracy **„Poznaj swoje prawa w pracy”**.

## Najważniejsze funkcje

- **Atlas Prawa Pracy (Poradnik)**: 16 pastelowych działów tematycznych z wyszukiwarką pojęć i pytań, bazą 407 oficjalnych pytań z etapu szkolnego (`app/src/main/assets/questions_bank.json`), opracowaniami startowymi (`articles_seed.json`) oraz możliwością dodawania własnych artykułów (ręcznie, z opcjonalną ilustracją z galerii, lub przy użyciu generatora AI).
- **Centrum testów**:
  - *Symulacja etapu szkolnego* (losowy zestaw 25 lub 40 pytań z licznikiem czasu i raportem po działach),
  - *Trening działami* (wszystkie 16 działów),
  - *Powtórka błędnych odpowiedzi*,
  - *Własne testy* tworzone ręcznie lub generowane przez AI.
- **Fiszki prawne**: szybkie powtórki z animowanym odwracaniem kart i śledzeniem opanowania.
- **Asystent AI prawa pracy**: oparty na Firebase AI Logic (Gemini), umożliwiający wyjaśnianie pytań z podstawą prawną, rozmowę wieloturową oraz zamianę odpowiedzi na artykuł w Atlasie lub mini-quiz.
- **Tryb offline**: wszystkie 407 pytań, poradnik, własne artykuły, testy i postępy są zapisywane lokalnie w bazie SQLite (Room).

## Automatyczne budowanie APK na GitHubie (GitHub Actions)

Repozytorium zawiera gotowy workflow **`.github/workflows/android-build.yml`**.

### Ważne dla funkcji AI (Firebase)
Jeśli eksport na GitHuba nie zawiera pliku `app/google-services.json`, funkcje AI zgłoszą błąd braku inicjalizacji `FirebaseApp`. Aby Asystent AI i generatory działały w APK zbudowanym na GitHubie:
1. Dodaj plik `app/google-services.json` z projektu AI Studio do repozytorium na GitHubie **lub**
2. W ustawieniach repozytorium (**Settings → Secrets and variables → Actions**) dodaj sekret **`GOOGLE_SERVICES_JSON_BASE64`** z zawartością `app/google-services.json` zakodowaną w Base64 (`base64 -w 0 app/google-services.json`).

Następnie wejdź w zakładkę **Actions**, uruchom **Android CI - Build Atlas Prawa Pracy** i pobierz gotowy plik **`app-debug.apk`** z sekcji **Artifacts**.

### Opcjonalne budowanie wersji podpisanej Release (`.apk` / `.aab`)

Dodaj w **Settings → Secrets and variables → Actions** sekrety:
- `KEYSTORE_BASE64` — plik klucza `.jks` zakodowany w Base64,
- `STORE_PASSWORD` — hasło do keystore,
- `KEY_PASSWORD` — hasło do klucza (`alias = upload`).

## Budowanie lokalne (Android Studio / terminal)

Wymagane: **JDK 21** oraz Android SDK (Compile SDK 36).

```bash
# Odtwórz klucz debugowy z pliku w repozytorium
base64 -d debug.keystore.base64 > debug.keystore

# Uruchom testy
./gradlew :app:testDebugUnitTest

# Zbuduj APK
./gradlew :app:assembleDebug
```

Gotowy plik APK pojawi się w `app/build/outputs/apk/debug/app-debug.apk`.

## Wersja webowa (laptop / przeglądarka — darmowy GitHub Pages)

W folderze **`web/`** znajduje się pełny odpowiednik webowy aplikacji (**Atlas**, **Quizy**, **Fiszki 3D** oraz **Asystent AI** z wyborem modelu i wieloma kluczami API). Aplikacja na Androida pozostaje nienaruszona, a obie wersje korzystają z jednej wspólnej bazy 407 pytań i 18 artykułów.

### Bezpieczeństwo i prywatność (BYOK)
- W kodzie strony **nie ma żadnych Twoich kluczy API** ani logowania.
- Każdy użytkownik (Ty na laptopie i znajomi u siebie) wpisuje własny klucz API (np. darmowy klucz Gemini z Google AI Studio, Groq, OpenAI, OpenRouter, Claude lub lokalna Ollama).
- Postępy nauki, własne artykuły, testy oraz klucze API zapisują się **wyłącznie lokalnie w przeglądarce** (`localStorage`). Eksport kopii zapasowej JSON świadomie **nie zawiera** kluczy API.

### Jak włączyć darmowy link (jednorazowo na GitHubie)
1. Upewnij się, że repozytorium ma widoczność **Public** (darmowy GitHub Pages bez opłat).
2. Wejdź w **Settings → Pages**.
3. W sekcji **Build and deployment → Source** wybierz **GitHub Actions**.
4. Workflow **Deploy Web - Atlas Prawa Pracy (GitHub Pages)** automatycznie opublikuje stronę i wyświetli gotowy adres `https://<twoj-login>.github.io/<nazwa-repo>/`.

