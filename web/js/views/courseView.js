// Course view: 38 comprehensive chapters (34 official PIP + 4 general labor law beyond 407)
// All unlocked immediately with recommended order, module progress bars, and rich 9-block reader.

import { ALL_CATEGORIES, categoryById, pastelForCategory } from '../catalog.js';
import { clear, h, svgIcon, ICONS, showToast } from '../dom.js';

export function createCourseView({ store, onStartLessonQuiz }) {
  let state = {
    filter: 'all', // 'all' | 'official' | 'extended'
    selectedCategoryId: null,
    activeLessonId: null,
    search: ''
  };
  const container = h('div');

  function safeExternalUrl(raw) {
    try {
      const u = new URL(String(raw || ''));
      if (u.protocol === 'https:' || u.protocol === 'http:') return u.href;
    } catch { /* ignore */ }
    return null;
  }

  function render() {
    clear(container);
    if (state.activeLessonId !== null) {
      const lesson = store.getLessonById(state.activeLessonId);
      if (lesson) {
        container.appendChild(renderLessonReader(lesson));
        return;
      }
      state.activeLessonId = null;
    }
    container.appendChild(renderHub());
  }

  function renderHub() {
    const isDark = store.isDarkMode();
    const lessons = store.getLessons();
    const courseStats = store.getCourseStats();
    const quizStats = store.getStats();

    const overallPct = courseStats.totalLessons
      ? Math.round((courseStats.completedAll / courseStats.totalLessons) * 100)
      : 0;

    const header = h(
      'div',
      { className: 'page-header' },
      h(
        'div',
        null,
        h('p', { className: 'eyebrow' }, 'KURS OD PODSTAW • 2026'),
        h('h2', { className: 'page-title' }, 'Lekcje prawa pracy'),
        h(
          'p',
          { className: 'page-subtitle' },
          'Wszystkie 38 rozdziałów otwartych od razu w rekomendowanej kolejności. L1–L34 pokrywają 100% bazy 407 pytań PIP, a L35–L38 obejmują wiedzę ogólną poza bazą.'
        )
      ),
      h(
        'div',
        { className: 'course-progress-pill' },
        h('span', { className: 'eyebrow', style: { marginBottom: 0 } }, 'UKOŃCZONE'),
        h('strong', null, `${courseStats.completedAll}/${courseStats.totalLessons} (${overallPct}%)`)
      )
    );

    const statsStrip = h(
      'section',
      { className: 'stats-grid' },
      h('div', { className: 'stat-card' }, h('div', { className: 'stat-label' }, 'Lekcje PIP (407)'), h('div', { className: 'stat-value' }, `${courseStats.completedOfficial}/${courseStats.totalOfficialLessons}`)),
      h('div', { className: 'stat-card' }, h('div', { className: 'stat-label' }, 'Poza bazą (L35–L38)'), h('div', { className: 'stat-value accent-brass' }, `${courseStats.completedExtended}/${courseStats.totalExtendedLessons}`)),
      h('div', { className: 'stat-card' }, h('div', { className: 'stat-label' }, 'Opanowane pytania'), h('div', { className: 'stat-value accent-green' }, `${quizStats.mastered}/${quizStats.totalOfficial}`)),
      h('div', { className: 'stat-card' }, h('div', { className: 'stat-label' }, 'Do powtórki'), h('div', { className: 'stat-value accent-red' }, String(quizStats.review)))
    );

    const searchInput = h('input', {
      type: 'search',
      className: 'search-input',
      placeholder: 'Szukaj lekcji, artykułu lub pojęcia (np. mobbing, 33 miesiące, urlop, BHP)…',
      value: state.search,
      'aria-label': 'Szukaj w kursie',
      onInput: (e) => {
        state.search = e.target.value;
        renderListSection();
      }
    });

    const toolbar = h(
      'div',
      { className: 'toolbar' },
      h(
        'div',
        { className: 'search-box' },
        searchInput,
        state.search
          ? h(
              'button',
              {
                type: 'button',
                className: 'search-clear',
                'aria-label': 'Wyczyść wyszukiwanie',
                onClick: () => {
                  state.search = '';
                  searchInput.value = '';
                  renderListSection();
                }
              },
              '×'
            )
          : null
      ),
      h(
        'div',
        { className: 'course-filter-pills' },
        ...[
          { id: 'all', label: `Wszystko (${lessons.length})` },
          { id: 'official', label: `Baza PIP 407 (${courseStats.totalOfficialLessons})` },
          { id: 'extended', label: `Wiedza ogólna (${courseStats.totalExtendedLessons})` }
        ].map((f) =>
          h(
            'button',
            {
              type: 'button',
              className: `chip${state.filter === f.id ? ' active' : ''}`,
              onClick: () => {
                state.filter = f.id;
                state.selectedCategoryId = null;
                render();
              }
            },
            f.label
          )
        )
      )
    );

    const modulesSection = h('section', null);
    const searchResultsSection = h('section', null);

    // Track expanded chapters in a Set so users can expand one or more chapters inline.
    if (!state.expandedCategories) state.expandedCategories = new Set();

    const visibleCategories = ALL_CATEGORIES.filter((c) => {
      if (state.filter === 'official') return !c.isExtended;
      if (state.filter === 'extended') return Boolean(c.isExtended);
      return true;
    });

    const buildLessonRow = (l) => {
      const cat = categoryById(l.categoryId);
      const pastel = pastelForCategory(l.categoryId, isDark);
      const lp = store.getLessonProgress(l.id);
      const qCount = l.isExtended ? l.extraQuestions.length : l.questionIds.length;
      const bestPct = lp && lp.totalQuestions > 0 ? Math.round((lp.bestScore / lp.totalQuestions) * 100) : null;

      return h(
        'div',
        {
          className: `lesson-row card-interactive${lp?.completed ? ' completed' : ''}`,
          role: 'button',
          tabIndex: '0',
          onClick: () => {
            state.activeLessonId = l.id;
            render();
            window.scrollTo({ top: 0, behavior: 'instant' });
          },
          onKeydown: (e) => {
            if (e.key === 'Enter' || e.key === ' ') {
              e.preventDefault();
              state.activeLessonId = l.id;
              render();
              window.scrollTo({ top: 0, behavior: 'instant' });
            }
          }
        },
        h(
          'div',
          { className: 'lesson-num', style: { background: pastel.bg, color: pastel.fg, borderColor: pastel.border } },
          lp?.completed ? svgIcon(ICONS.check) : `L${l.id}`
        ),
        h(
          'div',
          { className: 'lesson-row-body' },
          h(
            'div',
            { className: 'lesson-row-badges' },
            h('span', { className: 'badge', style: { background: pastel.bg, color: pastel.fg, border: `1px solid ${pastel.border}` } }, `${cat.id}. ${cat.shortName}`),
            l.isExtended ? h('span', { className: 'badge badge-ai' }, 'Wiedza ogólna • Poza bazą 407') : null,
            l.updateNote ? h('span', { className: 'badge lesson-update-badge' }, 'Akt. 2025/2026') : null
          ),
          h('h4', { className: 'lesson-row-title' }, l.title),
          h('p', { className: 'lesson-row-sub' }, l.subtitle),
          h(
            'div',
            { className: 'lesson-row-meta' },
            h('span', null, `${l.readingMinutes} min czytania`),
            h('span', null, l.isExtended ? `${qCount} pytań sprawdzających` : `${qCount} pytań z bazy PIP`),
            bestPct !== null
              ? h('span', { className: bestPct >= 70 ? 'score-good' : 'score-mid' }, `Najlepszy wynik: ${lp.bestScore}/${lp.totalQuestions} (${bestPct}%)`)
              : h('span', null, lp?.completed ? 'Przeczytana' : 'Otwarta')
          )
        ),
        h('div', { className: 'lesson-row-arrow', 'aria-hidden': 'true' }, '→')
      );
    };

    const renderListSection = () => {
      clear(modulesSection);
      clear(searchResultsSection);
      const needle = state.search.trim().toLowerCase();

      if (needle) {
        const filtered = lessons.filter((l) => {
          if (state.filter === 'official' && l.isExtended) return false;
          if (state.filter === 'extended' && !l.isExtended) return false;
          const haystack = [
            l.title,
            l.subtitle,
            l.legalBasis,
            l.overview,
            ...(l.sections || []).map((s) => `${s.title} ${s.body}`),
            ...(l.exceptions || [])
          ]
            .join(' ')
            .toLowerCase();
          return haystack.includes(needle);
        });

        searchResultsSection.appendChild(
          h(
            'div',
            { className: 'section-heading' },
            h('h3', null, `Wyniki wyszukiwania (${filtered.length})`)
          )
        );
        if (!filtered.length) {
          searchResultsSection.appendChild(
            h('div', { className: 'empty-state' }, 'Brak lekcji pasujących do wyszukiwania.')
          );
          return;
        }
        const listEl = h('div', { className: 'lesson-list' });
        filtered.forEach((l) => listEl.appendChild(buildLessonRow(l)));
        searchResultsSection.appendChild(listEl);
        return;
      }

      const anyExpanded = visibleCategories.some((c) => state.expandedCategories.has(c.id));
      modulesSection.appendChild(
        h(
          'div',
          { className: 'section-heading' },
          h('h3', null, `Moduły tematyczne (${visibleCategories.length})`),
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-ghost btn-sm',
              onClick: () => {
                if (anyExpanded) {
                  state.expandedCategories.clear();
                } else {
                  visibleCategories.forEach((c) => state.expandedCategories.add(c.id));
                }
                renderListSection();
              }
            },
            anyExpanded ? 'Zwiń wszystkie' : 'Rozwiń wszystkie'
          )
        )
      );

      const accordionList = h('div', { className: 'module-accordion-list' });
      for (const cat of visibleCategories) {
        const catLessons = lessons.filter((l) => l.categoryId === cat.id);
        const done = catLessons.filter((l) => store.getLessonProgress(l.id)?.completed).length;
        const totalQ = catLessons.reduce(
          (sum, l) => sum + (l.isExtended ? l.extraQuestions.length : l.questionIds.length),
          0
        );
        const pct = catLessons.length ? Math.round((done / catLessons.length) * 100) : 0;
        const pastel = pastelForCategory(cat.id, isDark);
        const isExpanded = state.expandedCategories.has(cat.id);

        const item = h('div', { className: `module-accordion-item${isExpanded ? ' is-open' : ''}` });
        const headerBtn = h(
          'button',
          {
            type: 'button',
            className: `cat-card module-card${isExpanded ? ' selected' : ''}`,
            'aria-expanded': isExpanded ? 'true' : 'false',
            style: {
              background: pastel.bg,
              color: pastel.fg,
              borderColor: isExpanded ? pastel.accent : pastel.border
            },
            onClick: () => {
              if (state.expandedCategories.has(cat.id)) {
                state.expandedCategories.delete(cat.id);
              } else {
                state.expandedCategories.add(cat.id);
              }
              renderListSection();
            }
          },
          h(
            'div',
            { className: 'module-card-top' },
            h('strong', { style: { fontSize: '15px' } }, `${cat.id}. ${cat.name}`),
            h(
              'div',
              { className: 'module-card-meta-right' },
              cat.isExtended
                ? h('span', { className: 'module-ext-badge' }, 'POZA 407')
                : h('span', { className: 'module-count-pill' }, `${done}/${catLessons.length}`),
              h('span', { className: 'module-chevron', 'aria-hidden': 'true' }, '▾')
            )
          ),
          h(
            'span',
            { style: { fontSize: '12.5px', opacity: 0.85 } },
            `${catLessons.length} ${catLessons.length === 1 ? 'lekcja' : catLessons.length < 5 ? 'lekcje' : 'lekcji'} • ${totalQ} pytań • dotknij, aby ${isExpanded ? 'zwinąć' : 'rozwinąć'}`
          ),
          h(
            'div',
            { className: 'module-progress-track' },
            h('div', { className: 'module-progress-fill', style: { width: `${pct}%`, background: pastel.accent } })
          )
        );
        item.appendChild(headerBtn);

        if (isExpanded) {
          const panel = h('div', { className: 'module-accordion-panel lesson-list' });
          catLessons.forEach((l) => panel.appendChild(buildLessonRow(l)));
          item.appendChild(panel);
        }

        accordionList.appendChild(item);
      }
      modulesSection.appendChild(accordionList);
    };

    renderListSection();
    return h('div', null, header, statsStrip, toolbar, searchResultsSection, modulesSection);
  }

  function renderLessonReader(lesson) {
    const isDark = store.isDarkMode();
    const cat = categoryById(lesson.categoryId);
    const pastel = pastelForCategory(lesson.categoryId, isDark);
    const lp = store.getLessonProgress(lesson.id);
    const lessons = store.getLessons();
    const idx = lessons.findIndex((l) => l.id === lesson.id);
    const prevLesson = idx > 0 ? lessons[idx - 1] : null;
    const nextLesson = idx >= 0 && idx + 1 < lessons.length ? lessons[idx + 1] : null;
    const qCount = lesson.isExtended ? lesson.extraQuestions.length : lesson.questionIds.length;

    const ctaLabel = lesson.isExtended
      ? `Sprawdź zrozumienie (${qCount} pytań • Poza bazą 407)`
      : `Sprawdzian z całej lekcji (${qCount} ${qCount === 1 ? 'pytanie' : qCount < 5 ? 'pytania' : 'pytań'} — baza PIP)`;

    const nav = h(
      'div',
      { className: 'reader-nav' },
      h(
        'button',
        {
          type: 'button',
          className: 'btn btn-ghost btn-sm',
          onClick: () => {
            state.activeLessonId = null;
            render();
            window.scrollTo({ top: 0, behavior: 'instant' });
          }
        },
        svgIcon(ICONS.back),
        'Wróć do kursu'
      ),
      h(
        'div',
        { style: { display: 'flex', gap: '8px', flexWrap: 'wrap' } },
        h(
          'button',
          {
            type: 'button',
            className: `btn btn-sm ${lp?.completed ? 'btn-tonal' : 'btn-outline'}`,
            onClick: () => {
              store.markLessonRead(lesson.id, qCount);
              showToast(`Oznaczono lekcję L${lesson.id} jako ukończoną.`);
              render();
            }
          },
          svgIcon(ICONS.check),
          lp?.completed ? 'Ukończona' : 'Oznacz jako przeczytaną'
        ),
        h(
          'button',
          {
            type: 'button',
            className: 'btn btn-primary btn-sm',
            onClick: () => onStartLessonQuiz(lesson)
          },
          svgIcon(ICONS.quizzes),
          'Sprawdzian'
        )
      )
    );

    const header = h(
      'header',
      { className: 'lesson-hero' },
      h(
        'div',
        { style: { display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'center' } },
        h('span', { className: 'badge', style: { background: pastel.bg, color: pastel.fg, border: `1px solid ${pastel.border}` } }, `L${lesson.id} • ${cat.name}`),
        lesson.isExtended ? h('span', { className: 'badge badge-ai' }, 'Wiedza ogólna • Poza bazą 407') : h('span', { className: 'badge badge-user' }, '100% bazy PIP'),
        h('span', { style: { fontSize: '12.5px', color: 'var(--ink-muted)' } }, `${lesson.readingMinutes} min czytania`)
      ),
      h('h2', { className: 'reader-title' }, lesson.title),
      h('p', { className: 'reader-subtitle' }, lesson.subtitle),
      h('div', { className: 'legal-box' }, lesson.legalBasis)
    );

    const overviewCard = h(
      'section',
      { className: 'lesson-overview-card' },
      h('h3', null, 'W pigułce — o czym jest ta lekcja?'),
      h('p', null, lesson.overview)
    );

    const updateCard = lesson.updateNote
      ? h(
          'section',
          { className: 'lesson-update-box' },
          h('strong', null, 'Zmiany w prawie (2025/2026): '),
          h('span', null, lesson.updateNote)
        )
      : null;

    const numbersSection =
      Array.isArray(lesson.numbers) && lesson.numbers.length
        ? h(
            'section',
            { className: 'lesson-block' },
            h('h3', { className: 'lesson-block-title' }, 'Liczby i terminy, które musisz znać'),
            h(
              'div',
              { className: 'lesson-numbers-grid' },
              ...lesson.numbers.map((n) =>
                h(
                  'div',
                  { className: 'lesson-number-card' },
                  h('div', { className: 'lesson-number-val' }, n.value),
                  h('div', { className: 'lesson-number-lbl' }, n.label)
                )
              )
            )
          )
        : null;

    const sectionsBlock = h(
      'section',
      { className: 'lesson-sections-stack' },
      ...(lesson.sections || []).map((sec) =>
        h(
          'article',
          { className: 'lesson-section-card' },
          h('h3', null, sec.title),
          sec.body ? h('p', null, sec.body) : null,
          Array.isArray(sec.bullets) && sec.bullets.length
            ? h('ul', null, ...sec.bullets.map((b) => h('li', null, b)))
            : null
        )
      )
    );

    const tableBlock =
      lesson.comparisonTable && Array.isArray(lesson.comparisonTable.rows) && lesson.comparisonTable.rows.length
        ? h(
            'section',
            { className: 'lesson-block' },
            h('h3', { className: 'lesson-block-title' }, lesson.comparisonTable.title || 'Tabela porównawcza'),
            h(
              'div',
              { className: 'lesson-table-wrap' },
              h(
                'table',
                { className: 'lesson-table' },
                h(
                  'thead',
                  null,
                  h(
                    'tr',
                    null,
                    ...(lesson.comparisonTable.headers || []).map((hdr) => h('th', null, hdr))
                  )
                ),
                h(
                  'tbody',
                  null,
                  ...lesson.comparisonTable.rows.map((row) =>
                    h('tr', null, ...row.map((cell) => h('td', null, cell)))
                  )
                )
              )
            )
          )
        : null;

    const exceptionsBlock =
      Array.isArray(lesson.exceptions) && lesson.exceptions.length
        ? h(
            'section',
            { className: 'lesson-exceptions-card' },
            h('h3', null, 'Wyjątki i pułapki egzaminacyjne'),
            h('ul', null, ...lesson.exceptions.map((ex) => h('li', null, ex)))
          )
        : null;

    const exampleBlock =
      lesson.example && (lesson.example.scenario || lesson.example.solution)
        ? h(
            'section',
            { className: 'lesson-example-card' },
            h('p', { className: 'eyebrow' }, 'PRZYKŁAD Z PRAKTYKI'),
            h('p', { className: 'lesson-example-scenario' }, lesson.example.scenario || ''),
            h('div', { className: 'lesson-example-solution' }, h('strong', null, 'Rozwiązanie: '), lesson.example.solution || '')
          )
        : null;

    const quizCta = h(
      'section',
      { className: 'lesson-cta-card' },
      h('p', { className: 'eyebrow' }, 'SPRAWDŹ WIEDZĘ'),
      h(
        'h3',
        null,
        lesson.isExtended ? 'Sprawdź zrozumienie tego działu' : 'Sprawdzian ze wszystkiego z tej lekcji'
      ),
      h(
        'p',
        { style: { color: 'var(--ink-muted)', fontSize: '14px' } },
        lesson.isExtended
          ? `Ten quiz (${qCount} pytań) dotyczy wiedzy ogólnej spoza bazy 407 — nie zaburza oficjalnych statystyk konkursowych. Po każdej odpowiedzi zobaczysz pełne wyjaśnienie.`
          : `Zero pominiętych zagadnień: sprawdzian zawiera dokładnie wszystkie ${qCount} ${qCount === 1 ? 'pytanie' : qCount < 5 ? 'pytania' : 'pytań'} z bazy PIP przypisane do tej lekcji — z wyjaśnieniem offline po każdej poprawnej i błędnej odpowiedzi.`
      ),
      lp && lp.totalQuestions > 0
        ? h(
            'p',
            { style: { fontSize: '13px', fontWeight: '600', color: 'var(--tertiary)' } },
            `Twój najlepszy wynik: ${lp.bestScore}/${lp.totalQuestions} (${Math.round((lp.bestScore / lp.totalQuestions) * 100)}%) • prób: ${lp.attempts}`
          )
        : null,
      h(
        'button',
        {
          type: 'button',
          className: 'btn btn-primary',
          onClick: () => onStartLessonQuiz(lesson)
        },
        svgIcon(ICONS.quizzes),
        ctaLabel
      )
    );

    const sourcesBlock =
      Array.isArray(lesson.sources) && lesson.sources.length
        ? h(
            'section',
            { className: 'lesson-sources' },
            h('h4', null, 'Oficjalne źródła i akty prawne'),
            h(
              'ul',
              null,
              ...lesson.sources.map((src) => {
                const href = safeExternalUrl(src.url);
                if (!href) return h('li', null, src.label);
                return h(
                  'li',
                  null,
                  h(
                    'a',
                    { href, target: '_blank', rel: 'noopener noreferrer', className: 'lesson-source-link' },
                    src.label,
                    svgIcon(ICONS.external)
                  )
                );
              })
            )
          )
        : null;

    const lessonNav = h(
      'nav',
      { className: 'lesson-prev-next', 'aria-label': 'Nawigacja między lekcjami' },
      prevLesson
        ? h(
            'button',
            {
              type: 'button',
              className: 'btn btn-outline',
              onClick: () => {
                state.activeLessonId = prevLesson.id;
                render();
                window.scrollTo({ top: 0, behavior: 'instant' });
              }
            },
            `← L${prevLesson.id}: ${prevLesson.title.slice(0, 28)}${prevLesson.title.length > 28 ? '…' : ''}`
          )
        : h('span'),
      nextLesson
        ? h(
            'button',
            {
              type: 'button',
              className: 'btn btn-outline',
              onClick: () => {
                state.activeLessonId = nextLesson.id;
                render();
                window.scrollTo({ top: 0, behavior: 'instant' });
              }
            },
            `L${nextLesson.id}: ${nextLesson.title.slice(0, 28)}${nextLesson.title.length > 28 ? '…' : ''} →`
          )
        : h('span')
    );

    return h(
      'article',
      { className: 'reader-shell' },
      nav,
      header,
      overviewCard,
      updateCard,
      numbersSection,
      sectionsBlock,
      tableBlock,
      exceptionsBlock,
      exampleBlock,
      quizCta,
      sourcesBlock,
      lessonNav
    );
  }

  return {
    getElement() {
      render();
      return container;
    },
    refresh() {
      render();
    },
    openLesson(lessonId) {
      state.activeLessonId = Number(lessonId);
      render();
      window.scrollTo({ top: 0, behavior: 'instant' });
    }
  };
}
