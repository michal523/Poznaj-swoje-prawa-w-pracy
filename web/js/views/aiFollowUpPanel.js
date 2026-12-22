// Reusable XSS-safe offline explanation card + optional multi-turn AI follow-up drawer.
// Used by both quizView.js and flashcardView.js.

import { streamChatReply, formatAiError } from '../aiClient.js';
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

export function createAiFollowUpController({ store, onOpenSettings }) {
  // Per-question conversation threads: { [questionId]: { open, loading, error, draft, turns: [{ role, text }] } }
  const threads = new Map();
  let abortController = null;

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

    const profile = store.getActiveAiProfile();
    if (!profile) {
      onOpenSettings();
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
        // Remove empty assistant placeholder on hard error
        if (!assistantTurn.text) thread.turns.pop();
      }
    } finally {
      thread.loading = false;
      abortController = null;
      onUpdate();
    }
  }

  function renderPanel({ question, selectedIndex = null, onUpdate }) {
    const thread = getThread(question.id);
    const activeProfile = store.getActiveAiProfile();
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
        : 'Dodaj klucz API w ustawieniach, aby dopytać AI',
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
        msgContainer.appendChild(
          h(
            'div',
            { className: `followup-bubble ${turn.role === 'user' ? 'user' : 'assistant'}` },
            turn.text || '…'
          )
        );
      }
    };
    renderTurns();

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
          h(
            'span',
            { className: 'followup-meta' },
            activeProfile
              ? `${activeProfile.name} • ${activeProfile.modelId} (pytanie i wyjaśnienie offline dołączone automatycznie)`
              : 'Brak aktywnego klucza API (opcjonalne — wyjaśnienie powyżej działa offline)'
          )
        ),
        !activeProfile
          ? h('button', { type: 'button', className: 'btn btn-secondary btn-sm', onClick: onOpenSettings }, 'Dodaj klucz')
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
