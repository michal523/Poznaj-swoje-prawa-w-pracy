import { AtlasStore } from './storage.js';
import { clear, h, svgIcon, ICONS } from './dom.js';
import { createCourseView } from './views/courseView.js';
import { createAtlasView } from './views/atlasView.js';
import { createQuizView } from './views/quizView.js';
import { createFlashcardView } from './views/flashcardView.js';
import { createAssistantView } from './views/assistantView.js';
import { openSettingsModal } from './views/settingsModal.js';
import { openByokGuideModal } from './views/quotaUi.js';
import { fetchPublicQuota } from './aiClient.js';

const TABS = [
  { id: 'course', label: 'Kurs', icon: ICONS.course },
  { id: 'atlas', label: 'Atlas', icon: ICONS.atlas },
  { id: 'quizzes', label: 'Quizy', icon: ICONS.quizzes },
  { id: 'flashcards', label: 'Fiszki', icon: ICONS.flashcards },
  { id: 'assistant', label: 'Asystent AI', icon: ICONS.assistant }
];

async function fetchJsonWithFallback(urls) {
  for (const url of urls) {
    try {
      const res = await fetch(url);
      if (res.ok) return await res.json();
    } catch { /* try next fallback */ }
  }
  throw new Error(`Nie udało się załadować danych z: ${urls.join(' lub ')}`);
}

async function resolveFirstExistingImage(urls) {
  for (const url of urls) {
    try {
      const res = await fetch(url, { method: 'HEAD' });
      if (res.ok) return url;
    } catch { /* ignore */ }
  }
  return null;
}

async function bootstrap() {
  const store = new AtlasStore();
  store.applyTheme();

  if (window.matchMedia) {
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    mq.addEventListener?.('change', () => {
      if (store.theme === 'system') {
        store.applyTheme();
        refreshCurrentView();
      }
    });
  }

  const mainEl = document.getElementById('main-content');
  const desktopNavEl = document.getElementById('desktop-nav');
  const mobileNavEl = document.getElementById('mobile-nav');
  const sidebarProgressEl = document.getElementById('sidebar-progress');
  const sidebarModelBtn = document.getElementById('sidebar-model-btn');
  const sidebarModelLabel = document.getElementById('sidebar-model-label');
  const themeToggleBtn = document.getElementById('theme-toggle-btn');
  const dataSettingsBtn = document.getElementById('data-settings-btn');
  const brandMark = document.getElementById('brand-mark');

  let activeTab = 'course';
  let views = {};

  function showSettings() {
    openSettingsModal({
      store,
      onClose: () => {
        updateSidebarChrome();
        refreshCurrentView();
      }
    });
  }

  function showByokGuide({ reason = 'INFO', quota = null } = {}) {
    openByokGuideModal({
      store,
      quota,
      reason,
      onClose: () => {
        updateSidebarChrome();
        refreshCurrentView();
      },
      onUseOffline: () => {
        switchTab('course');
      }
    });
  }

  function updateSidebarChrome() {
    const stats = store.getStats();
    const pct = stats.totalOfficial ? Math.round((stats.mastered / stats.totalOfficial) * 100) : 0;

    if (sidebarProgressEl) {
      clear(sidebarProgressEl);
      sidebarProgressEl.appendChild(
        h(
          'div',
          { className: 'progress-row' },
          h('span', null, 'Opanowane pytania'),
          h('strong', null, `${stats.mastered}/${stats.totalOfficial} (${pct}%)`)
        )
      );
      sidebarProgressEl.appendChild(
        h('div', { className: 'progress-track' }, h('div', { className: 'progress-fill', style: { width: `${pct}%` } }))
      );
    }

    const effectiveProfile = store.getEffectiveAiProfile();
    if (sidebarModelLabel) sidebarModelLabel.textContent = store.getActiveModelLabel();
    const dot = sidebarModelBtn?.querySelector('.model-dot');
    if (dot) dot.classList.toggle('ready', Boolean(effectiveProfile));

    if (desktopNavEl) {
      clear(desktopNavEl);
      for (const tab of TABS) {
        const badge =
          tab.id === 'quizzes' && stats.review > 0
            ? h('span', { className: 'nav-badge' }, String(stats.review))
            : null;
        desktopNavEl.appendChild(
          h(
            'button',
            {
              type: 'button',
              className: `nav-item${activeTab === tab.id ? ' active' : ''}`,
              dataset: { tab: tab.id },
              onClick: () => switchTab(tab.id)
            },
            svgIcon(tab.icon),
            h('span', null, tab.label),
            badge
          )
        );
      }
    }

    if (mobileNavEl) {
      clear(mobileNavEl);
      for (const tab of TABS) {
        mobileNavEl.appendChild(
          h(
            'button',
            {
              type: 'button',
              className: `mobile-nav-item${activeTab === tab.id ? ' active' : ''}`,
              onClick: () => switchTab(tab.id)
            },
            svgIcon(tab.icon),
            h('span', null, tab.label)
          )
        );
      }
    }
  }

  function refreshCurrentView() {
    if (views[activeTab]?.refresh) views[activeTab].refresh();
  }

  function switchTab(tabId, skipHash = false) {
    if (!TABS.some((t) => t.id === tabId)) tabId = 'course';
    activeTab = tabId;
    if (!skipHash && window.location.hash !== `#${tabId}`) {
      history.replaceState(null, '', `#${tabId}`);
    }
    updateSidebarChrome();
    if (views[tabId]) {
      clear(mainEl);
      mainEl.appendChild(views[tabId].getElement());
      window.scrollTo({ top: 0, behavior: 'instant' });
    }
  }

  sidebarModelBtn?.addEventListener('click', showSettings);
  dataSettingsBtn?.addEventListener('click', showSettings);
  themeToggleBtn?.addEventListener('click', () => {
    const next = store.isDarkMode() ? 'light' : 'dark';
    store.setTheme(next);
    refreshCurrentView();
  });

  document.addEventListener('keydown', (e) => {
    if (document.getElementById('modal-root')?.hidden === false) return;
    if (activeTab === 'flashcards') views.flashcards?.handleKeydown(e);
  });

  window.addEventListener('hashchange', () => {
    const id = window.location.hash.replace('#', '');
    if (TABS.some((t) => t.id === id) && id !== activeTab) switchTab(id, true);
  });

  try {
    const [questions, articles, lessons, heroUrl, symbolUrl] = await Promise.all([
      fetchJsonWithFallback(['./data/questions_bank.json', '../app/src/main/assets/questions_bank.json']),
      fetchJsonWithFallback(['./data/articles_seed.json', '../app/src/main/assets/articles_seed.json']),
      fetchJsonWithFallback(['./data/lessons_seed.json', '../app/src/main/assets/lessons_seed.json']),
      resolveFirstExistingImage(['./assets/hero.jpg', '../app/src/main/res/drawable/img_atlas_hero_1796892867868.jpg']),
      resolveFirstExistingImage(['./assets/symbol.jpg', '../app/src/main/res/drawable/ic_atlas_symbol_1796892828502.jpg'])
    ]);

    if (symbolUrl && brandMark) {
      clear(brandMark);
      brandMark.appendChild(h('img', { src: symbolUrl, alt: 'Logo Atlas Prawa Pracy' }));
    }

    store.setSeedData(questions, articles, lessons);

    const quizView = createQuizView({ store, onOpenSettings: showSettings, onOpenByokGuide: showByokGuide });
    const courseView = createCourseView({
      store,
      onStartLessonQuiz: (lesson) => {
        switchTab('quizzes');
        quizView.startLessonQuiz(lesson);
      }
    });
    const assistantView = createAssistantView({
      store,
      onOpenSettings: showSettings,
      onOpenByokGuide: showByokGuide,
      onOpenLesson: (lessonId) => {
        switchTab('course');
        courseView.openLesson(lessonId);
      },
      onOpenArticle: (articleId) => {
        switchTab('atlas');
        views.atlas.openDetail(articleId);
      },
      onStartQuiz: (quizId) => {
        switchTab('quizzes');
        quizView.startCustomQuizById(quizId);
      }
    });
    const atlasView = createAtlasView({
      store,
      heroImageUrl: heroUrl,
      onStartCategoryQuiz: (catId) => {
        switchTab('quizzes');
        quizView.startCategoryQuiz(catId);
      },
      onStartMiniQuiz: (article) => {
        switchTab('quizzes');
        quizView.startMiniQuiz(article);
      },
      onAskAi: (prompt) => {
        switchTab('assistant');
        assistantView.ask(prompt);
      },
      onOpenSettings: showSettings
    });
    const flashcardView = createFlashcardView({ store, onOpenSettings: showSettings, onOpenByokGuide: showByokGuide });

    views = {
      course: courseView,
      atlas: atlasView,
      quizzes: quizView,
      flashcards: flashcardView,
      assistant: assistantView
    };

    store.subscribe(() => {
      updateSidebarChrome();
    });

    const initialHash = window.location.hash.replace('#', '');
    switchTab(TABS.some((t) => t.id === initialHash) ? initialHash : 'course', true);

    // Bezpieczny odczyt aktualnego limitu bez zużywania zapytania (tylko gdy proxy URL jest ustawiony).
    if (store.isPublicFreeConfigured()) {
      fetchPublicQuota({
        proxyUrl: store.getEffectiveProxyUrl(),
        deviceId: store.getDeviceId()
      })
        .then((q) => {
          if (q) {
            store.updateQuotaState(q);
            refreshCurrentView();
          }
        })
        .catch(() => { /* cicha obsługa w trybie offline */ });
    }
  } catch (err) {
    clear(mainEl);
    mainEl.appendChild(
      h(
        'div',
        { className: 'empty-state', style: { maxWidth: '580px', margin: '48px auto' } },
        h('h2', { style: { marginBottom: '10px', color: 'var(--ink)' } }, 'Nie udało się załadować bazy pytań'),
        h('p', null, err.message),
        h(
          'p',
          { style: { marginTop: '10px', fontSize: '13px' } },
          'Jeśli otwierasz stronę lokalnie z dysku (file://), przeglądarka blokuje odczyt plików JSON. Opublikuj ją przez GitHub Pages albo uruchom lokalny serwer (np. python3 -m http.server).'
        )
      )
    );
  }
}

bootstrap();
