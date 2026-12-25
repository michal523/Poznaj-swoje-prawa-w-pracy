// Client-side localStorage persistence for Atlas Prawa Pracy Web.
// API keys are stored strictly on this device and are NEVER included in JSON backups.

import { uuid } from './dom.js';
import { providerById } from './catalog.js';
import {
  DEFAULT_PROXY_URL,
  DEFAULT_FREE_MODEL_LABEL,
  PUBLIC_FREE_PROVIDER_ID,
  DEFAULT_QUOTA_LIMIT,
  DEFAULT_QUOTA_WINDOW_SEC,
  formatFreeModelName
} from './config.js';

const STORAGE_KEY_DATA = 'atlas_prawa_web_data_v1';
const STORAGE_KEY_AI = 'atlas_prawa_web_ai_profiles_v1';
const STORAGE_KEY_THEME = 'atlas_prawa_web_theme_v1';
const STORAGE_KEY_DEVICE = 'atlas_prawa_web_device_id_v1';
const STORAGE_KEY_QUOTA = 'atlas_prawa_web_quota_v1';
const STORAGE_KEY_PROXY = 'atlas_prawa_web_proxy_url_v1';

const defaultData = () => ({
  progress: {}, // { [questionId]: { timesAnswered, timesCorrect, needsReview, flashcardMastered, lastAnsweredAt, explanation?, legalBasis? } }
  bookmarks: [], // number[]
  customArticles: [], // Article[]
  customQuizzes: [], // { id, title, description, categoryId, source, createdAt, questions: Question[] }[]
  recentSessions: [], // { id, mode, title, categoryId, totalQuestions, correctCount, durationSeconds, completedAt }[]
  lessonProgress: {} // { [lessonId]: { completed, bestScore, totalQuestions, attempts, lastAttemptAt } }
});

const defaultAiState = () => ({
  profiles: [], // { id, name, providerType, modelId, baseUrl, apiKey, createdAt }[]
  activeProfileId: null
});

function safeReadJson(key, fallback) {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return fallback();
    const parsed = JSON.parse(raw);
    return parsed && typeof parsed === 'object' ? { ...fallback(), ...parsed } : fallback();
  } catch {
    return fallback();
  }
}

function safeWriteJson(key, value) {
  try {
    localStorage.setItem(key, JSON.stringify(value));
    return true;
  } catch {
    return false;
  }
}

export class AtlasStore {
  constructor() {
    this.seedQuestions = []; // Official 407 questions
    this.seedArticles = []; // Official 18 articles
    this.seedLessons = []; // 38 comprehensive chapters (34 official + 4 extended)
    this.data = safeReadJson(STORAGE_KEY_DATA, defaultData);
    this.ai = safeReadJson(STORAGE_KEY_AI, defaultAiState);
    this.theme = localStorage.getItem(STORAGE_KEY_THEME) || 'system';
    this.deviceId = this._loadOrCreateDeviceId();
    this.quota = safeReadJson(STORAGE_KEY_QUOTA, () => ({
      limit: DEFAULT_QUOTA_LIMIT,
      remaining: DEFAULT_QUOTA_LIMIT,
      resetAt: 0,
      windowSec: DEFAULT_QUOTA_WINDOW_SEC,
      lastModel: '',
      scope: 'device',
      updatedAt: 0
    }));
    this.customProxyUrl = this._safeReadString(STORAGE_KEY_PROXY);
    this.listeners = new Set();
  }

  _safeReadString(key) {
    try {
      return String(localStorage.getItem(key) || '').trim();
    } catch {
      return '';
    }
  }

  _loadOrCreateDeviceId() {
    try {
      const existing = localStorage.getItem(STORAGE_KEY_DEVICE);
      if (existing && /^[a-zA-Z0-9_-]{8,80}$/.test(existing)) return existing;
      const fresh = `dev-${uuid()}`.slice(0, 48);
      localStorage.setItem(STORAGE_KEY_DEVICE, fresh);
      return fresh;
    } catch {
      return `dev-${Date.now()}`;
    }
  }

  subscribe(fn) {
    this.listeners.add(fn);
    return () => this.listeners.delete(fn);
  }

  notify() {
    for (const fn of this.listeners) fn(this);
  }

  saveData() {
    safeWriteJson(STORAGE_KEY_DATA, this.data);
    this.notify();
  }

  saveAi() {
    safeWriteJson(STORAGE_KEY_AI, this.ai);
    this.notify();
  }

  setSeedData(questions, articles, lessons = []) {
    this.seedQuestions = questions.map((q) => ({
      id: Number(q.id),
      categoryId: Number(q.cat),
      questionText: String(q.q),
      optionA: String(q.a),
      optionB: String(q.b),
      optionC: String(q.c),
      correctIndex: Number(q.ans),
      lessonId: Number(q.lessonId || 0),
      legalBasis: String(q.legalBasis || ''),
      explanation: String(q.explanation || ''),
      tip: String(q.tip || ''),
      updateNote: q.updateNote ? String(q.updateNote) : '',
      isExtended: false,
      source: 'OFFICIAL'
    }));

    this.seedArticles = articles.map((a) => ({
      id: Number(a.id),
      categoryId: Number(a.cat),
      title: String(a.title),
      subtitle: String(a.subtitle || ''),
      legalBasis: String(a.legalBasis || ''),
      readingMinutes: Number(a.readingMinutes || 4),
      takeaways: Array.isArray(a.takeaways) ? a.takeaways.map(String) : [],
      content: String(a.content || ''),
      relatedQuestionIds: Array.isArray(a.relatedQuestionIds) ? a.relatedQuestionIds.map(Number) : [],
      source: 'BUILTIN',
      createdAt: 1700000000000 + Number(a.id)
    }));

    this.seedLessons = (Array.isArray(lessons) ? lessons : []).map((l) => ({
      ...l,
      id: Number(l.id),
      categoryId: Number(l.categoryId),
      order: Number(l.order || l.id),
      isExtended: Boolean(l.isExtended),
      questionIds: Array.isArray(l.questionIds) ? l.questionIds.map(Number) : [],
      extraQuestions: Array.isArray(l.extraQuestions)
        ? l.extraQuestions.map((eq) => ({
            id: Number(eq.id),
            categoryId: Number(eq.cat || 17),
            questionText: String(eq.q),
            optionA: String(eq.a),
            optionB: String(eq.b),
            optionC: String(eq.c),
            correctIndex: Number(eq.ans),
            lessonId: Number(l.id),
            legalBasis: String(eq.legalBasis || ''),
            explanation: String(eq.explanation || ''),
            tip: String(eq.tip || ''),
            updateNote: eq.updateNote ? String(eq.updateNote) : '',
            isExtended: true,
            source: 'EXTENDED'
          }))
        : []
    }));

    this.notify();
  }

  // Theme
  setTheme(mode) {
    this.theme = mode;
    try {
      localStorage.setItem(STORAGE_KEY_THEME, mode);
    } catch { /* ignore */ }
    this.applyTheme();
    this.notify();
  }

  isDarkMode() {
    if (this.theme === 'dark') return true;
    if (this.theme === 'light') return false;
    return typeof window !== 'undefined' &&
      window.matchMedia &&
      window.matchMedia('(prefers-color-scheme: dark)').matches;
  }

  applyTheme() {
    document.documentElement.dataset.theme = this.isDarkMode() ? 'dark' : 'light';
  }

  // Questions & progress
  getAllQuestions() {
    const customQs = this.data.customQuizzes.flatMap((qz) => qz.questions || []);
    return [...this.seedQuestions, ...customQs];
  }

  getQuestionById(id) {
    const strId = String(id);
    return this.getAllQuestions().find((q) => String(q.id) === strId) || null;
  }

  getQuestionsByIds(ids) {
    const wanted = new Set(ids.map(String));
    return this.getAllQuestions().filter((q) => wanted.has(String(q.id)));
  }

  getProgress(questionId) {
    return this.data.progress[String(questionId)] || null;
  }

  getStats() {
    const totalOfficial = this.seedQuestions.length;
    const officialIds = new Set(this.seedQuestions.map((q) => String(q.id)));
    const entries = Object.entries(this.data.progress)
      .filter(([id]) => officialIds.has(String(id)))
      .map(([, p]) => p);
    const answered = entries.filter((p) => (p.timesAnswered || 0) > 0).length;
    const mastered = entries.filter((p) => (p.timesCorrect || 0) > 0 && !p.needsReview).length;
    const review = entries.filter((p) => Boolean(p.needsReview)).length;
    const flashMastered = entries.filter((p) => Boolean(p.flashcardMastered)).length;
    return { totalOfficial, answered, mastered, review, flashMastered };
  }

  getLessons() {
    return this.seedLessons;
  }

  getLessonById(id) {
    return this.seedLessons.find((l) => l.id === Number(id)) || null;
  }

  getLessonQuestions(lesson) {
    if (!lesson) return [];
    if (lesson.isExtended) return lesson.extraQuestions || [];
    const byId = new Map(this.seedQuestions.map((q) => [q.id, q]));
    return lesson.questionIds.map((qid) => byId.get(qid)).filter(Boolean);
  }

  getLessonProgress(lessonId) {
    return this.data.lessonProgress?.[String(lessonId)] || null;
  }

  recordLessonAttempt(lessonId, correctCount, totalQuestions) {
    const key = String(lessonId);
    if (!this.data.lessonProgress) this.data.lessonProgress = {};
    const existing = this.data.lessonProgress[key] || {
      completed: false,
      bestScore: 0,
      totalQuestions,
      attempts: 0,
      lastAttemptAt: 0
    };
    const nextBest = Math.max(existing.bestScore || 0, correctCount);
    const pct = totalQuestions > 0 ? Math.round((nextBest / totalQuestions) * 100) : 0;
    this.data.lessonProgress[key] = {
      completed: existing.completed || pct >= 70 || (totalQuestions > 0 && existing.attempts + 1 >= 1 && correctCount === totalQuestions),
      bestScore: nextBest,
      totalQuestions,
      attempts: (existing.attempts || 0) + 1,
      lastAttemptAt: Date.now()
    };
    this.saveData();
  }

  markLessonRead(lessonId, totalQuestions = 0) {
    const key = String(lessonId);
    if (!this.data.lessonProgress) this.data.lessonProgress = {};
    const existing = this.data.lessonProgress[key] || {
      completed: false,
      bestScore: 0,
      totalQuestions,
      attempts: 0,
      lastAttemptAt: 0
    };
    this.data.lessonProgress[key] = {
      ...existing,
      completed: true,
      lastAttemptAt: Date.now()
    };
    this.saveData();
  }

  getCourseStats() {
    const officialLessons = this.seedLessons.filter((l) => !l.isExtended);
    const extendedLessons = this.seedLessons.filter((l) => l.isExtended);
    const lp = this.data.lessonProgress || {};
    const completedAll = this.seedLessons.filter((l) => lp[String(l.id)]?.completed).length;
    const completedOfficial = officialLessons.filter((l) => lp[String(l.id)]?.completed).length;
    const completedExtended = extendedLessons.filter((l) => lp[String(l.id)]?.completed).length;
    return {
      totalLessons: this.seedLessons.length,
      totalOfficialLessons: officialLessons.length,
      totalExtendedLessons: extendedLessons.length,
      completedAll,
      completedOfficial,
      completedExtended
    };
  }

  recordAnswer(questionId, isCorrect, isExtended = false) {
    if (isExtended || Number(questionId) >= 9000) return;
    const key = String(questionId);
    const existing = this.data.progress[key] || {
      timesAnswered: 0,
      timesCorrect: 0,
      needsReview: false,
      flashcardMastered: false,
      lastAnsweredAt: 0
    };
    this.data.progress[key] = {
      ...existing,
      timesAnswered: existing.timesAnswered + 1,
      timesCorrect: existing.timesCorrect + (isCorrect ? 1 : 0),
      needsReview: !isCorrect,
      flashcardMastered: isCorrect ? existing.flashcardMastered : false,
      lastAnsweredAt: Date.now()
    };
    this.saveData();
  }

  setFlashcardStatus(questionId, mastered) {
    const key = String(questionId);
    const existing = this.data.progress[key] || {
      timesAnswered: 0,
      timesCorrect: 0,
      needsReview: false,
      flashcardMastered: false,
      lastAnsweredAt: 0
    };
    this.data.progress[key] = {
      ...existing,
      timesAnswered: existing.timesAnswered === 0 ? 1 : existing.timesAnswered,
      timesCorrect: existing.timesCorrect === 0 && mastered ? 1 : existing.timesCorrect,
      flashcardMastered: Boolean(mastered),
      needsReview: !mastered,
      lastAnsweredAt: Date.now()
    };
    this.saveData();
  }

  saveAiExplanation(questionId, explanation, legalBasis = '') {
    const key = String(questionId);
    const existing = this.data.progress[key] || {
      timesAnswered: 0,
      timesCorrect: 0,
      needsReview: false,
      flashcardMastered: false,
      lastAnsweredAt: 0
    };
    this.data.progress[key] = {
      ...existing,
      explanation,
      legalBasis: legalBasis || existing.legalBasis || ''
    };
    this.saveData();
  }

  getMistakeQuestions() {
    const all = this.getAllQuestions();
    return all
      .filter((q) => this.data.progress[String(q.id)]?.needsReview)
      .sort((a, b) => (this.data.progress[String(b.id)]?.lastAnsweredAt || 0) - (this.data.progress[String(a.id)]?.lastAnsweredAt || 0));
  }

  getRandomQuestions(limit, categoryId = null) {
    const pool = categoryId
      ? this.seedQuestions.filter((q) => q.categoryId === Number(categoryId))
      : [...this.seedQuestions];
    for (let i = pool.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [pool[i], pool[j]] = [pool[j], pool[i]];
    }
    return pool.slice(0, Math.min(limit, pool.length));
  }

  // Articles & bookmarks
  getAllArticles() {
    const bm = new Set(this.data.bookmarks.map(String));
    const combined = [...this.data.customArticles, ...this.seedArticles].map((a) => ({
      ...a,
      isBookmarked: bm.has(String(a.id))
    }));
    combined.sort((a, b) => {
      if (a.isBookmarked !== b.isBookmarked) return a.isBookmarked ? -1 : 1;
      return (b.createdAt || 0) - (a.createdAt || 0);
    });
    return combined;
  }

  getArticleById(id) {
    return this.getAllArticles().find((a) => String(a.id) === String(id)) || null;
  }

  toggleBookmark(articleId) {
    const str = String(articleId);
    const set = new Set(this.data.bookmarks.map(String));
    if (set.has(str)) set.delete(str);
    else set.add(str);
    this.data.bookmarks = Array.from(set);
    this.saveData();
  }

  saveArticle(article) {
    const existingIdx = this.data.customArticles.findIndex((a) => String(a.id) === String(article.id));
    if (existingIdx >= 0) {
      this.data.customArticles[existingIdx] = {
        ...this.data.customArticles[existingIdx],
        ...article
      };
      this.saveData();
      return this.data.customArticles[existingIdx];
    }
    const created = {
      id: article.id || `user-${uuid()}`,
      categoryId: Number(article.categoryId) || 2,
      title: String(article.title || '').trim(),
      subtitle: String(article.subtitle || '').trim(),
      legalBasis: String(article.legalBasis || '').trim(),
      readingMinutes: Number(article.readingMinutes) || 4,
      takeaways: Array.isArray(article.takeaways) ? article.takeaways : [],
      content: String(article.content || '').trim(),
      relatedQuestionIds: Array.isArray(article.relatedQuestionIds) ? article.relatedQuestionIds : [],
      source: article.source || 'USER',
      createdAt: Date.now()
    };
    this.data.customArticles.unshift(created);
    this.saveData();
    return created;
  }

  deleteUserArticle(articleId) {
    this.data.customArticles = this.data.customArticles.filter((a) => String(a.id) !== String(articleId));
    this.data.bookmarks = this.data.bookmarks.filter((id) => String(id) !== String(articleId));
    this.saveData();
  }

  // Custom quizzes & sessions
  getCustomQuizzes() {
    return this.data.customQuizzes;
  }

  getCustomQuizById(id) {
    return this.data.customQuizzes.find((q) => String(q.id) === String(id)) || null;
  }

  saveCustomQuiz({ title, description, categoryId, source = 'USER', questions }) {
    const quizId = `quiz-${uuid()}`;
    const normalizedQuestions = questions.map((q, idx) => ({
      id: q.id || `${quizId}-q${idx + 1}`,
      categoryId: Number(categoryId) || 2,
      questionText: String(q.questionText || '').trim(),
      optionA: String(q.optionA || '').trim(),
      optionB: String(q.optionB || '').trim(),
      optionC: String(q.optionC || '').trim(),
      correctIndex: Math.max(0, Math.min(2, Number(q.correctIndex) || 0)),
      source,
      explanation: String(q.explanation || '').trim(),
      legalBasis: String(q.legalBasis || '').trim()
    }));

    const quiz = {
      id: quizId,
      title: String(title || 'Własny test').trim(),
      description: String(description || `Własny zestaw (${normalizedQuestions.length} pytań)`).trim(),
      categoryId: Number(categoryId) || 2,
      source,
      createdAt: Date.now(),
      questions: normalizedQuestions
    };
    this.data.customQuizzes.unshift(quiz);
    this.saveData();
    return quiz;
  }

  deleteCustomQuiz(quizId) {
    this.data.customQuizzes = this.data.customQuizzes.filter((q) => String(q.id) !== String(quizId));
    this.saveData();
  }

  recordQuizSession(session) {
    this.data.recentSessions.unshift({
      id: uuid(),
      ...session,
      completedAt: Date.now()
    });
    this.data.recentSessions = this.data.recentSessions.slice(0, 20);
    this.saveData();
  }

  // Built-in public free AI (Cloudflare Worker proxy -> OpenRouter :free)
  getEffectiveProxyUrl() {
    return (this.customProxyUrl || DEFAULT_PROXY_URL || '').trim().replace(/\/+$/, '');
  }

  setCustomProxyUrl(url) {
    const clean = String(url || '').trim().replace(/\/+$/, '');
    this.customProxyUrl = clean;
    try {
      if (clean) localStorage.setItem(STORAGE_KEY_PROXY, clean);
      else localStorage.removeItem(STORAGE_KEY_PROXY);
    } catch { /* ignore */ }
    this.notify();
  }

  isPublicFreeConfigured() {
    return Boolean(this.getEffectiveProxyUrl());
  }

  getDeviceId() {
    return this.deviceId;
  }

  getQuotaState() {
    const now = Date.now();
    // Jeśli okno czasowe odnowienia właśnie minęło lokalnie, odśwież licznik optymistycznie
    // (serwer i tak pozostaje jedynym źródłem prawdy).
    if (this.quota.resetAt > 0 && this.quota.resetAt <= now && this.quota.scope === 'device') {
      return {
        ...this.quota,
        remaining: this.quota.limit || DEFAULT_QUOTA_LIMIT,
        resetAt: 0,
        expiredLocally: true
      };
    }
    return this.quota;
  }

  updateQuotaState({ limit, remaining, resetAt, windowSec, lastModel, scope = 'device' }) {
    const next = {
      ...this.quota,
      limit: Number.isFinite(Number(limit)) ? Math.max(1, Number(limit)) : (this.quota.limit || DEFAULT_QUOTA_LIMIT),
      remaining: Number.isFinite(Number(remaining)) ? Math.max(0, Number(remaining)) : this.quota.remaining,
      resetAt: Number.isFinite(Number(resetAt)) ? Number(resetAt) : this.quota.resetAt,
      windowSec: Number.isFinite(Number(windowSec)) ? Number(windowSec) : (this.quota.windowSec || DEFAULT_QUOTA_WINDOW_SEC),
      lastModel: lastModel !== undefined ? String(lastModel || '') : this.quota.lastModel,
      scope: scope || this.quota.scope || 'device',
      updatedAt: Date.now()
    };
    this.quota = next;
    safeWriteJson(STORAGE_KEY_QUOTA, next);
    this.notify();
  }

  getPublicFreeProfile() {
    const proxyUrl = this.getEffectiveProxyUrl();
    if (!proxyUrl) return null;
    const model = this.quota?.lastModel || '';
    return {
      id: PUBLIC_FREE_PROVIDER_ID,
      name: 'Darmowe AI',
      providerType: PUBLIC_FREE_PROVIDER_ID,
      modelId: model ? formatFreeModelName(model) : 'OpenRouter Free',
      rawModelId: model,
      baseUrl: proxyUrl,
      apiKey: '',
      isPublicFree: true
    };
  }

  // AI Profiles (stored strictly separately from backup exports)
  getAiProfiles() {
    return this.ai.profiles;
  }

  // Returns ONLY a user-supplied BYOK profile if selected (null when using public free mode).
  getActiveAiProfile() {
    if (!this.ai.activeProfileId || this.ai.activeProfileId === PUBLIC_FREE_PROVIDER_ID) return null;
    return this.ai.profiles.find((p) => p.id === this.ai.activeProfileId) || null;
  }

  // Returns active BYOK profile, OR built-in public free virtual profile when configured.
  getEffectiveAiProfile() {
    const byok = this.getActiveAiProfile();
    if (byok) return byok;
    return this.getPublicFreeProfile();
  }

  isUsingPublicFree() {
    return !this.getActiveAiProfile() && this.isPublicFreeConfigured();
  }

  selectPublicFreeMode() {
    this.ai.activeProfileId = PUBLIC_FREE_PROVIDER_ID;
    this.saveAi();
  }

  getActiveModelLabel() {
    const byok = this.getActiveAiProfile();
    if (byok) return `${byok.name} • ${byok.modelId}`;
    if (this.isPublicFreeConfigured()) {
      const q = this.getQuotaState();
      const shortModel = q.lastModel ? formatFreeModelName(q.lastModel) : 'OpenRouter Free';
      if (q.updatedAt > 0 && Number.isFinite(q.remaining)) {
        return `Darmowe AI • ${q.remaining}/${q.limit} (${shortModel})`;
      }
      return DEFAULT_FREE_MODEL_LABEL;
    }
    return 'Tryb offline / Dodaj klucz';
  }

  maskedKeyHint(profile) {
    const k = String(profile?.apiKey || '');
    if (!k) return 'Brak klucza';
    if (k.length <= 6) return '••••••';
    return `•••• ${k.slice(-4)}`;
  }

  saveAiProfile({ id = null, name, providerType, modelId, baseUrl, apiKey, activate = true }) {
    const provider = providerById(providerType);
    const cleanId = id || uuid();
    const existingIdx = this.ai.profiles.findIndex((p) => p.id === cleanId);
    const prevKey = existingIdx >= 0 ? this.ai.profiles[existingIdx].apiKey : '';
    const profile = {
      id: cleanId,
      name: String(name || provider.displayName).trim(),
      providerType: provider.id,
      modelId: String(modelId || provider.defaultModel).trim(),
      baseUrl: String(baseUrl || provider.defaultBaseUrl).trim().replace(/\/+$/, ''),
      apiKey: String(apiKey || '').trim() || (existingIdx >= 0 ? prevKey : ''),
      createdAt: existingIdx >= 0 ? this.ai.profiles[existingIdx].createdAt : Date.now()
    };
    if (existingIdx >= 0) this.ai.profiles[existingIdx] = profile;
    else this.ai.profiles.push(profile);
    if (activate) this.ai.activeProfileId = cleanId;
    this.saveAi();
    return profile;
  }

  selectAiProfile(profileId) {
    if (this.ai.profiles.some((p) => p.id === profileId)) {
      this.ai.activeProfileId = profileId;
      this.saveAi();
    }
  }

  deleteAiProfile(profileId) {
    this.ai.profiles = this.ai.profiles.filter((p) => p.id !== profileId);
    if (this.ai.activeProfileId === profileId) {
      this.ai.activeProfileId = this.ai.profiles[0]?.id || null;
    }
    this.saveAi();
  }

  clearAllApiKeys() {
    this.ai = defaultAiState();
    try {
      localStorage.removeItem(STORAGE_KEY_AI);
    } catch { /* ignore */ }
    this.notify();
  }

  // Backup export/import — strictly excludes API keys!
  exportProgressBackup() {
    return JSON.stringify({
      app: 'Atlas Prawa Pracy Web',
      version: 1,
      exportedAt: new Date().toISOString(),
      data: this.data
    }, null, 2);
  }

  importProgressBackup(jsonString) {
    const parsed = JSON.parse(jsonString);
    const payload = parsed?.data || parsed;
    if (!payload || typeof payload !== 'object') {
      throw new Error('Niepoprawny format pliku kopii zapasowej.');
    }
    this.data = {
      ...defaultData(),
      progress: payload.progress && typeof payload.progress === 'object' ? payload.progress : {},
      bookmarks: Array.isArray(payload.bookmarks) ? payload.bookmarks : [],
      customArticles: Array.isArray(payload.customArticles) ? payload.customArticles : [],
      customQuizzes: Array.isArray(payload.customQuizzes) ? payload.customQuizzes : [],
      recentSessions: Array.isArray(payload.recentSessions) ? payload.recentSessions.slice(0, 20) : [],
      lessonProgress: payload.lessonProgress && typeof payload.lessonProgress === 'object' ? payload.lessonProgress : {}
    };
    this.saveData();
  }

  resetAllProgress() {
    this.data = defaultData();
    this.saveData();
  }
}
