# Atlas Prawa — „Poznaj swoje prawa w pracy”

Aplikacja edukacyjna na Androida (Kotlin + Jetpack Compose + Material 3) przygotowująca do konkursu Państwowej Inspekcji Pracy **„Poznaj swoje prawa w pracy”**.

## Najważniejsze funkcje

- **Atlas Prawa (Poradnik)**: 16 pastelowych działów tematycznych z wyszukiwarką pojęć i pytań, bazą 407 oficjalnych pytań z etapu szkolnego (`app/src/main/assets/questions_bank.json`), opracowaniami startowymi (`articles_seed.json`) oraz możliwością dodawania własnych artykułów (ręcznie, z opcjonalną ilustracją z galerii, lub przy użyciu generatora AI).
- **Centrum testów**:
  - *Symulacja etapu szkolnego* (losowy zestaw 25 lub 40 pytań z licznikiem czasu i raportem po działach),
  - *Trening działami* (wszystkie 16 działów),
  - *Powtórka błędnych odpowiedzi*,
  - *Własne testy* tworzone ręcznie lub generowane przez AI.
- **Fiszki prawne**: szybkie powtórki z animowanym odwracaniem kart i śledzeniem opanowania.
- **Asystent AI prawa pracy**: oparty na Firebase AI Logic (Gemini), umożliwiający wyjaśnianie pytań z podstawą prawną, rozmowę wieloturową oraz zamianę odpowiedzi na artykuł w Atlasie lub mini-quiz.
- **Tryb offline**: wszystkie 407 pytań, poradnik, własne artykuły, testy i postępy są zapisywane lokalnie w bazie SQLite (Room).

## Automatyczne budowanie APK na GitHubie (GitHub Actions)

Repozytorium zawiera gotowy workflow **`.github/workflows/android-build.yml`**. Po wypchnięciu kodu na GitHuba:

1. Wejdź w zakładkę **Actions** w swoim repozytorium na GitHubie.
2. Wybierz workflow **Android CI - Build Atlas Prawa** (uruchamia się automatycznie przy każdym `push` na `main`/`master` oraz ręcznie przyciskiem **Run workflow**).
3. Po zakończeniu pracy pobierz gotowy plik instalacyjny **`app-debug.apk`** z sekcji **Artifacts** (`atlas-prawa-debug-apk`).

### Opcjonalne budowanie wersji podpisanej Release (`.apk` / `.aab`) na GitHubie

Jeśli chcesz automatycznie budować wersję produkcyjną, dodaj w **Settings → Secrets and variables → Actions** trzy sekrety repozytorium:
- `KEYSTORE_BASE64` — plik klucza `.jks` zakodowany w Base64 (`base64 -w 0 my-upload-key.jks`),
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
