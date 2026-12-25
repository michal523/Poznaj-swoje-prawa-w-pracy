// Reusable XSS-safe offline explanation card + optional multi-turn AI follow-up drawer.
// Used by both quizView.js and flashcardView.js.

import { streamChatReply, formatAiError, isQuotaLimitError } from '../aiClient.js';
import { formatFreeModelName } from '../config.js';
import { renderLowQuotaBanner, openByokGuideModal } from './quotaUi.js';
import { renderMarkdownInto } from '../markdown.js';
import { clear, h, svgIcon, ICONS } from '../dom.js';

const FOLLOW_UP_CHIPS = [
  'Podaj prosty przykład z życia',
  'Jak to najłatwiej zapamiętać?',
  'Czy są ważne wyjątki od tej zasady?',
  'Dlaczego pozostałe odpowiedzi są błędne?'
];

export function renderOfflineExplanationCard(question, { isCorrect = null, selectedIndex = null } = {}) {
  if (!question) return null;
  const hasOffline = Boolean(question.explanation || question.legalBasis || question.tip);
  if (!hasOffline) return null;

  const letters = ['A', 'B', 'C'];
  const stateCls = isCorrect === true ? 'is-correct' : isCorrect === false ? 'is-wrong' : '';

  const headerLabel =
    isCorrect === true
      ? `✓ Dobrze! Dlaczego odpowiedź ${letters[question.correctIndex]} jest poprawna:`
      : isCorrect === false
      ? `✗ Błędna odpowiedź${selectedIndex !== null ? ` (${letters[selectedIndex]})` : ''}. Poprawna to ${letters[question.correctIndex]} — skąd to wynika:`
      : `Wyjaśnienie (poprawna odpowiedź: ${letters[question.correctIndex]}):`;

  return h(
    'div',
    { className: `offline-explain-card ${stateCls}`, role: 'region', 'aria-label': 'Wyjaśnienie pytania' },
    h(
      'div',
      { className: 'offline-explain-head' },
      h('span', { className: 'offline-explain-title' }, headerLabel),
      question.legalBasis
        ? h('span', { className: 'offline-basis-pill' }, question.legalBasis)
        : null
    ),
    question.explanation ? h('p', { className: 'offline-explain-body' }, question.explanation) : null,
    question.tip
      ? h(
          'div',
          { className: 'offline-tip-row' },
          svgIcon(ICONS.bulb),
          h('span', null, h('strong', null, 'Wskazówka: '), question.tip)
        )
      : null,
    question.updateNote
      ? h(
          'div',
          { className: 'lesson-update-box compact' },
          h('strong', null, 'Aktualizacja 2025/2026: '),
          h('span', null, question.updateNote)
        )
      : null
  );
}

export function createAiFollowUpController({ store, onOpenSettings, onOpenByokGuide = null }) {
  // Per-question conversation threads: { [questionId]: { open, loading, error, draft, turns: [{ role, text }] } }
  const threads = new Map();
  let abortController = null;
  let lowQuotaDismissed = false;

  function triggerByokGuide(reason, quota = null) {
    if (onOpenByokGuide) {
      onOpenByokGuide({ reason, quota });
    } else {
      openByokGuideModal({ store, quota, reason });
    }
  }

  function getThread(questionId) {
    const key = String(questionId);
    if (!threads.has(key)) {
      threads.set(key, { open: false, loading: false, error: '', draft: '', turns: [] });
    }
    return threads.get(key);
  }

  function cancel() {
    if (abortController) {
      abortController.abort();
      abortController = null;
    }
    for (const t of threads.values()) t.loading = false;
  }

  function buildContextPrefix(question, selectedIndex) {
    const letters = ['A', 'B', 'C'];
    const opts = [question.optionA, question.optionB, question.optionC];
    const correctLetter = letters[question.correctIndex] || 'A';
    const selectedText =
      selectedIndex !== null && selectedIndex !== undefined
        ? `${letters[selectedIndex]}) ${opts[selectedIndex] || ''}`
        : 'nie wybrano (fiszka / przegląd)';
    const lines = [
      'KONTEKST PYTANIA (konkurs PIP „Poznaj swoje prawa w pracy”):',
      `Pytanie: ${question.questionText}`,
      `A) ${question.optionA}`,
      `B) ${question.optionB}`,
      `C) ${question.optionC}`,
      `Poprawna odpowiedź: ${correctLetter}) ${opts[question.correctIndex] || ''}`,
      `Odpowiedź użytkownika: ${selectedText}`
    ];
    if (question.legalBasis) lines.push(`Podstawa prawna (offline): ${question.legalBasis}`);
    if (question.explanation) lines.push(`Wyjaśnienie offline: ${question.explanation}`);
    if (question.updateNote) lines.push(`Aktualizacja 2025/2026: ${question.updateNote}`);
    lines.push('Odpowiadaj zwięźle, konkretnie i po polsku, trzymając się tego pytania i aktualnych przepisów.');
    return lines.join('\n');
  }

  async function sendTurn({ question, selectedIndex, userText, onUpdate }) {
    const text = String(userText || '').trim();
    if (!text) return;

    const profile = store.getEffectiveAiProfile();
    if (!profile) {
      triggerByokGuide('PROXY_UNCONFIGURED');
      return;
    }

    const thread = getThread(question.id);
    thread.open = true;
    thread.error = '';
    thread.draft = '';
    thread.loading = true;

    const isFirstTurn = thread.turns.length === 0;
    const historyTurns = thread.turns.map((t, idx) => ({
      role: t.role,
      text: idx === 0 && t.role === 'user' ? `${buildContextPrefix(question, selectedIndex)}\n\nPytanie użytkownika: ${t.text}` : t.text
    }));
    const payloadMessage = isFirstTurn
      ? `${buildContextPrefix(question, selectedIndex)}\n\nPytanie użytkownika: ${text}`
      : text;

    thread.turns.push({ role: 'user', text });
    const assistantTurn = { role: 'model', text: '' };
    thread.turns.push(assistantTurn);

    cancel();
    thread.loading = true;
    abortController = new AbortController();
    onUpdate();

    try {
      const full = await streamChatReply({
        profile,
        historyTurns,
        userMessage: payloadMessage,
        signal: abortController.signal,
        deviceId: store.getDeviceId(),
        onQuotaUpdate: (q) => store.updateQuotaState(q),
        onModelResolved: (m) => store.updateQuotaState({ lastModel: m }),
        onChunk: (partial) => {
          assistantTurn.text = partial;
          onUpdate(true);
        }
      });
      assistantTurn.text = full;
      store.saveAiExplanation(question.id, full, question.legalBasis || '');
    } catch (err) {
      if (err?.name !== 'AbortError') {
        thread.error = formatAiError(err);
        if (!assistantTurn.text) thread.turns.pop();
        if (isQuotaLimitError(err)) {
          triggerByokGuide(err.code, store.getQuotaState());
        }
      }
    } finally {
      thread.loading = false;
      abortController = null;
      onUpdate();
    }
  }

  function renderPanel({ question, selectedIndex = null, onUpdate }) {
    const thread = getThread(question.id);
    const activeProfile = store.getEffectiveAiProfile();
    const isFree = Boolean(activeProfile?.isPublicFree);
    const quota = store.getQuotaState();
    const msgContainer = h('div', { className: 'followup-messages' });

    const toggleBtn = h(
      'button',
      {
        type: 'button',
        className: `btn ${thread.open ? 'btn-primary' : 'btn-tonal'} btn-sm`,
        onClick: () => {
          thread.open = !thread.open;
          onUpdate();
        }
      },
      svgIcon(ICONS.assistant),
      thread.open ? 'Ukryj czat AI' : 'Dopytaj AI o to pytanie'
    );

    if (!thread.open) {
      return h('div', { className: 'followup-toggle-row' }, toggleBtn);
    }

    const inputEl = h('input', {
      type: 'text',
      className: 'input followup-input',
      placeholder: activeProfile
        ? 'Zadaj kolejne pytanie do tego zagadnienia…'
        : 'Dodaj własny darmowy klucz API, aby dopytać AI',
      value: thread.draft,
      disabled: thread.loading,
      onInput: (e) => {
        thread.draft = e.target.value;
      },
      onKeydown: (e) => {
        if (e.key === 'Enter' && !e.shiftKey) {
          e.preventDefault();
          if (!thread.loading) sendTurn({ question, selectedIndex, userText: thread.draft, onUpdate });
        }
      }
    });

    const renderTurns = () => {
      clear(msgContainer);
      for (const turn of thread.turns) {
        const isUser = turn.role === 'user';
        const bubble = h('div', { className: `followup-bubble ${isUser ? 'user' : 'assistant'}` });
        if (isUser) {
          bubble.textContent = turn.text || '…';
        } else if (turn.text) {
          renderMarkdownInto(bubble, turn.text);
        } else {
          bubble.textContent = '…';
        }
        msgContainer.appendChild(bubble);
      }
    };
    renderTurns();

    const metaLabel = !activeProfile
      ? 'Wyjaśnienie powyżej działa offline • AI wymaga podłączenia proxy lub własnego klucza'
      : isFree
        ? `Darmowe AI • ${quota.lastModel ? formatFreeModelName(quota.lastModel) : 'OpenRouter Free'}${quota.updatedAt > 0 ? ` • zostało ${quota.remaining}/${quota.limit}` : ''}`
        : `${activeProfile.name} • ${activeProfile.modelId} (pytanie i wyjaśnienie offline dołączone automatycznie)`;

    const lowQuotaBanner = isFree
      ? renderLowQuotaBanner({
          quota,
          dismissed: lowQuotaDismissed,
          onDismiss: () => {
            lowQuotaDismissed = true;
            onUpdate();
          },
          onOpenByokGuide: () => triggerByokGuide('INFO', quota)
        })
      : null;

    const drawer = h(
      'div',
      { className: 'followup-drawer' },
      h(
        'div',
        { className: 'followup-header' },
        h(
          'div',
          null,
          h('strong', null, 'Dopytaj AI w kontekście tego pytania'),
          h('span', { className: 'followup-meta' }, metaLabel)
        ),
        !activeProfile
          ? h('button', { type: 'button', className: 'btn btn-secondary btn-sm', onClick: () => triggerByokGuide('PROXY_UNCONFIGURED') }, 'Dodaj klucz')
          : thread.turns.length
          ? h(
              'button',
              {
                type: 'button',
                className: 'btn btn-ghost btn-sm',
                onClick: () => {
                  cancel();
                  thread.turns = [];
                  thread.error = '';
                  onUpdate();
                }
              },
              'Wyczyść wątek'
            )
          : isFree
          ? h('button', { type: 'button', className: 'btn btn-ghost btn-sm', onClick: onOpenSettings }, 'Własny klucz')
          : null
      ),
      h(
        'div',
        { className: 'followup-chips' },
        ...FOLLOW_UP_CHIPS.map((chip) =>
          h(
            'button',
            {
              type: 'button',
              className: 'chip followup-chip',
              disabled: thread.loading,
              onClick: () => sendTurn({ question, selectedIndex, userText: chip, onUpdate })
            },
            chip
          )
        )
      ),
      thread.turns.length ? msgContainer : null,
      thread.error ? h('div', { className: 'error-banner' }, thread.error) : null,
      lowQuotaBanner,
      h(
        'div',
        { className: 'followup-composer' },
        inputEl,
        h(
          'button',
          {
            type: 'button',
            className: 'btn btn-primary btn-sm',
            disabled: thread.loading,
            'aria-label': 'Wyślij pytanie uzupełniające do AI',
            onClick: () => sendTurn({ question, selectedIndex, userText: thread.draft, onUpdate })
          },
          thread.loading ? h('span', { className: 'spinner sm' }) : svgIcon(ICONS.send),
          'Zapytaj'
        )
      )
    );

    // Expose live streaming patcher for zero-flicker chunk updates
    drawer.__patchStream = () => renderTurns();

    return h('div', { className: 'followup-wrapper' }, toggleBtn, drawer);
  }

  return { cancel, renderPanel };
}
