// Reusable XSS-safe UI helpers for free AI quota warnings,
// the easily dismissible BYOK guide modal, and offline knowledge search cards.

import { BYOK_PROVIDER_LINKS, LOW_QUOTA_THRESHOLD } from '../config.js';
import { providerById } from '../catalog.js';
import { clear, h, svgIcon, ICONS, showToast } from '../dom.js';

export function formatTimeUntil(resetAtMs, nowMs = Date.now()) {
  const target = Number(resetAtMs || 0);
  if (!Number.isFinite(target) || target <= nowMs) return 'za chwilę';
  const totalMinutes = Math.ceil((target - nowMs) / 60000);
  if (totalMinutes <= 1) return 'za minutę';
  if (totalMinutes < 60) return `za ${totalMinutes} min`;
  const hours = Math.floor(totalMinutes / 60);
  const minutes = totalMinutes % 60;
  if (minutes === 0) return `za ${hours} godz.`;
  return `za ${hours} godz. ${minutes} min`;
}

function formatRemainingQuestionPhrase(count) {
  if (count === 1) return 'Zostało 1 darmowe pytanie';
  if (count >= 2 && count <= 4) return `Zostały ${count} darmowe pytania`;
  return `Zostało ${count} darmowych pytań`;
}

function safeProviderHref(raw) {
  try {
    const u = new URL(String(raw || ''));
    return u.protocol === 'https:' ? u.href : null;
  } catch {
    return null;
  }
}

export function renderLowQuotaBanner({ quota, dismissed = false, onDismiss, onOpenByokGuide }) {
  if (dismissed || !quota || !quota.updatedAt) return null;
  const remaining = Number(quota.remaining);
  if (!Number.isFinite(remaining) || remaining <= 0 || remaining > LOW_QUOTA_THRESHOLD) {
    return null;
  }

  const resetLabel = quota.resetAt > Date.now()
    ? ` • odnowienie ${formatTimeUntil(quota.resetAt)}`
    : '';

  return h(
    'div',
    { className: 'low-quota-banner', role: 'status', 'aria-live': 'polite' },
    h(
      'div',
      { className: 'low-quota-text' },
      h('strong', null, formatRemainingQuestionPhrase(remaining)),
      h('span', null, resetLabel)
    ),
    h(
      'div',
      { className: 'low-quota-actions' },
      h(
        'button',
        {
          type: 'button',
          className: 'low-quota-link',
          onClick: onOpenByokGuide
        },
        'Chcesz bez limitu?'
      ),
      h(
        'button',
        {
          type: 'button',
          className: 'low-quota-close',
          'aria-label': 'Ukryj przypomnienie o limicie',
          onClick: onDismiss
        },
        svgIcon(ICONS.close)
      )
    )
  );
}

export function openByokGuideModal({
  store,
  quota = null,
  reason = 'INFO', // 'DEVICE_LIMIT' | 'GLOBAL_LIMIT' | 'BURST_LIMIT' | 'INFO' | 'PROXY_UNCONFIGURED'
  onClose = null,
  onUseOffline = null
}) {
  const modalRoot = document.getElementById('modal-root');
  if (!modalRoot) return;

  let selectedProviderId = 'GEMINI_API';
  let apiKey = '';
  let showKey = false;
  let formError = '';

  const effectiveQuota = quota || store.getQuotaState();
  const resetPhrase = effectiveQuota?.resetAt > Date.now()
    ? formatTimeUntil(effectiveQuota.resetAt)
    : 'za kilka godzin';

  function onKeydown(e) {
    if (e.key === 'Escape') {
      e.preventDefault();
      close();
    }
  }

  function close() {
    document.removeEventListener('keydown', onKeydown);
    modalRoot.hidden = true;
    clear(modalRoot);
    if (onClose) onClose();
  }

  document.addEventListener('keydown', onKeydown);
  modalRoot.onclick = (e) => {
    if (e.target === modalRoot) close();
  };

  let eyebrow = 'UCZ SIĘ BEZ LIMITU';
  let title = 'Jak dodać własny darmowy klucz API?';
  let intro = 'Możesz w 2 minuty podpiąć własny darmowy klucz (Gemini AI Studio, OpenRouter lub Groq). Klucz zapisuje się wyłącznie w pamięci Twojej przeglądarki.';

  if (reason === 'DEVICE_LIMIT') {
    eyebrow = 'WYCZERPANO PULĘ NA TO URZĄDZENIE';
    title = 'Darmowe pytania chwilowo się skończyły';
    intro = `Twoja pula odnowi się automatycznie ${resetPhrase}. Nie musisz czekać: możesz dalej uczyć się w trybie offline (38 lekcji i 407 wyjaśnień) albo dodać poniżej własny darmowy klucz API.`;
  } else if (reason === 'GLOBAL_LIMIT') {
    eyebrow = 'CHWILOWE PRZECIĄŻENIE';
    title = 'Wspólna dzienna pula darmowych modeli została wykorzystana';
    intro = `OpenRouter odnawia globalny limit o północy UTC (${resetPhrase}). Nadal działają wszystkie 38 lekcji, fiszki i 407 wyjaśnień offline — możesz też wkleić własny bezpłatny klucz poniżej.`;
  } else if (reason === 'BURST_LIMIT') {
    eyebrow = 'ZBYT WIELE PYTAŃ NARAZ';
    title = 'Zrób krótką pauzę (kilkanaście sekund)';
    intro = 'Aby każdy uczeń mógł skorzystać z darmowego AI, ograniczamy liczbę pytań wysyłanych co minutę. Chwilę poczekaj albo dodaj własny klucz API bez tego limitu.';
  } else if (reason === 'PROXY_UNCONFIGURED') {
    eyebrow = 'TRYB OFFLINE GOTOWY';
    title = 'Wbudowane AI nie jest jeszcze uruchomione';
    intro = 'Właściciel strony nie podłączył jeszcze adresu Cloudflare Worker. Wszystkie 38 lekcji i 407 wyjaśnień działają w pełni offline — a jeśli chcesz korzystać z czatu AI już teraz, wklej poniżej własny darmowy klucz.';
  }

  function render() {
    clear(modalRoot);
    const prov = providerById(selectedProviderId);

    const card = h(
      'div',
      {
        className: 'modal-card byok-guide-card',
        role: 'dialog',
        'aria-modal': 'true',
        'aria-label': title
      },
      h(
        'div',
        { className: 'modal-header' },
        h(
          'div',
          null,
          h('p', { className: 'eyebrow' }, eyebrow),
          h('h2', { style: { fontSize: '22px' } }, title),
          h('p', { style: { fontSize: '13.5px', color: 'var(--ink-muted)', marginTop: '6px', lineHeight: '1.55' } }, intro)
        ),
        h(
          'button',
          {
            type: 'button',
            className: 'ghost-icon-btn byok-close-btn',
            'aria-label': 'Zamknij okno',
            onClick: close
          },
          svgIcon(ICONS.close)
        )
      ),
      h(
        'ol',
        { className: 'byok-modal-steps' },
        h('li', null, h('strong', null, '1. Wybierz dostawcę poniżej'), ' — otworzy się w nowej karcie. Załóż darmowe konto (np. przez Google).'),
        h('li', null, h('strong', null, '2. Kliknij „Create API key” / „Create Key”'), ' i skopiuj wygenerowany ciąg znaków (na OpenRouter ustaw limit wydatków 0 $).'),
        h('li', null, h('strong', null, '3. Wklej klucz poniżej'), ' — zapisuje się wyłącznie na tym urządzeniu i nigdy nie trafia do kopii zapasowej.')
      ),
      h(
        'div',
        { className: 'provider-link-grid' },
        ...BYOK_PROVIDER_LINKS.map((item) => {
          const href = safeProviderHref(item.url);
          if (!href) return null;
          return h(
            'a',
            {
              href,
              target: '_blank',
              rel: 'noopener noreferrer',
              className: 'provider-link-card',
              onClick: () => {
                selectedProviderId = item.providerId;
                render();
              }
            },
            h(
              'div',
              { className: 'provider-link-head' },
              h('strong', null, item.name),
              svgIcon(ICONS.external)
            ),
            h('span', { className: 'provider-link-badge' }, item.badge),
            h('p', { className: 'provider-link-desc' }, item.description)
          );
        })
      ),
      h(
        'div',
        { className: 'byok-quick-form' },
        h('strong', { style: { fontSize: '13.5px' } }, 'Szybkie dodanie własnego klucza'),
        h(
          'div',
          { className: 'chip-scroll', style: { marginTop: '8px', marginBottom: '8px' } },
          ...BYOK_PROVIDER_LINKS.map((item) =>
            h(
              'button',
              {
                type: 'button',
                className: `chip${selectedProviderId === item.providerId ? ' active' : ''}`,
                onClick: () => {
                  selectedProviderId = item.providerId;
                  formError = '';
                  render();
                }
              },
              item.name
            )
          )
        ),
        h(
          'div',
          { style: { display: 'flex', gap: '8px', flexWrap: 'wrap' } },
          h('input', {
            type: showKey ? 'text' : 'password',
            className: 'input',
            style: { flex: '1 1 220px' },
            placeholder: `Wklej klucz ${prov.displayName}…`,
            autocomplete: 'off',
            value: apiKey,
            onInput: (e) => { apiKey = e.target.value; }
          }),
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-outline btn-sm',
              style: { minHeight: '44px' },
              onClick: () => {
                showKey = !showKey;
                render();
              }
            },
            showKey ? 'Ukryj' : 'Pokaż'
          ),
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-primary btn-sm',
              style: { minHeight: '44px' },
              onClick: () => {
                const trimmed = apiKey.trim();
                if (trimmed.length < 10) {
                  formError = 'Wklej poprawny klucz API (co najmniej 10 znaków).';
                  render();
                  return;
                }
                store.saveAiProfile({
                  name: prov.displayName,
                  providerType: prov.id,
                  modelId: prov.defaultModel,
                  baseUrl: prov.defaultBaseUrl,
                  apiKey: trimmed,
                  activate: true
                });
                showToast(`Podłączono własny klucz: ${prov.displayName}. Możesz uczyć się bez limitu!`);
                close();
              }
            },
            'Zapisz i używaj'
          )
        ),
        formError ? h('div', { className: 'error-banner', style: { marginTop: '8px' } }, formError) : null
      ),
      h(
        'div',
        { className: 'byok-footer-row' },
        h(
          'button',
          {
            type: 'button',
            className: 'btn btn-outline',
            onClick: () => {
              close();
              if (onUseOffline) onUseOffline();
            }
          },
          'Zostań w trybie offline (38 lekcji i 407 wyjaśnień)'
        ),
        h(
          'button',
          {
            type: 'button',
            className: 'btn btn-ghost btn-sm',
            onClick: close
          },
          'Zamknij'
        )
      )
    );

    modalRoot.appendChild(card);
    modalRoot.hidden = false;
  }

  render();
}

export function renderOfflineSearchCard(results, { onOpenLesson = null, onOpenArticle = null } = {}) {
  if (!Array.isArray(results) || !results.length) {
    return h(
      'div',
      { className: 'offline-search-results' },
      h('strong', { className: 'offline-search-heading' }, 'Wyniki z bazy offline'),
      h('p', { style: { fontSize: '13px', color: 'var(--ink-muted)' } }, 'Nie znaleziono dokładnego dopasowania w 38 lekcjach ani 407 pytaniach. Spróbuj wpisać krótsze słowo kluczowe (np. „urlop”, „okres próbny”, „nadgodziny”).')
    );
  }

  return h(
    'div',
    { className: 'offline-search-results' },
    h('strong', { className: 'offline-search-heading' }, `Dopasowania z bazy offline (${results.length})`),
    h(
      'div',
      { className: 'offline-search-list' },
      ...results.map((item) => {
        const badgeText =
          item.type === 'lesson' ? (item.isExtended ? 'Lekcja poza 407' : 'Lekcja kursu')
            : item.type === 'article' ? 'Artykuł Atlasu'
              : 'Pytanie PIP';

        const actionBtn =
          item.type === 'lesson' && onOpenLesson
            ? h(
                'button',
                {
                  type: 'button',
                  className: 'btn btn-tonal btn-sm',
                  onClick: () => onOpenLesson(item.id)
                },
                'Otwórz lekcję'
              )
            : item.type === 'article' && onOpenArticle
              ? h(
                  'button',
                  {
                    type: 'button',
                    className: 'btn btn-tonal btn-sm',
                    onClick: () => onOpenArticle(item.id)
                  },
                  'Czytaj artykuł'
                )
              : item.type === 'question' && item.lessonId && onOpenLesson
                ? h(
                    'button',
                    {
                      type: 'button',
                      className: 'btn btn-outline btn-sm',
                      onClick: () => onOpenLesson(item.lessonId)
                    },
                    `Zobacz lekcję L${item.lessonId}`
                  )
                : null;

        return h(
          'div',
          { className: 'offline-search-item' },
          h(
            'div',
            { className: 'offline-search-item-head' },
            h('span', { className: 'badge badge-user' }, badgeText),
            item.legalBasis ? h('span', { className: 'offline-basis-pill' }, item.legalBasis) : null
          ),
          h('strong', { className: 'offline-search-title' }, item.title),
          item.correctLabel
            ? h('div', { className: 'offline-search-answer' }, `Poprawna odpowiedź: ${item.correctLabel}`)
            : null,
          item.snippet ? h('p', { className: 'offline-search-snippet' }, `${item.snippet}${item.snippet.length >= 175 ? '…' : ''}`) : null,
          actionBtn ? h('div', { className: 'offline-search-actions' }, actionBtn) : null
        );
      })
    )
  );
}
