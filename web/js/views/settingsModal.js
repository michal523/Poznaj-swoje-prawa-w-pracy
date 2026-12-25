import { AI_PROVIDERS, providerById } from '../catalog.js';
import { BYOK_PROVIDER_LINKS } from '../config.js';
import { validateBaseUrl } from '../aiClient.js';
import { formatTimeUntil } from './quotaUi.js';
import { clear, h, svgIcon, ICONS, showToast } from '../dom.js';

export function openSettingsModal({ store, onClose }) {
  const modalRoot = document.getElementById('modal-root');
  if (!modalRoot) return;

  let showAddForm = store.getAiProfiles().length === 0 && !store.isPublicFreeConfigured();
  let showProxyConfig = false;
  let proxyDraft = store.customProxyUrl || '';
  let proxyError = '';
  let editingId = null;
  let selectedProvider = AI_PROVIDERS[0].id;
  let name = '';
  let modelId = AI_PROVIDERS[0].defaultModel;
  let baseUrl = AI_PROVIDERS[0].defaultBaseUrl;
  let apiKey = '';
  let showKey = false;
  let formError = '';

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

  function resetForm(providerId = AI_PROVIDERS[0].id) {
    const p = providerById(providerId);
    editingId = null;
    selectedProvider = p.id;
    name = '';
    modelId = p.defaultModel;
    baseUrl = p.defaultBaseUrl;
    apiKey = '';
    showKey = false;
    formError = '';
  }

  function startEdit(profile) {
    editingId = profile.id;
    selectedProvider = profile.providerType;
    name = profile.name;
    modelId = profile.modelId;
    baseUrl = profile.baseUrl;
    apiKey = '';
    showKey = false;
    formError = '';
    showAddForm = true;
    render();
  }

  function render() {
    clear(modalRoot);
    const profiles = store.getAiProfiles();
    const activeId = store.getActiveAiProfile()?.id || null;
    const isFreeConfigured = store.isPublicFreeConfigured();
    const isFreeActive = store.isUsingPublicFree();
    const quota = store.getQuotaState();
    const prov = providerById(selectedProvider);

    const freeSubtitle = !isFreeConfigured
      ? 'Proxy Cloudflare nie jest jeszcze podłączone (właściciel może wkleić adres poniżej lub w web/js/config.js).'
      : quota.updatedAt > 0
        ? `GLM 5.3 Free / Nemotron Ultra Free / openrouter/free • zostało ${quota.remaining}/${quota.limit}${quota.resetAt > Date.now() ? ` • odnowienie ${formatTimeUntil(quota.resetAt)}` : ''}`
        : `GLM 5.3 Free / Nemotron Ultra Free / openrouter/free • limit ${quota.limit} pytań / 6 godz.`;

    const publicFreeCard = h(
      'div',
      { className: `public-free-card${isFreeActive ? ' active' : ''}` },
      h(
        'div',
        {
          className: 'public-free-main',
          onClick: () => {
            if (!isFreeConfigured) {
              showProxyConfig = true;
              render();
              return;
            }
            store.selectPublicFreeMode();
            showToast('Przełączono na wbudowane darmowe AI (OpenRouter Free).');
            render();
          }
        },
        h('input', {
          type: 'radio',
          name: 'activeAiProfile',
          checked: isFreeActive,
          disabled: !isFreeConfigured,
          'aria-label': 'Wybierz wbudowane darmowe AI',
          onChange: () => {
            if (isFreeConfigured) {
              store.selectPublicFreeMode();
              render();
            }
          }
        }),
        h(
          'div',
          { className: 'profile-info' },
          h(
            'div',
            { style: { display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap' } },
            h('strong', null, 'Wbudowane darmowe AI (OpenRouter Free)'),
            h(
              'span',
              { className: `badge ${isFreeConfigured ? 'badge-user' : ''}` },
              isFreeConfigured ? 'Bez klucza' : 'Niepodłączone'
            )
          ),
          h('span', null, freeSubtitle)
        )
      ),
      h(
        'div',
        { className: 'public-free-actions' },
        h(
          'button',
          {
            type: 'button',
            className: 'btn btn-ghost btn-sm',
            onClick: () => {
              showProxyConfig = !showProxyConfig;
              proxyError = '';
              render();
            }
          },
          showProxyConfig ? 'Ukryj adres proxy' : isFreeConfigured ? 'Zmień adres proxy' : 'Podłącz adres proxy'
        )
      ),
      showProxyConfig
        ? h(
            'div',
            { className: 'proxy-config-box' },
            h('label', { style: { fontSize: '12px', fontWeight: '600', color: 'var(--ink-muted)' } }, 'Adres Cloudflare Worker (https://...workers.dev)'),
            h(
              'div',
              { style: { display: 'flex', gap: '8px', flexWrap: 'wrap', marginTop: '6px' } },
              h('input', {
                type: 'url',
                className: 'input',
                style: { flex: '1 1 220px' },
                placeholder: 'https://atlas-prawa-ai-proxy.twoja-nazwa.workers.dev',
                value: proxyDraft,
                onInput: (e) => { proxyDraft = e.target.value; }
              }),
              h(
                'button',
                {
                  type: 'button',
                  className: 'btn btn-primary btn-sm',
                  onClick: () => {
                    const raw = proxyDraft.trim();
                    if (!raw) {
                      store.setCustomProxyUrl('');
                      proxyError = '';
                      showProxyConfig = false;
                      showToast('Usunięto własny adres proxy.');
                      render();
                      return;
                    }
                    try {
                      const clean = validateBaseUrl(raw);
                      store.setCustomProxyUrl(clean);
                      store.selectPublicFreeMode();
                      proxyError = '';
                      showProxyConfig = false;
                      showToast('Zapisano adres Cloudflare Worker proxy.');
                      render();
                    } catch (err) {
                      proxyError = err.message || 'Niepoprawny adres URL.';
                      render();
                    }
                  }
                },
                'Zapisz'
              )
            ),
            proxyError ? h('div', { className: 'error-banner', style: { marginTop: '6px' } }, proxyError) : null
          )
        : null
    );

    const card = h(
      'div',
      { className: 'modal-card', role: 'dialog', 'aria-modal': 'true', 'aria-label': 'Model, API i dane lokalne' },
      h(
        'div',
        { className: 'modal-header' },
        h(
          'div',
          null,
          h('p', { className: 'eyebrow' }, 'PRYWATNOŚĆ NA TYM URZĄDZENIU'),
          h('h2', { style: { fontSize: '24px' } }, 'Model i dostawcy AI'),
          h(
            'p',
            { style: { fontSize: '13px', color: 'var(--ink-muted)', marginTop: '4px' } },
            'Domyślne AI działa bez klucza przez bezpieczne proxy z limitem na urządzenie. Własne klucze API zapisują się wyłącznie w pamięci tej przeglądarki i nie trafiają nigdy do kopii zapasowej.'
          )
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
      publicFreeCard,
      h(
        'div',
        { style: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', margin: '16px 0 10px', gap: '8px', flexWrap: 'wrap' } },
        h('strong', { style: { fontSize: '13px', letterSpacing: '0.06em', color: 'var(--secondary)' } }, `WŁASNE PROFILE API — BYOK (${profiles.length})`),
        h(
          'button',
          {
            type: 'button',
            className: 'btn btn-outline btn-sm',
            onClick: () => {
              if (showAddForm) {
                showAddForm = false;
              } else {
                resetForm(selectedProvider);
                showAddForm = true;
              }
              render();
            }
          },
          showAddForm ? 'Ukryj formularz' : '+ Dodaj własny klucz'
        )
      ),
      profiles.length
        ? h(
            'div',
            { className: 'form-stack', style: { gap: '8px', marginBottom: '14px' } },
            ...profiles.map((prof) => {
              const pInfo = providerById(prof.providerType);
              const isActive = prof.id === activeId;
              return h(
                'div',
                {
                  className: `profile-item${isActive ? ' active' : ''}`,
                  onClick: () => {
                    store.selectAiProfile(prof.id);
                    showToast(`Aktywny model: ${prof.name} (${prof.modelId})`);
                    render();
                  }
                },
                h('input', {
                  type: 'radio',
                  name: 'activeAiProfile',
                  checked: isActive,
                  'aria-label': `Wybierz profil ${prof.name}`,
                  onChange: () => {
                    store.selectAiProfile(prof.id);
                    render();
                  }
                }),
                h(
                  'div',
                  { className: 'profile-info' },
                  h('strong', null, prof.name),
                  h('span', null, `${pInfo.displayName} • ${prof.modelId} • ${store.maskedKeyHint(prof)}`)
                ),
                h(
                  'button',
                  {
                    type: 'button',
                    className: 'btn btn-ghost btn-sm',
                    'aria-label': `Edytuj profil ${prof.name}`,
                    onClick: (e) => {
                      e.stopPropagation();
                      startEdit(prof);
                    }
                  },
                  svgIcon(ICONS.edit)
                ),
                h(
                  'button',
                  {
                    type: 'button',
                    className: 'btn btn-ghost btn-sm',
                    style: { color: 'var(--error)' },
                    'aria-label': `Usuń profil ${prof.name}`,
                    onClick: (e) => {
                      e.stopPropagation();
                      store.deleteAiProfile(prof.id);
                      showToast('Usunięto profil API.');
                      render();
                    }
                  },
                  svgIcon(ICONS.trash)
                )
              );
            })
          )
        : null,
      showAddForm
        ? h(
            'div',
            {
              style: {
                padding: '16px',
                borderRadius: 'var(--radius-md)',
                border: '1px solid var(--outline)',
                background: 'var(--bg)'
              },
              className: 'form-stack'
            },
            h('strong', null, editingId ? 'Edytuj połączenie API' : 'Nowe połączenie API'),
            h(
              'div',
              { className: 'chip-scroll', style: { marginBottom: '2px' } },
              ...AI_PROVIDERS.map((p) =>
                h(
                  'button',
                  {
                    type: 'button',
                    className: `chip${selectedProvider === p.id ? ' active' : ''}`,
                    onClick: () => {
                      selectedProvider = p.id;
                      modelId = p.defaultModel;
                      baseUrl = p.defaultBaseUrl;
                      formError = '';
                      render();
                    }
                  },
                  p.displayName
                )
              )
            ),
            h('p', { style: { fontSize: '12.5px', color: 'var(--ink-muted)' } }, prov.note),
            (() => {
              const linkInfo = BYOK_PROVIDER_LINKS.find((l) => l.providerId === selectedProvider);
              if (!linkInfo) return null;
              return h(
                'a',
                {
                  href: linkInfo.url,
                  target: '_blank',
                  rel: 'noopener noreferrer',
                  className: 'lesson-source-link',
                  style: { alignSelf: 'flex-start' }
                },
                `Otwórz panel kluczy: ${linkInfo.name}`,
                svgIcon(ICONS.external)
              );
            })(),
            h(
              'div',
              { className: 'form-row' },
              h(
                'div',
                { className: 'field' },
                h('label', null, 'Nazwa własna (opcjonalnie)'),
                h('input', {
                  type: 'text',
                  className: 'input',
                  placeholder: prov.displayName,
                  value: name,
                  onInput: (e) => { name = e.target.value; }
                })
              ),
              h(
                'div',
                { className: 'field' },
                h('label', null, 'Identyfikator modelu'),
                h('input', {
                  type: 'text',
                  className: 'input',
                  value: modelId,
                  onInput: (e) => { modelId = e.target.value; }
                })
              )
            ),
            h(
              'div',
              { style: { display: 'flex', flexWrap: 'wrap', gap: '6px' } },
              ...prov.suggestedModels.map((m) =>
                h(
                  'button',
                  {
                    type: 'button',
                    className: 'chip',
                    style: { minHeight: '30px', fontSize: '12px', padding: '4px 10px' },
                    onClick: () => {
                      modelId = m;
                      render();
                    }
                  },
                  m
                )
              )
            ),
            h(
              'div',
              { className: 'field' },
              h('label', null, 'Base URL'),
              h('input', {
                type: 'url',
                className: 'input',
                value: baseUrl,
                onInput: (e) => { baseUrl = e.target.value; }
              })
            ),
            h(
              'div',
              { className: 'field' },
              h('label', null, editingId ? 'Nowy klucz API (zostaw puste, aby zachować obecny)' : prov.requiresApiKey ? 'Klucz API *' : 'Klucz API (opcjonalny dla serwera lokalnego)'),
              h(
                'div',
                { style: { display: 'flex', gap: '8px' } },
                h('input', {
                  type: showKey ? 'text' : 'password',
                  className: 'input',
                  style: { flex: 1 },
                  placeholder: 'Wklej swój klucz API…',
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
                )
              )
            ),
            formError ? h('div', { className: 'error-banner' }, formError) : null,
            h(
              'div',
              { style: { display: 'flex', justifyContent: 'flex-end', gap: '8px' } },
              h('button', { type: 'button', className: 'btn btn-outline btn-sm', onClick: () => { showAddForm = false; render(); } }, 'Anuluj'),
              h(
                'button',
                {
                  type: 'button',
                  className: 'btn btn-primary btn-sm',
                  onClick: () => {
                    try {
                      if (!modelId.trim()) throw new Error('Podaj nazwę modelu.');
                      const cleanUrl = validateBaseUrl(baseUrl);
                      if (!editingId && prov.requiresApiKey && !apiKey.trim()) {
                        throw new Error('Wklej klucz API dla wybranego dostawcy.');
                      }
                      store.saveAiProfile({
                        id: editingId,
                        name: name.trim() || prov.displayName,
                        providerType: selectedProvider,
                        modelId: modelId.trim(),
                        baseUrl: cleanUrl,
                        apiKey: apiKey.trim(),
                        activate: true
                      });
                      showToast('Zapisano profil API w pamięci przeglądarki.');
                      showAddForm = false;
                      resetForm(selectedProvider);
                      render();
                    } catch (err) {
                      formError = err.message || 'Sprawdź poprawność pól.';
                      render();
                    }
                  }
                },
                'Zapisz i użyj'
              )
            )
          )
        : null,
      h('div', { className: 'divider' }),
      h('strong', { style: { fontSize: '13px', letterSpacing: '0.06em', color: 'var(--secondary)' } }, 'MOTYW I KOPIA ZAPASOWA POSTĘPÓW'),
      h(
        'div',
        { className: 'form-stack', style: { marginTop: '10px' } },
        h(
          'div',
          { style: { display: 'flex', flexWrap: 'wrap', gap: '8px', alignItems: 'center' } },
          ['system', 'light', 'dark'].map((mode) =>
            h(
              'button',
              {
                type: 'button',
                className: `chip${store.theme === mode ? ' active' : ''}`,
                onClick: () => {
                  store.setTheme(mode);
                  render();
                }
              },
              mode === 'system' ? 'Systemowy' : mode === 'light' ? 'Jasny' : 'Ciemny'
            )
          )
        ),
        h(
          'div',
          { style: { display: 'flex', flexWrap: 'wrap', gap: '8px' } },
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-outline btn-sm',
              onClick: () => {
                const blob = new Blob([store.exportProgressBackup()], { type: 'application/json' });
                const url = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = `atlas-prawa-pracy-postepy-${new Date().toISOString().slice(0, 10)}.json`;
                a.click();
                setTimeout(() => URL.revokeObjectURL(url), 1000);
                showToast('Wyeksportowano postępy (bez kluczy API).');
              }
            },
            'Eksportuj postępy (JSON)'
          ),
          h(
            'label',
            { className: 'btn btn-outline btn-sm', style: { cursor: 'pointer' } },
            'Importuj postępy',
            h('input', {
              type: 'file',
              accept: 'application/json',
              style: { display: 'none' },
              onChange: (e) => {
                const file = e.target.files?.[0];
                if (!file) return;
                const reader = new FileReader();
                reader.onload = () => {
                  try {
                    store.importProgressBackup(String(reader.result));
                    showToast('Zaimportowano postępy i własne materiały.');
                    render();
                  } catch (err) {
                    showToast(err.message || 'Nie udało się odczytać pliku.', true);
                  }
                };
                reader.readAsText(file);
              }
            })
          )
        ),
        h(
          'div',
          { style: { display: 'flex', flexWrap: 'wrap', gap: '8px', paddingTop: '6px' } },
          profiles.length
            ? h(
                'button',
                {
                  type: 'button',
                  className: 'btn btn-danger btn-sm',
                  onClick: () => {
                    if (confirm('Usunąć wszystkie zapisane klucze API z tej przeglądarki?')) {
                      store.clearAllApiKeys();
                      showToast('Usunięto wszystkie klucze API.');
                      render();
                    }
                  }
                },
                'Usuń wszystkie klucze API'
              )
            : null,
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-ghost btn-sm',
              style: { color: 'var(--error)' },
              onClick: () => {
                if (confirm('Wyczyścić wszystkie postępy, zakładki oraz własne testy i artykuły?')) {
                  store.resetAllProgress();
                  showToast('Wyczyszczono lokalne postępy.');
                  render();
                }
              }
            },
            'Resetuj postępy'
          )
        )
      )
    );

    modalRoot.appendChild(card);
    modalRoot.hidden = false;
  }

  render();
}
