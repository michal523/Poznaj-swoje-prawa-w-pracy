import { CATEGORIES, categoryById, pastelForCategory } from '../catalog.js';
import { generateQuizDraft, streamQuestionExplanation, formatAiError } from '../aiClient.js';
import { clear, h, svgIcon, ICONS, showToast, formatDuration, formatDate } from '../dom.js';

export function createQuizView({ store, onOpenSettings }) {
  let state = {
    mode: 'hub', // 'hub' | 'session' | 'summary' | 'builder'
    session: null,
    builder: null,
    aiBusy: false,
    aiError: ''
  };
  let timerId = null;
  let explainAbort = null;
  const container = h('div');

  function stopTimer() {
    if (timerId) {
      clearInterval(timerId);
      timerId = null;
    }
  }

  function stopExplain() {
    if (explainAbort) {
      explainAbort.abort();
      explainAbort = null;
    }
  }

  function startSession({ mode, title, categoryId = null, questions, isTimed = false }) {
    stopTimer();
    stopExplain();
    if (!questions.length) {
      showToast('Brak pytań w wybranym trybie.', true);
      return;
    }
    state.mode = 'session';
    state.session = {
      mode,
      title,
      categoryId,
      questions,
      index: 0,
      answers: {}, // { [questionId]: selectedOptionIndex }
      isTimed,
      remainingSeconds: isTimed ? questions.length * 60 : 0,
      elapsedSeconds: 0,
      aiText: '',
      aiLoading: false,
      aiError: ''
    };
    timerId = setInterval(() => {
      if (!state.session || state.mode !== 'session') {
        stopTimer();
        return;
      }
      state.session.elapsedSeconds += 1;
      if (state.session.isTimed) {
        state.session.remainingSeconds = Math.max(0, state.session.remainingSeconds - 1);
        if (state.session.remainingSeconds === 0) {
          finishSession();
          return;
        }
      }
      const pill = container.querySelector('.timer-pill');
      if (pill) {
        const secs = state.session.isTimed ? state.session.remainingSeconds : state.session.elapsedSeconds;
        pill.textContent = formatDuration(secs);
        pill.classList.toggle('urgent', state.session.isTimed && secs < 120);
      }
    }, 1000);
    render();
    window.scrollTo({ top: 0, behavior: 'instant' });
  }

  function finishSession() {
    stopTimer();
    stopExplain();
    const sess = state.session;
    if (!sess) return;
    const correctCount = sess.questions.filter((q) => sess.answers[String(q.id)] === q.correctIndex).length;
    store.recordQuizSession({
      mode: sess.mode,
      title: sess.title,
      categoryId: sess.categoryId,
      totalQuestions: sess.questions.length,
      correctCount,
      durationSeconds: sess.elapsedSeconds
    });
    state.mode = 'summary';
    render();
    window.scrollTo({ top: 0, behavior: 'instant' });
  }

  function exitToHub() {
    stopTimer();
    stopExplain();
    state.mode = 'hub';
    state.session = null;
    state.builder = null;
    state.aiError = '';
    render();
  }

  function openBuilder() {
    stopTimer();
    stopExplain();
    state.mode = 'builder';
    state.aiBusy = false;
    state.aiError = '';
    state.builder = {
      title: '',
      description: '',
      categoryId: 2,
      aiTopic: '',
      aiCount: 5,
      draftQuestions: [{ questionText: '', optionA: '', optionB: '', optionC: '', correctIndex: 0 }]
    };
    render();
    window.scrollTo({ top: 0, behavior: 'instant' });
  }

  function render() {
    clear(container);
    if (state.mode === 'session') container.appendChild(renderSession());
    else if (state.mode === 'summary') container.appendChild(renderSummary());
    else if (state.mode === 'builder') container.appendChild(renderBuilder());
    else container.appendChild(renderHub());
  }

  function renderHub() {
    const isDark = store.isDarkMode();
    const stats = store.getStats();
    const customQuizzes = store.getCustomQuizzes();
    const sessions = store.data.recentSessions;
    const catCounts = {};
    for (const q of store.seedQuestions) {
      catCounts[q.categoryId] = (catCounts[q.categoryId] || 0) + 1;
    }

    const header = h(
      'div',
      { className: 'page-header' },
      h(
        'div',
        null,
        h('p', { className: 'eyebrow' }, 'CENTRUM TESTÓW'),
        h('h2', { className: 'page-title' }, 'Quizy i symulacje'),
        h('p', { className: 'page-subtitle' }, `Rozwiązano ${stats.answered} / ${stats.totalOfficial} pytań oficjalnych. Każdy test zapisuje błędy do powtórki.`)
      ),
      h(
        'button',
        { type: 'button', className: 'btn btn-primary', onClick: openBuilder },
        svgIcon(ICONS.plus),
        'Własny test / AI'
      )
    );

    const modeGrid = h(
      'section',
      { className: 'quiz-hero-grid' },
      h(
        'div',
        { className: 'mode-card exam' },
        h('span', { className: 'eyebrow' }, 'EGZAMIN NA CZAS'),
        h('h3', null, 'Symulacja etapu szkolnego'),
        h('p', { style: { fontSize: '13.5px', color: 'var(--ink-muted)', flex: 1 } }, 'Losowe pytania z całej bazy 407 pytań, zegar odliczający (1 min / pytanie) i raport po działach.'),
        h(
          'div',
          { style: { display: 'flex', gap: '8px', flexWrap: 'wrap' } },
          h('button', { type: 'button', className: 'btn btn-primary btn-sm', onClick: () => startSession({ mode: 'EXAM', title: 'Symulacja etapu szkolnego (25 pytań)', questions: store.getRandomQuestions(25), isTimed: true }) }, '25 pytań'),
          h('button', { type: 'button', className: 'btn btn-outline btn-sm', onClick: () => startSession({ mode: 'EXAM', title: 'Symulacja etapu szkolnego (40 pytań)', questions: store.getRandomQuestions(40), isTimed: true }) }, '40 pytań')
        )
      ),
      h(
        'div',
        { className: 'mode-card mistakes' },
        h('span', { className: 'eyebrow' }, 'UTRWALENIE'),
        h('h3', null, `Powtórka błędów (${stats.review})`),
        h('p', { style: { fontSize: '13.5px', color: 'var(--ink-muted)', flex: 1 } }, 'Pytania, w których wcześniej zaznaczono błędną odpowiedź lub oznaczono je w fiszkach do powtórki.'),
        h(
          'button',
          {
            type: 'button',
            className: 'btn btn-danger btn-sm',
            disabled: stats.review === 0,
            onClick: () => startSession({ mode: 'MISTAKES', title: 'Powtórka błędnych odpowiedzi', questions: store.getMistakeQuestions() })
          },
          stats.review > 0 ? 'Rozwiąż błędne pytania' : 'Brak błędów — brawo!'
        )
      ),
      h(
        'div',
        { className: 'mode-card custom' },
        h('span', { className: 'eyebrow' }, 'GENERATOR & EDYTOR'),
        h('h3', null, `Własne zestawy (${customQuizzes.length})`),
        h('p', { style: { fontSize: '13.5px', color: 'var(--ink-muted)', flex: 1 } }, 'Twórz pytania A/B/C ręcznie albo poproś własne API AI o przygotowanie zestawu na konkretny temat.'),
        h('button', { type: 'button', className: 'btn btn-secondary btn-sm', onClick: openBuilder }, 'Utwórz nowy test')
      )
    );

    const customSection = customQuizzes.length
      ? h(
          'section',
          null,
          h('div', { className: 'section-heading' }, h('h3', null, 'Twoje własne testy')),
          h(
            'div',
            { className: 'article-grid' },
            ...customQuizzes.map((qz) =>
              h(
                'div',
                { className: 'card', style: { display: 'flex', flexDirection: 'column', gap: '8px' } },
                h(
                  'div',
                  { style: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '6px' } },
                  h('span', { className: `badge ${qz.source === 'AI' ? 'badge-ai' : 'badge-user'}` }, qz.source === 'AI' ? 'AI' : 'Własny'),
                  h('span', { style: { fontSize: '12px', color: 'var(--ink-muted)' } }, `${qz.questions.length} pytań`)
                ),
                h('h3', { style: { fontSize: '18px' } }, qz.title),
                h('p', { style: { fontSize: '13px', color: 'var(--ink-muted)', flex: 1 } }, qz.description),
                h(
                  'div',
                  { style: { display: 'flex', gap: '8px', marginTop: '6px' } },
                  h(
                    'button',
                    {
                      type: 'button',
                      className: 'btn btn-primary btn-sm',
                      style: { flex: 1 },
                      onClick: () => startSession({ mode: 'CUSTOM', title: qz.title, categoryId: qz.categoryId, questions: qz.questions })
                    },
                    'Rozwiąż'
                  ),
                  h(
                    'button',
                    {
                      type: 'button',
                      className: 'btn btn-ghost btn-sm',
                      style: { color: 'var(--error)' },
                      'aria-label': `Usuń test ${qz.title}`,
                      onClick: () => {
                        if (confirm(`Usunąć test „${qz.title}”?`)) {
                          store.deleteCustomQuiz(qz.id);
                          render();
                        }
                      }
                    },
                    svgIcon(ICONS.trash)
                  )
                )
              )
            )
          )
        )
      : null;

    const categorySection = h(
      'section',
      null,
      h('div', { className: 'section-heading' }, h('h3', null, 'Trening działami (16 kategorii)')),
      h(
        'div',
        { className: 'category-grid' },
        ...CATEGORIES.map((cat) => {
          const pastel = pastelForCategory(cat.id, isDark);
          const count = catCounts[cat.id] || 0;
          return h(
            'button',
            {
              type: 'button',
              className: 'cat-card',
              style: { background: pastel.bg, color: pastel.fg, borderColor: pastel.border },
              onClick: () => startSession({ mode: 'CATEGORY', title: `${cat.id}. ${cat.name}`, categoryId: cat.id, questions: store.getRandomQuestions(15, cat.id) })
            },
            h('strong', { style: { fontSize: '14.5px' } }, `${cat.id}. ${cat.name}`),
            h('span', { style: { fontSize: '12px', opacity: 0.85 } }, `${count} pytań • ${cat.legalScope}`)
          );
        })
      )
    );

    const historySection = sessions.length
      ? h(
          'section',
          null,
          h('div', { className: 'section-heading' }, h('h3', null, 'Ostatnie wyniki')),
          h(
            'div',
            { className: 'search-q-list' },
            ...sessions.slice(0, 6).map((s) => {
              const pct = s.totalQuestions ? Math.round((s.correctCount / s.totalQuestions) * 100) : 0;
              return h(
                'div',
                {
                  className: 'search-q-card',
                  style: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '12px', flexWrap: 'wrap' }
                },
                h(
                  'div',
                  null,
                  h('strong', null, s.title),
                  h('div', { style: { fontSize: '12px', color: 'var(--ink-muted)' } }, `${formatDate(s.completedAt)} • czas: ${formatDuration(s.durationSeconds)}`)
                ),
                h(
                  'span',
                  { className: `badge ${pct >= 70 ? 'badge-user' : 'badge-ai'}`, style: { fontSize: '13px', padding: '5px 10px' } },
                  `${s.correctCount}/${s.totalQuestions} (${pct}%)`
                )
              );
            })
          )
        )
      : null;

    return h('div', null, header, modeGrid, customSection, categorySection, historySection);
  }

  function renderSession() {
    const sess = state.session;
    const isDark = store.isDarkMode();
    const q = sess.questions[sess.index];
    const cat = categoryById(q.categoryId);
    const pastel = pastelForCategory(q.categoryId, isDark);
    const selected = sess.answers[String(q.id)];
    const hasAnswered = selected !== undefined;
    const letters = ['A', 'B', 'C'];
    const options = [q.optionA, q.optionB, q.optionC];
    const pct = Math.round(((sess.index + 1) / sess.questions.length) * 100);

    const runExplain = async () => {
      const cached = q.explanation || store.getProgress(q.id)?.explanation;
      if (cached) {
        sess.aiText = q.legalBasis ? `Podstawa prawna: ${q.legalBasis}\n\n${cached}` : cached;
        sess.aiError = '';
        render();
        return;
      }
      const profile = store.getActiveAiProfile();
      if (!profile) {
        onOpenSettings();
        return;
      }
      stopExplain();
      explainAbort = new AbortController();
      sess.aiLoading = true;
      sess.aiText = '';
      sess.aiError = '';
      render();
      try {
        const final = await streamQuestionExplanation({
          profile,
          question: q,
          selectedOptionIndex: hasAnswered ? selected : null,
          signal: explainAbort.signal,
          onChunk: (partial) => {
            sess.aiText = partial;
            const box = container.querySelector('.ai-explain-box');
            if (box) box.textContent = partial;
          }
        });
        sess.aiText = final;
        store.saveAiExplanation(q.id, final, q.legalBasis || '');
      } catch (err) {
        if (err?.name !== 'AbortError') sess.aiError = formatAiError(err);
      } finally {
        sess.aiLoading = false;
        explainAbort = null;
        render();
      }
    };

    return h(
      'section',
      { className: 'quiz-shell' },
      h(
        'div',
        { className: 'quiz-top-bar' },
        h(
          'button',
          {
            type: 'button',
            className: 'btn btn-ghost btn-sm',
            onClick: () => {
              if (!hasAnswered && Object.keys(sess.answers).length === 0) exitToHub();
              else if (confirm('Zakończyć bieżącą sesję i wrócić do listy quizów?')) exitToHub();
            }
          },
          svgIcon(ICONS.back),
          'Wyjdź'
        ),
        h('strong', { style: { fontSize: '14px', textAlign: 'center', flex: 1 } }, sess.title),
        h(
          'span',
          { className: `timer-pill${sess.isTimed && sess.remainingSeconds < 120 ? ' urgent' : ''}` },
          formatDuration(sess.isTimed ? sess.remainingSeconds : sess.elapsedSeconds)
        )
      ),
      h(
        'div',
        { className: 'progress-track', style: { height: '8px' } },
        h('div', { className: 'progress-fill', style: { width: `${pct}%` } })
      ),
      h(
        'div',
        { className: 'question-card' },
        h(
          'div',
          { style: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '8px', flexWrap: 'wrap' } },
          h('span', { className: 'badge', style: { background: pastel.bg, color: pastel.fg, border: `1px solid ${pastel.border}` } }, `${cat.id}. ${cat.shortName}`),
          h('span', { style: { fontSize: '12.5px', color: 'var(--ink-muted)', fontWeight: '600' } }, `Pytanie ${sess.index + 1} z ${sess.questions.length}`)
        ),
        h('h3', { className: 'question-text' }, q.questionText),
        h(
          'div',
          { className: 'options-list' },
          ...options.map((text, idx) => {
            let cls = 'option-btn';
            if (hasAnswered) {
              if (idx === q.correctIndex) cls += ' correct';
              else if (idx === selected) cls += ' wrong';
              else cls += ' dimmed';
            }
            return h(
              'button',
              {
                type: 'button',
                className: cls,
                disabled: hasAnswered,
                onClick: () => {
                  sess.answers[String(q.id)] = idx;
                  store.recordAnswer(q.id, idx === q.correctIndex);
                  render();
                }
              },
              h('span', { className: 'option-letter' }, letters[idx]),
              h('span', null, text)
            );
          })
        ),
        h(
          'div',
          { style: { marginTop: '16px', display: 'flex', gap: '10px', flexWrap: 'wrap', alignItems: 'center' } },
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-tonal btn-sm',
              disabled: sess.aiLoading,
              onClick: runExplain
            },
            sess.aiLoading ? h('span', { className: 'spinner sm' }) : svgIcon(ICONS.assistant),
            sess.aiLoading ? 'Wyjaśniam…' : 'Wyjaśnij z AI'
          ),
          hasAnswered
            ? h(
                'span',
                { style: { fontSize: '13.5px', fontWeight: '700', color: selected === q.correctIndex ? 'var(--tertiary)' : 'var(--error)' } },
                selected === q.correctIndex ? '✓ Świetnie! Poprawna odpowiedź.' : `✗ Poprawna odpowiedź to ${letters[q.correctIndex]}.`
              )
            : null
        ),
        sess.aiText ? h('div', { className: 'ai-explain-box' }, sess.aiText) : null,
        sess.aiError ? h('div', { className: 'error-banner', style: { marginTop: '12px' } }, sess.aiError) : null
      ),
      h(
        'div',
        { className: 'quiz-footer-nav' },
        h(
          'button',
          {
            type: 'button',
            className: 'btn btn-outline',
            disabled: sess.index === 0,
            onClick: () => {
              stopExplain();
              sess.index -= 1;
              sess.aiText = '';
              sess.aiError = '';
              render();
            }
          },
          '← Poprzednie'
        ),
        h(
          'button',
          {
            type: 'button',
            className: 'btn btn-ghost',
            onClick: finishSession
          },
          'Zakończ wcześniej'
        ),
        h(
          'button',
          {
            type: 'button',
            className: 'btn btn-primary',
            onClick: () => {
              stopExplain();
              if (sess.index + 1 < sess.questions.length) {
                sess.index += 1;
                sess.aiText = '';
                sess.aiError = '';
                render();
              } else {
                finishSession();
              }
            }
          },
          sess.index + 1 < sess.questions.length ? 'Następne →' : 'Zobacz wynik'
        )
      )
    );
  }

  function renderSummary() {
    const sess = state.session;
    const total = sess.questions.length;
    const correct = sess.questions.filter((q) => sess.answers[String(q.id)] === q.correctIndex).length;
    const pct = total ? Math.round((correct / total) * 100) : 0;

    const byCat = new Map();
    for (const q of sess.questions) {
      const entry = byCat.get(q.categoryId) || { total: 0, correct: 0 };
      entry.total += 1;
      if (sess.answers[String(q.id)] === q.correctIndex) entry.correct += 1;
      byCat.set(q.categoryId, entry);
    }

    return h(
      'section',
      { className: 'quiz-shell' },
      h(
        'div',
        { className: 'score-hero' },
        h('p', { className: 'eyebrow' }, 'PODSUMOWANIE TESTU'),
        h('div', { className: 'score-percent' }, `${pct}%`),
        h('p', { style: { fontSize: '17px', fontWeight: '600', marginTop: '8px' } }, `${correct} z ${total} poprawnych odpowiedzi`),
        h('p', { style: { color: 'var(--ink-muted)', marginTop: '4px' } }, `Czas: ${formatDuration(sess.elapsedSeconds)} • ${sess.title}`),
        h(
          'div',
          { style: { display: 'flex', justifyContent: 'center', gap: '10px', marginTop: '18px', flexWrap: 'wrap' } },
          h('button', { type: 'button', className: 'btn btn-primary', onClick: exitToHub }, 'Wróć do Centrum testów'),
          sess.questions.some((q) => sess.answers[String(q.id)] !== q.correctIndex)
            ? h(
                'button',
                {
                  type: 'button',
                  className: 'btn btn-danger',
                  onClick: () =>
                    startSession({
                      mode: 'MISTAKES',
                      title: 'Poprawa błędnych odpowiedzi',
                      questions: sess.questions.filter((q) => sess.answers[String(q.id)] !== q.correctIndex)
                    })
                },
                'Powtórz błędne'
              )
            : null
        )
      ),
      h(
        'div',
        { className: 'card' },
        h('h3', { style: { marginBottom: '12px' } }, 'Wyniki według działów'),
        h(
          'div',
          { className: 'form-stack', style: { gap: '10px' } },
          ...Array.from(byCat.entries()).map(([catId, data]) => {
            const cat = categoryById(catId);
            const cpct = Math.round((data.correct / data.total) * 100);
            return h(
              'div',
              null,
              h(
                'div',
                { className: 'progress-row' },
                h('span', null, `${cat.id}. ${cat.name}`),
                h('strong', null, `${data.correct}/${data.total} (${cpct}%)`)
              ),
              h('div', { className: 'progress-track' }, h('div', { className: 'progress-fill', style: { width: `${cpct}%` } }))
            );
          })
        )
      )
    );
  }

  function renderBuilder() {
    const b = state.builder;
    const activeProfile = store.getActiveAiProfile();

    const generateWithAi = async () => {
      const topic = (b.aiTopic || b.title).trim();
      if (!topic) {
        state.aiError = 'Wpisz temat testu dla generatora AI.';
        render();
        return;
      }
      if (!activeProfile) {
        onOpenSettings();
        return;
      }
      state.aiBusy = true;
      state.aiError = '';
      render();
      try {
        const draft = await generateQuizDraft({
          profile: activeProfile,
          topic,
          categoryName: categoryById(b.categoryId).name,
          questionCount: b.aiCount
        });
        const quiz = store.saveCustomQuiz({
          title: draft.title || topic,
          description: draft.description || `Test wygenerowany przez AI`,
          categoryId: b.categoryId,
          source: 'AI',
          questions: draft.questions
        });
        showToast(`Utworzono test „${quiz.title}” (${quiz.questions.length} pytań).`);
        startSession({ mode: 'CUSTOM', title: quiz.title, categoryId: quiz.categoryId, questions: quiz.questions });
      } catch (err) {
        state.aiError = formatAiError(err);
      } finally {
        state.aiBusy = false;
        render();
      }
    };

    const saveManual = () => {
      const valid = b.draftQuestions.filter(
        (q) => q.questionText.trim() && q.optionA.trim() && q.optionB.trim() && q.optionC.trim()
      );
      if (!b.title.trim()) {
        showToast('Wpisz nazwę własnego testu.', true);
        return;
      }
      if (!valid.length) {
        showToast('Dodaj przynajmniej jedno kompletne pytanie z odpowiedziami A, B i C.', true);
        return;
      }
      const quiz = store.saveCustomQuiz({
        title: b.title.trim(),
        description: b.description.trim(),
        categoryId: b.categoryId,
        source: 'USER',
        questions: valid
      });
      showToast('Zapisano własny test lokalnie.');
      startSession({ mode: 'CUSTOM', title: quiz.title, categoryId: quiz.categoryId, questions: quiz.questions });
    };

    return h(
      'section',
      { className: 'reader-shell' },
      h(
        'div',
        { className: 'reader-nav' },
        h('button', { type: 'button', className: 'btn btn-ghost btn-sm', onClick: exitToHub }, svgIcon(ICONS.back), 'Wróć'),
        h('h2', { style: { fontSize: '24px' } }, 'Kreator własnego testu')
      ),
      h(
        'div',
        { className: 'ai-panel', style: { marginBottom: '18px' } },
        h('strong', null, 'Wygeneruj cały quiz przez AI'),
        h(
          'p',
          { style: { fontSize: '13px', color: 'var(--ink-muted)' } },
          activeProfile
            ? `Aktywny silnik: ${activeProfile.name} (${activeProfile.modelId})`
            : 'Wymaga dodania własnego klucza API.'
        ),
        h(
          'div',
          { className: 'toolbar', style: { marginBottom: 0 } },
          h('input', {
            type: 'text',
            className: 'input',
            style: { flex: 1 },
            placeholder: 'Np. Czas pracy i nadgodziny — pułapki',
            value: b.aiTopic,
            onInput: (e) => { b.aiTopic = e.target.value; }
          }),
          h(
            'select',
            {
              className: 'select',
              style: { width: '115px' },
              onChange: (e) => { b.aiCount = Number(e.target.value); }
            },
            ...[3, 5, 8, 10].map((n) => h('option', { value: n, selected: b.aiCount === n }, `${n} pytań`))
          ),
          h(
            'button',
            { type: 'button', className: 'btn btn-secondary', disabled: state.aiBusy, onClick: generateWithAi },
            state.aiBusy ? h('span', { className: 'spinner sm' }) : svgIcon(ICONS.assistant),
            state.aiBusy ? 'Tworzę…' : activeProfile ? 'Generuj quiz AI' : 'Dodaj klucz API'
          )
        ),
        state.aiError ? h('div', { className: 'error-banner' }, state.aiError) : null
      ),
      h(
        'div',
        { className: 'card form-stack' },
        h(
          'div',
          { className: 'form-row' },
          h('div', { className: 'field' }, h('label', null, 'Nazwa testu *'), h('input', { type: 'text', className: 'input', value: b.title, onInput: (e) => { b.title = e.target.value; } })),
          h(
            'div',
            { className: 'field' },
            h('label', null, 'Dział tematyczny'),
            h(
              'select',
              { className: 'select', onChange: (e) => { b.categoryId = Number(e.target.value); } },
              ...CATEGORIES.map((c) => h('option', { value: c.id, selected: b.categoryId === c.id }, `${c.id}. ${c.name}`))
            )
          )
        ),
        h('div', { className: 'field' }, h('label', null, 'Krótki opis'), h('input', { type: 'text', className: 'input', value: b.description, onInput: (e) => { b.description = e.target.value; } })),
        ...b.draftQuestions.map((dq, idx) =>
          h(
            'div',
            {
              style: {
                padding: '14px',
                borderRadius: 'var(--radius-md)',
                border: '1px solid var(--outline)',
                background: 'var(--bg)'
              },
              className: 'form-stack'
            },
            h(
              'div',
              { style: { display: 'flex', justifyContent: 'space-between', alignItems: 'center' } },
              h('strong', null, `Pytanie ${idx + 1}`),
              b.draftQuestions.length > 1
                ? h(
                    'button',
                    {
                      type: 'button',
                      className: 'btn btn-ghost btn-sm',
                      style: { color: 'var(--error)' },
                      onClick: () => {
                        b.draftQuestions.splice(idx, 1);
                        render();
                      }
                    },
                    'Usuń'
                  )
                : null
            ),
            h('input', {
              type: 'text',
              className: 'input',
              placeholder: 'Treść pytania…',
              value: dq.questionText,
              onInput: (e) => { dq.questionText = e.target.value; }
            }),
            h('input', { type: 'text', className: 'input', placeholder: 'Odpowiedź A', value: dq.optionA, onInput: (e) => { dq.optionA = e.target.value; } }),
            h('input', { type: 'text', className: 'input', placeholder: 'Odpowiedź B', value: dq.optionB, onInput: (e) => { dq.optionB = e.target.value; } }),
            h('input', { type: 'text', className: 'input', placeholder: 'Odpowiedź C', value: dq.optionC, onInput: (e) => { dq.optionC = e.target.value; } }),
            h(
              'div',
              { style: { display: 'flex', gap: '8px', alignItems: 'center' } },
              h('span', { style: { fontSize: '12.5px', color: 'var(--ink-muted)', fontWeight: '600' } }, 'Poprawna:'),
              ...['A', 'B', 'C'].map((letter, optIdx) =>
                h(
                  'button',
                  {
                    type: 'button',
                    className: `chip${dq.correctIndex === optIdx ? ' active' : ''}`,
                    style: { minHeight: '34px' },
                    onClick: () => {
                      dq.correctIndex = optIdx;
                      render();
                    }
                  },
                  letter
                )
              )
            )
          )
        ),
        h(
          'div',
          { style: { display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '10px' } },
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-outline',
              onClick: () => {
                b.draftQuestions.push({ questionText: '', optionA: '', optionB: '', optionC: '', correctIndex: 0 });
                render();
              }
            },
            '+ Dodaj kolejne pytanie'
          ),
          h('button', { type: 'button', className: 'btn btn-primary', onClick: saveManual }, 'Zapisz i rozwiąż')
        )
      )
    );
  }

  return {
    getElement() {
      render();
      return container;
    },
    refresh() {
      if (state.mode === 'hub') render();
    },
    startCategoryQuiz(categoryId) {
      startSession({
        mode: 'CATEGORY',
        title: `${categoryId}. ${categoryById(categoryId).name}`,
        categoryId,
        questions: store.getRandomQuestions(15, categoryId)
      });
    },
    startMiniQuiz(article) {
      const related = article.relatedQuestionIds?.length
        ? store.getQuestionsByIds(article.relatedQuestionIds)
        : store.getRandomQuestions(5, article.categoryId);
      startSession({
        mode: 'ARTICLE_MINI',
        title: `Mini-quiz: ${article.title}`,
        categoryId: article.categoryId,
        questions: related
      });
    },
    startCustomQuizById(quizId) {
      const qz = store.getCustomQuizById(quizId);
      if (qz) {
        startSession({
          mode: 'CUSTOM',
          title: qz.title,
          categoryId: qz.categoryId,
          questions: qz.questions
        });
      }
    }
  };
}
