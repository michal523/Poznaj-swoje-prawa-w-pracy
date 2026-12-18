import { CATEGORIES, categoryById, pastelForCategory } from '../catalog.js';
import { generateArticleDraft, formatAiError } from '../aiClient.js';
import { clear, h, svgIcon, ICONS, showToast } from '../dom.js';

export function createAtlasView({ store, heroImageUrl, onStartCategoryQuiz, onStartMiniQuiz, onAskAi, onOpenSettings }) {
  let state = {
    mode: 'list', // 'list' | 'detail' | 'editor'
    search: '',
    selectedCategoryId: null,
    bookmarkedOnly: false,
    activeArticleId: null,
    editor: null,
    aiBusy: false,
    aiError: null
  };

  function openList() {
    state.mode = 'list';
    state.activeArticleId = null;
    state.editor = null;
    render();
  }

  function openDetail(articleId) {
    state.mode = 'detail';
    state.activeArticleId = articleId;
    render();
    window.scrollTo({ top: 0, behavior: 'instant' });
  }

  function openEditor(article = null, defaultCatId = null) {
    state.mode = 'editor';
    state.aiError = null;
    state.aiBusy = false;
    state.editor = article
      ? {
          id: article.id,
          title: article.title,
          subtitle: article.subtitle,
          categoryId: article.categoryId,
          legalBasis: article.legalBasis,
          takeawaysText: (article.takeaways || []).join('\n'),
          content: article.content,
          source: article.source,
          aiTopic: ''
        }
      : {
          id: null,
          title: '',
          subtitle: '',
          categoryId: defaultCatId || state.selectedCategoryId || 2,
          legalBasis: '',
          takeawaysText: '',
          content: '',
          source: 'USER',
          aiTopic: ''
        };
    render();
    window.scrollTo({ top: 0, behavior: 'instant' });
  }

  let container = h('div');

  function render() {
    clear(container);
    if (state.mode === 'detail') {
      container.appendChild(renderDetail());
    } else if (state.mode === 'editor') {
      container.appendChild(renderEditor());
    } else {
      container.appendChild(renderList());
    }
  }

  function renderList() {
    const isDark = store.isDarkMode();
    const stats = store.getStats();
    const q = state.search.trim().toLowerCase();
    const articles = store.getAllArticles().filter((art) => {
      const catOk = !state.selectedCategoryId || art.categoryId === state.selectedCategoryId;
      const bmOk = !state.bookmarkedOnly || art.isBookmarked;
      const qOk =
        !q ||
        art.title.toLowerCase().includes(q) ||
        art.subtitle.toLowerCase().includes(q) ||
        art.legalBasis.toLowerCase().includes(q) ||
        art.content.toLowerCase().includes(q);
      return catOk && bmOk && qOk;
    });

    const matchingQuestions =
      q.length >= 2
        ? store
            .getAllQuestions()
            .filter(
              (item) =>
                (!state.selectedCategoryId || item.categoryId === state.selectedCategoryId) &&
                (item.questionText.toLowerCase().includes(q) ||
                  item.optionA.toLowerCase().includes(q) ||
                  item.optionB.toLowerCase().includes(q) ||
                  item.optionC.toLowerCase().includes(q))
            )
            .slice(0, 20)
        : [];

    const searchInput = h('input', {
      type: 'search',
      className: 'search-input',
      placeholder: 'Szukaj artykułów, pojęć lub pytań z bazy 407…',
      value: state.search,
      'aria-label': 'Szukaj w Atlasie',
      onInput: (e) => {
        state.search = e.target.value;
        const pos = e.target.selectionStart;
        render();
        const nextInput = container.querySelector('.search-input');
        if (nextInput) {
          nextInput.focus();
          try { nextInput.setSelectionRange(pos, pos); } catch { /* ignore */ }
        }
      }
    });

    const hero = h(
      'section',
      { className: 'hero-banner' },
      h(
        'div',
        { className: 'hero-content' },
        h('p', { className: 'eyebrow' }, 'PORADNIK KONKURSOWY PIP'),
        h('h2', { className: 'hero-title' }, 'Atlas Prawa Pracy'),
        h(
          'p',
          { className: 'hero-copy' },
          'Kompendium dla konkursu „Poznaj swoje prawa w pracy” — 16 działów, 407 oficjalnych pytań, fiszki 3D i Asystent AI działający wyłącznie z Twoim kluczem API.'
        ),
        h(
          'div',
          { className: 'hero-cta-row' },
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-primary',
              onClick: () => openEditor(null, state.selectedCategoryId)
            },
            svgIcon(ICONS.plus),
            'Dodaj artykuł'
          ),
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-outline',
              onClick: () => onStartCategoryQuiz(state.selectedCategoryId || 2)
            },
            state.selectedCategoryId ? `Quiz: ${categoryById(state.selectedCategoryId).shortName}` : 'Szybki quiz'
          )
        )
      ),
      heroImageUrl
        ? h(
            'div',
            { className: 'hero-art' },
            h('img', { src: heroImageUrl, alt: 'Ilustracja przewodnika Atlas Prawa Pracy' })
          )
        : null
    );

    const statsGrid = h(
      'section',
      { className: 'stats-grid', 'aria-label': 'Statystyki nauki' },
      h('div', { className: 'stat-card' }, h('div', { className: 'stat-label' }, 'Baza pytań'), h('div', { className: 'stat-value' }, stats.totalOfficial)),
      h('div', { className: 'stat-card' }, h('div', { className: 'stat-label' }, 'Opanowane'), h('div', { className: 'stat-value accent-green' }, stats.mastered)),
      h('div', { className: 'stat-card' }, h('div', { className: 'stat-label' }, 'Do powtórki'), h('div', { className: 'stat-value accent-red' }, stats.review)),
      h('div', { className: 'stat-card' }, h('div', { className: 'stat-label' }, 'Artykuły'), h('div', { className: 'stat-value accent-brass' }, store.getAllArticles().length))
    );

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
                  render();
                }
              },
              '×'
            )
          : null
      ),
      h(
        'button',
        {
          type: 'button',
          className: `chip${state.bookmarkedOnly ? ' active' : ''}`,
          onClick: () => {
            state.bookmarkedOnly = !state.bookmarkedOnly;
            render();
          }
        },
        '★ Zakładki'
      )
    );

    const chips = h(
      'div',
      { className: 'chip-scroll', role: 'group', 'aria-label': 'Filtr działów' },
      h(
        'button',
        {
          type: 'button',
          className: `chip${!state.selectedCategoryId ? ' active' : ''}`,
          onClick: () => {
            state.selectedCategoryId = null;
            render();
          }
        },
        'Wszystkie (16)'
      ),
      ...CATEGORIES.map((cat) => {
        const pastel = pastelForCategory(cat.id, isDark);
        const active = state.selectedCategoryId === cat.id;
        return h(
          'button',
          {
            type: 'button',
            className: `chip${active ? ' active' : ''}`,
            style: active
              ? null
              : { background: pastel.bg, color: pastel.fg, borderColor: pastel.border },
            onClick: () => {
              state.selectedCategoryId = active ? null : cat.id;
              render();
            }
          },
          `${cat.id}. ${cat.shortName}`
        );
      })
    );

    const articleCards = articles.length
      ? h(
          'div',
          { className: 'article-grid' },
          ...articles.map((art) => {
            const cat = categoryById(art.categoryId);
            const pastel = pastelForCategory(art.categoryId, isDark);
            return h(
              'article',
              {
                className: 'article-card card-interactive',
                onClick: () => openDetail(art.id)
              },
              h(
                'div',
                { className: 'article-card-top' },
                h(
                  'div',
                  { style: { display: 'flex', flexWrap: 'wrap', gap: '6px' } },
                  h(
                    'span',
                    {
                      className: 'badge',
                      style: { background: pastel.bg, color: pastel.fg, border: `1px solid ${pastel.border}` }
                    },
                    cat.shortName
                  ),
                  art.source === 'AI' ? h('span', { className: 'badge badge-ai' }, 'AI') : null,
                  art.source === 'USER' ? h('span', { className: 'badge badge-user' }, 'Własny') : null
                ),
                h(
                  'button',
                  {
                    type: 'button',
                    className: `bookmark-btn${art.isBookmarked ? ' active' : ''}`,
                    'aria-label': art.isBookmarked ? 'Usuń z zakładek' : 'Dodaj do zakładek',
                    onClick: (e) => {
                      e.stopPropagation();
                      store.toggleBookmark(art.id);
                      render();
                    }
                  },
                  art.isBookmarked ? '★' : '☆'
                )
              ),
              h('h3', null, art.title),
              h('p', { className: 'sub' }, art.subtitle),
              h(
                'div',
                { className: 'article-card-meta' },
                h('span', null, art.legalBasis || cat.legalScope),
                h('span', null, `${art.readingMinutes || 4} min`)
              )
            );
          })
        )
      : h(
          'div',
          { className: 'empty-state' },
          h('p', null, 'Nie znaleziono artykułów pasujących do wybranych filtrów.'),
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-primary btn-sm',
              style: { marginTop: '12px' },
              onClick: () => openEditor(null, state.selectedCategoryId)
            },
            'Napisz własny artykuł'
          )
        );

    const searchQsSection = matchingQuestions.length
      ? h(
          'section',
          null,
          h(
            'div',
            { className: 'section-heading' },
            h('h3', null, `Dopasowane pytania z bazy (${matchingQuestions.length}${matchingQuestions.length === 20 ? '+' : ''})`)
          ),
          h(
            'div',
            { className: 'search-q-list' },
            ...matchingQuestions.map((item) => {
              const cat = categoryById(item.categoryId);
              const letters = ['A', 'B', 'C'];
              const correctText = item.correctIndex === 0 ? item.optionA : item.correctIndex === 1 ? item.optionB : item.optionC;
              return h(
                'div',
                { className: 'search-q-card' },
                h(
                  'div',
                  { style: { fontSize: '12px', color: 'var(--ink-muted)', marginBottom: '4px' } },
                  `${cat.id}. ${cat.name} • Pytanie #${item.id}`
                ),
                h('strong', null, item.questionText),
                h('div', { className: 'search-q-answer' }, `Poprawna odpowiedź ${letters[item.correctIndex]}: ${correctText}`)
              );
            })
          )
        )
      : null;

    return h('div', null, hero, statsGrid, toolbar, chips, articleCards, searchQsSection);
  }

  function renderDetail() {
    const art = store.getArticleById(state.activeArticleId);
    if (!art) {
      return h('div', { className: 'empty-state' }, 'Nie znaleziono artykułu.', h('br'), h('button', { type: 'button', className: 'btn btn-primary btn-sm', onClick: openList }, 'Wróć do Atlasu'));
    }
    const isDark = store.isDarkMode();
    const cat = categoryById(art.categoryId);
    const pastel = pastelForCategory(art.categoryId, isDark);
    const isCustom = art.source !== 'BUILTIN';

    const paragraphs = art.content
      .split(/\n{2,}/)
      .map((p) => p.trim())
      .filter(Boolean);

    return h(
      'article',
      { className: 'reader-shell' },
      h(
        'div',
        { className: 'reader-nav' },
        h(
          'button',
          { type: 'button', className: 'btn btn-ghost btn-sm', onClick: openList },
          svgIcon(ICONS.back),
          'Wróć do Atlasu'
        ),
        h(
          'div',
          { style: { display: 'flex', gap: '8px', flexWrap: 'wrap' } },
          h(
            'button',
            {
              type: 'button',
              className: `btn btn-sm ${art.isBookmarked ? 'btn-secondary' : 'btn-outline'}`,
              onClick: () => {
                store.toggleBookmark(art.id);
                render();
              }
            },
            art.isBookmarked ? '★ Zapisano' : '☆ Zakładka'
          ),
          isCustom
            ? h(
                'button',
                {
                  type: 'button',
                  className: 'btn btn-sm btn-outline',
                  onClick: () => openEditor(art)
                },
                svgIcon(ICONS.edit),
                'Edytuj'
              )
            : null,
          isCustom
            ? h(
                'button',
                {
                  type: 'button',
                  className: 'btn btn-sm btn-danger',
                  onClick: () => {
                    if (confirm('Usunąć ten własny artykuł?')) {
                      store.deleteUserArticle(art.id);
                      showToast('Usunięto artykuł.');
                      openList();
                    }
                  }
                },
                svgIcon(ICONS.trash),
                'Usuń'
              )
            : null
        )
      ),
      h(
        'div',
        { style: { display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' } },
        h('span', { className: 'badge', style: { background: pastel.bg, color: pastel.fg, border: `1px solid ${pastel.border}` } }, `${cat.id}. ${cat.name}`),
        h('span', { style: { fontSize: '12.5px', color: 'var(--ink-muted)' } }, `${art.readingMinutes || 4} min czytania`)
      ),
      h('h2', { className: 'reader-title' }, art.title),
      h('p', { className: 'reader-subtitle' }, art.subtitle),
      h('div', { className: 'legal-box' }, `Podstawa prawna: ${art.legalBasis || cat.legalScope}`),
      art.takeaways?.length
        ? h(
            'div',
            { className: 'takeaways-card' },
            h('h3', null, 'W pigułce na konkurs'),
            h('ul', null, ...art.takeaways.map((t) => h('li', null, t)))
          )
        : null,
      h('div', { className: 'article-body' }, ...paragraphs.map((p) => h('p', null, p))),
      h(
        'div',
        { className: 'card', style: { display: 'flex', flexWrap: 'wrap', gap: '12px', justifyContent: 'space-between', alignItems: 'center' } },
        h(
          'div',
          null,
          h('strong', null, 'Sprawdź się z tego tematu'),
          h('p', { style: { fontSize: '13px', color: 'var(--ink-muted)' } }, 'Rozwiąż powiązane pytania konkursowe lub dopytaj Asystenta AI.')
        ),
        h(
          'div',
          { style: { display: 'flex', gap: '10px', flexWrap: 'wrap' } },
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-primary',
              onClick: () => onStartMiniQuiz(art)
            },
            'Mini-quiz z artykułu'
          ),
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-tonal',
              onClick: () => onAskAi(`Wyjaśnij przystępnie na konkurs temat „${art.title}” (${art.legalBasis}) i podaj 2 typowe pułapki egzaminacyjne.`)
            },
            svgIcon(ICONS.assistant),
            'Zapytaj AI'
          )
        )
      )
    );
  }

  function renderEditor() {
    const ed = state.editor;
    const isEditing = Boolean(ed.id);
    const activeProfile = store.getActiveAiProfile();

    const saveArticle = () => {
      if (!ed.title.trim() || !ed.content.trim()) {
        showToast('Uzupełnij tytuł oraz treść artykułu.', true);
        return;
      }
      const words = ed.content.trim().split(/\s+/).length;
      const saved = store.saveArticle({
        id: ed.id,
        categoryId: Number(ed.categoryId),
        title: ed.title.trim(),
        subtitle: ed.subtitle.trim() || categoryById(ed.categoryId).name,
        legalBasis: ed.legalBasis.trim() || categoryById(ed.categoryId).legalScope,
        readingMinutes: Math.max(2, Math.min(12, Math.round(words / 140))),
        takeaways: ed.takeawaysText
          .split('\n')
          .map((s) => s.replace(/^[•\-*]\s*/, '').trim())
          .filter(Boolean),
        content: ed.content.trim(),
        source: ed.source || 'USER'
      });
      showToast('Zapisano artykuł lokalnie w przeglądarce.');
      openDetail(saved.id);
    };

    const runAiDraft = async () => {
      const topic = (ed.aiTopic || ed.title).trim();
      if (!topic) {
        state.aiError = 'Wpisz temat artykułu dla generatora AI.';
        render();
        return;
      }
      if (!activeProfile) {
        onOpenSettings();
        return;
      }
      state.aiBusy = true;
      state.aiError = null;
      render();
      try {
        const draft = await generateArticleDraft({
          profile: activeProfile,
          topic,
          categoryName: categoryById(ed.categoryId).name
        });
        ed.title = draft.title;
        ed.subtitle = draft.subtitle;
        ed.legalBasis = draft.legalBasis;
        ed.takeawaysText = draft.takeaways.join('\n');
        ed.content = draft.content;
        ed.source = 'AI';
        showToast('Wygenerowano szkic artykułu — możesz go teraz poprawić i zapisać.');
      } catch (err) {
        state.aiError = formatAiError(err);
      } finally {
        state.aiBusy = false;
        render();
      }
    };

    return h(
      'section',
      { className: 'reader-shell' },
      h(
        'div',
        { className: 'reader-nav' },
        h('button', { type: 'button', className: 'btn btn-ghost btn-sm', onClick: openList }, svgIcon(ICONS.back), 'Anuluj'),
        h('h2', { style: { fontSize: '24px' } }, isEditing ? 'Edytuj artykuł' : 'Nowy artykuł w Atlasie')
      ),
      h(
        'div',
        { className: 'ai-panel', style: { marginBottom: '18px' } },
        h('strong', null, 'Generator szkicu AI'),
        h(
          'p',
          { style: { fontSize: '13px', color: 'var(--ink-muted)' } },
          activeProfile
            ? `Aktywny silnik: ${activeProfile.name} (${activeProfile.modelId})`
            : 'Wymaga własnego klucza API — kliknij przycisk poniżej, aby dodać klucz.'
        ),
        h(
          'div',
          { className: 'toolbar', style: { marginBottom: 0 } },
          h('input', {
            type: 'text',
            className: 'input',
            style: { flex: 1 },
            placeholder: 'Np. Urlop na żądanie i siła wyższa w Kodeksie pracy',
            value: ed.aiTopic,
            onInput: (e) => { ed.aiTopic = e.target.value; }
          }),
          h(
            'button',
            {
              type: 'button',
              className: 'btn btn-secondary',
              disabled: state.aiBusy,
              onClick: runAiDraft
            },
            state.aiBusy ? h('span', { className: 'spinner sm' }) : svgIcon(ICONS.assistant),
            state.aiBusy ? 'Generuję…' : activeProfile ? 'Wygeneruj z AI' : 'Dodaj klucz API'
          )
        ),
        state.aiError ? h('div', { className: 'error-banner' }, state.aiError) : null
      ),
      h(
        'div',
        { className: 'card form-stack' },
        h(
          'div',
          { className: 'field' },
          h('label', null, 'Dział tematyczny'),
          h(
            'select',
            {
              className: 'select',
              onChange: (e) => { ed.categoryId = Number(e.target.value); }
            },
            ...CATEGORIES.map((c) =>
              h('option', { value: c.id, selected: Number(ed.categoryId) === c.id }, `${c.id}. ${c.name}`)
            )
          )
        ),
        h(
          'div',
          { className: 'field' },
          h('label', null, 'Tytuł artykułu *'),
          h('input', {
            type: 'text',
            className: 'input',
            value: ed.title,
            onInput: (e) => { ed.title = e.target.value; }
          })
        ),
        h(
          'div',
          { className: 'form-row' },
          h(
            'div',
            { className: 'field' },
            h('label', null, 'Krótki podtytuł'),
            h('input', {
              type: 'text',
              className: 'input',
              value: ed.subtitle,
              onInput: (e) => { ed.subtitle = e.target.value; }
            })
          ),
          h(
            'div',
            { className: 'field' },
            h('label', null, 'Podstawa prawna'),
            h('input', {
              type: 'text',
              className: 'input',
              placeholder: 'Np. Art. 152–168 KP',
              value: ed.legalBasis,
              onInput: (e) => { ed.legalBasis = e.target.value; }
            })
          )
        ),
        h(
          'div',
          { className: 'field' },
          h('label', null, 'W pigułce (każdy punkt w nowej linii)'),
          h('textarea', {
            className: 'textarea',
            style: { minHeight: '86px' },
            value: ed.takeawaysText,
            onInput: (e) => { ed.takeawaysText = e.target.value; }
          })
        ),
        h(
          'div',
          { className: 'field' },
          h('label', null, 'Treść artykułu *'),
          h('textarea', {
            className: 'textarea',
            style: { minHeight: '220px' },
            value: ed.content,
            onInput: (e) => { ed.content = e.target.value; }
          })
        ),
        h(
          'div',
          { style: { display: 'flex', justifyContent: 'flex-end', gap: '10px' } },
          h('button', { type: 'button', className: 'btn btn-outline', onClick: openList }, 'Anuluj'),
          h('button', { type: 'button', className: 'btn btn-primary', onClick: saveArticle }, 'Zapisz artykuł')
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
      render();
    },
    openDetail
  };
}
