import { CATEGORIES, categoryById, pastelForCategory } from '../catalog.js';
import { streamQuestionExplanation, formatAiError } from '../aiClient.js';
import { clear, h, svgIcon, ICONS } from '../dom.js';

export function createFlashcardView({ store, onOpenSettings }) {
  let state = {
    categoryId: null,
    needsReviewOnly: false,
    deck: [],
    index: 0,
    flipped: false,
    aiText: '',
    aiLoading: false,
    aiError: ''
  };
  let abortController = null;
  const container = h('div', { className: 'flashcard-shell' });

  function cancelAi() {
    if (abortController) {
      abortController.abort();
      abortController = null;
    }
    state.aiLoading = false;
  }

  function rebuildDeck(shuffle = false) {
    cancelAi();
    let pool = [...store.seedQuestions];
    if (state.categoryId) {
      pool = pool.filter((q) => q.categoryId === state.categoryId);
    }
    if (state.needsReviewOnly) {
      pool = pool.filter((q) => store.getProgress(q.id)?.needsReview);
    }
    if (shuffle) {
      for (let i = pool.length - 1; i > 0; i--) {
        const j = Math.floor(Math.random() * (i + 1));
        [pool[i], pool[j]] = [pool[j], pool[i]];
      }
    }
    state.deck = pool;
    state.index = 0;
    state.flipped = false;
    state.aiText = '';
    state.aiError = '';
  }

  function currentCard() {
    return state.deck[state.index] || null;
  }

  function step(delta) {
    if (!state.deck.length) return;
    cancelAi();
    const next = (state.index + delta + state.deck.length) % state.deck.length;
    state.index = next;
    state.flipped = false;
    state.aiText = '';
    state.aiError = '';
    render();
  }

  function flip() {
    if (!currentCard()) return;
    state.flipped = !state.flipped;
    const inner = container.querySelector('.flashcard-inner');
    if (inner) inner.classList.toggle('flipped', state.flipped);
  }

  function mark(mastered) {
    const card = currentCard();
    if (!card) return;
    store.setFlashcardStatus(card.id, mastered);
    if (state.needsReviewOnly && mastered) {
      const prevIdx = state.index;
      state.deck = state.deck.filter((q) => q.id !== card.id);
      state.index = Math.min(prevIdx, Math.max(0, state.deck.length - 1));
      state.flipped = false;
      state.aiText = '';
      state.aiError = '';
      render();
    } else {
      step(1);
    }
  }

  async function explainCard() {
    const card = currentCard();
    if (!card) return;
    const cached = store.getProgress(card.id)?.explanation;
    if (cached) {
      state.aiText = cached;
      state.aiError = '';
      render();
      return;
    }
    const profile = store.getActiveAiProfile();
    if (!profile) {
      onOpenSettings();
      return;
    }
    cancelAi();
    abortController = new AbortController();
    state.aiLoading = true;
    state.aiText = '';
    state.aiError = '';
    render();
    try {
      const final = await streamQuestionExplanation({
        profile,
        question: card,
        selectedOptionIndex: null,
        signal: abortController.signal,
        onChunk: (partial) => {
          state.aiText = partial;
          const box = container.querySelector('.ai-explain-box');
          if (box) box.textContent = partial;
        }
      });
      state.aiText = final;
      store.saveAiExplanation(card.id, final);
    } catch (err) {
      if (err?.name !== 'AbortError') state.aiError = formatAiError(err);
    } finally {
      state.aiLoading = false;
      abortController = null;
      render();
    }
  }

  function render() {
    clear(container);
    const isDark = store.isDarkMode();
    const card = currentCard();
    const stats = store.getStats();

    const header = h(
      'div',
      { className: 'page-header' },
      h(
        'div',
        null,
        h('p', { className: 'eyebrow' }, 'SZYBKIE POWTÓRKI'),
        h('h2', { className: 'page-title' }, 'Fiszki prawne'),
        h('p', { className: 'page-subtitle' }, `Opanowane fiszki: ${stats.flashMastered} / ${stats.totalOfficial}. Kliknij kartę lub wciśnij Spację, aby zobaczyć odpowiedź.`)
      ),
      h(
        'button',
        {
          type: 'button',
          className: 'btn btn-outline btn-sm',
          onClick: () => {
            rebuildDeck(true);
            render();
          }
        },
        svgIcon(ICONS.shuffle),
        'Tasuj talię'
      )
    );

    const filters = h(
      'div',
      { className: 'toolbar' },
      h(
        'select',
        {
          className: 'select',
          style: { flex: 1, minWidth: '220px' },
          'aria-label': 'Wybierz dział fiszek',
          onChange: (e) => {
            state.categoryId = e.target.value ? Number(e.target.value) : null;
            rebuildDeck(false);
            render();
          }
        },
        h('option', { value: '', selected: !state.categoryId }, 'Wszystkie działy (407 pytań)'),
        ...CATEGORIES.map((c) =>
          h('option', { value: c.id, selected: state.categoryId === c.id }, `${c.id}. ${c.name}`)
        )
      ),
      h(
        'button',
        {
          type: 'button',
          className: `chip${state.needsReviewOnly ? ' active' : ''}`,
          onClick: () => {
            state.needsReviewOnly = !state.needsReviewOnly;
            rebuildDeck(false);
            render();
          }
        },
        `Tylko do powtórki (${stats.review})`
      )
    );

    container.appendChild(header);
    container.appendChild(filters);

    if (!card) {
      container.appendChild(
        h(
          'div',
          { className: 'empty-state' },
          h('p', null, state.needsReviewOnly ? 'Świetnie! Nie masz aktualnie żadnych fiszek oznaczonych do powtórki.' : 'Brak fiszek w wybranym dziale.'),
          state.needsReviewOnly
            ? h(
                'button',
                {
                  type: 'button',
                  className: 'btn btn-primary btn-sm',
                  style: { marginTop: '12px' },
                  onClick: () => {
                    state.needsReviewOnly = false;
                    rebuildDeck(false);
                    render();
                  }
                },
                'Pokaż wszystkie fiszki'
              )
            : null
        )
      );
      return;
    }

    const cat = categoryById(card.categoryId);
    const pastel = pastelForCategory(card.categoryId, isDark);
    const letters = ['A', 'B', 'C'];
    const answerText = card.correctIndex === 0 ? card.optionA : card.correctIndex === 1 ? card.optionB : card.optionC;
    const progress = store.getProgress(card.id);

    const stage = h(
      'div',
      { className: 'flashcard-stage' },
      h(
        'div',
        {
          className: `flashcard-inner${state.flipped ? ' flipped' : ''}`,
          role: 'button',
          tabIndex: '0',
          'aria-label': 'Obróć fiszkę',
          onClick: flip,
          onKeydown: (e) => {
            if (e.key === 'Enter' || e.key === ' ') {
              e.preventDefault();
              flip();
            }
          }
        },
        h(
          'div',
          { className: 'flashcard-face' },
          h(
            'div',
            { style: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '8px' } },
            h('span', { className: 'badge', style: { background: pastel.bg, color: pastel.fg, border: `1px solid ${pastel.border}` } }, `${cat.id}. ${cat.shortName}`),
            h('span', { style: { fontSize: '12.5px', color: 'var(--ink-muted)', fontWeight: '600' } }, `${state.index + 1} / ${state.deck.length}`)
          ),
          h('div', { className: 'flashcard-content' }, card.questionText),
          h('div', { className: 'flashcard-hint' }, progress?.flashcardMastered ? '✓ Oznaczone jako opanowane • Kliknij, aby obrócić' : 'Kliknij lub naciśnij Spację, aby odkryć poprawną odpowiedź')
        ),
        h(
          'div',
          { className: 'flashcard-face flashcard-back' },
          h(
            'div',
            { style: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '8px' } },
            h('span', { className: 'badge badge-user' }, `Poprawna odpowiedź: ${letters[card.correctIndex]}`),
            h('span', { style: { fontSize: '12.5px', color: 'var(--ink-muted)', fontWeight: '600' } }, `Pytanie #${card.id}`)
          ),
          h('div', { className: 'flashcard-content' }, answerText),
          h('div', { className: 'flashcard-hint' }, cat.legalScope)
        )
      )
    );

    const actions = h(
      'div',
      { className: 'quiz-footer-nav' },
      h('button', { type: 'button', className: 'btn btn-outline', onClick: () => step(-1) }, '← Poprzednia'),
      h('button', { type: 'button', className: 'btn btn-danger', onClick: () => mark(false) }, 'Do powtórki'),
      h('button', { type: 'button', className: 'btn btn-primary', onClick: () => mark(true) }, 'Umiem ✓'),
      h('button', { type: 'button', className: 'btn btn-outline', onClick: () => step(1) }, 'Następna →')
    );

    const aiBar = h(
      'div',
      { style: { marginTop: '14px', textAlign: 'center' } },
      h(
        'button',
        {
          type: 'button',
          className: 'btn btn-tonal btn-sm',
          disabled: state.aiLoading,
          onClick: explainCard
        },
        state.aiLoading ? h('span', { className: 'spinner sm' }) : svgIcon(ICONS.assistant),
        state.aiLoading ? 'Wyjaśniam…' : 'Wyjaśnij z AI'
      )
    );

    container.appendChild(stage);
    container.appendChild(actions);
    container.appendChild(aiBar);

    if (state.aiText) container.appendChild(h('div', { className: 'ai-explain-box' }, state.aiText));
    if (state.aiError) container.appendChild(h('div', { className: 'error-banner', style: { marginTop: '12px' } }, state.aiError));

    container.appendChild(
      h(
        'div',
        { className: 'kbd-row' },
        h('span', null, h('span', { className: 'kbd' }, 'Spacja'), ' Obróć'),
        h('span', null, h('span', { className: 'kbd' }, '←'), ' / ', h('span', { className: 'kbd' }, '→'), ' Nawigacja'),
        h('span', null, h('span', { className: 'kbd' }, '1'), ' Do powtórki'),
        h('span', null, h('span', { className: 'kbd' }, '2'), ' Umiem')
      )
    );
  }

  return {
    getElement() {
      if (!state.deck.length && store.seedQuestions.length) rebuildDeck(false);
      render();
      return container;
    },
    refresh() {
      if (!state.deck.length && store.seedQuestions.length) rebuildDeck(false);
      render();
    },
    handleKeydown(e) {
      if (['INPUT', 'TEXTAREA', 'SELECT'].includes(document.activeElement?.tagName)) return;
      if (e.key === ' ') {
        e.preventDefault();
        flip();
      } else if (e.key === 'ArrowRight') {
        step(1);
      } else if (e.key === 'ArrowLeft') {
        step(-1);
      } else if (e.key === '1') {
        mark(false);
      } else if (e.key === '2') {
        mark(true);
      }
    }
  };
}
