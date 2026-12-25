import { QUICK_PROMPTS, categoryById } from '../catalog.js';
import {
  streamChatReply,
  generateArticleDraft,
  generateQuizDraft,
  formatAiError,
  isQuotaLimitError
} from '../aiClient.js';
import { searchOfflineKnowledge } from '../offlineSearch.js';
import { renderLowQuotaBanner, renderOfflineSearchCard, openByokGuideModal } from './quotaUi.js';
import { renderMarkdownInto } from '../markdown.js';
import { clear, h, svgIcon, ICONS, showToast, uuid } from '../dom.js';

export function createAssistantView({
  store,
  onOpenSettings,
  onOpenArticle,
  onStartQuiz,
  onOpenLesson = null,
  onOpenByokGuide = null
}) {
  let state = {
    messages: [], // { id, isUser, text, isStreaming, isError, promptTopic, offlineResults? }
    input: '',
    isGenerating: false,
    feedback: null, // { type: 'busy'|'article'|'quiz'|'error', text, targetId? }
    lowQuotaDismissed: false
  };
  let abortController = null;
  const container = h('div', { className: 'chat-shell' });

  function triggerByokGuide(reason, quota = null) {
    if (onOpenByokGuide) {
      onOpenByokGuide({ reason, quota });
    } else {
      openByokGuideModal({ store, quota, reason });
    }
  }

  function cancelStream() {
    if (abortController) {
      abortController.abort();
      abortController = null;
    }
    state.isGenerating = false;
  }

  function runOfflineLookup(overrideQuery = null) {
    const query = String(overrideQuery ?? state.input).trim();
    if (!query) {
      showToast('Wpisz hasło lub pytanie, aby przeszukać 38 lekcji i 407 pytań.', true);
      return;
    }
    const results = searchOfflineKnowledge(store, query, { limit: 5 });
    state.messages.push({ id: uuid(), isUser: true, text: query, promptTopic: query });
    state.messages.push({
      id: uuid(),
      isUser: false,
      text: results.length
        ? `Znalazłem ${results.length} dopasowań w bazie offline (bez zużywania limitu AI):`
        : 'Nie znalazłem dokładnego dopasowania w bazie offline dla tego zapytania.',
      isStreaming: false,
      isError: false,
      isOfflineOnly: true,
      promptTopic: query,
      offlineResults: results
    });
    if (overrideQuery === null) state.input = '';
    render();
    window.scrollTo({ top: document.body.scrollHeight, behavior: 'smooth' });
  }

  async function send(overridePrompt = null) {
    const prompt = String(overridePrompt ?? state.input).trim();
    if (!prompt || state.isGenerating) return;
    const profile = store.getEffectiveAiProfile();
    if (!profile) {
      runOfflineLookup(prompt);
      triggerByokGuide('PROXY_UNCONFIGURED');
      return;
    }

    const historyTurns = state.messages
      .filter((m) => !m.isError && !m.isOfflineOnly && m.text.trim())
      .map((m) => ({ role: m.isUser ? 'user' : 'model', text: m.text }));

    const msgId = uuid();
    state.messages.push({ id: uuid(), isUser: true, text: prompt, promptTopic: prompt });
    state.messages.push({ id: msgId, isUser: false, text: '', isStreaming: true, isError: false, promptTopic: prompt });
    if (overridePrompt === null) state.input = '';
    state.isGenerating = true;
    state.feedback = null;
    abortController = new AbortController();
    render();
    window.scrollTo({ top: document.body.scrollHeight, behavior: 'smooth' });

    const target = () => state.messages.find((m) => m.id === msgId);

    try {
      const full = await streamChatReply({
        profile,
        historyTurns,
        userMessage: prompt,
        signal: abortController.signal,
        deviceId: store.getDeviceId(),
        onQuotaUpdate: (q) => store.updateQuotaState(q),
        onModelResolved: (m) => store.updateQuotaState({ lastModel: m }),
        onChunk: (partial) => {
          const m = target();
          if (m) m.text = partial;
          const bubble = container.querySelector(`[data-msg-id="${msgId}"]`);
          if (bubble) renderMarkdownInto(bubble, partial);
        }
      });
      const m = target();
      if (m) {
        m.text = full;
        m.isStreaming = false;
      }
    } catch (err) {
      const m = target();
      if (m) {
        m.text = formatAiError(err);
        m.isStreaming = false;
        m.isError = true;
        // Zawsze daj użyteczne materiały offline zamiast ślepego błędu!
        m.offlineResults = searchOfflineKnowledge(store, prompt, { limit: 4 });
      }
      if (isQuotaLimitError(err)) {
        triggerByokGuide(err.code, store.getQuotaState());
      }
    } finally {
      state.isGenerating = false;
      abortController = null;
      render();
    }
  }

  async function saveAsArticle(msg) {
    const profile = store.getEffectiveAiProfile();
    if (!profile) return triggerByokGuide('PROXY_UNCONFIGURED');
    state.feedback = { type: 'busy', text: 'Tworzę artykuł do Atlasu na podstawie odpowiedzi…' };
    render();
    try {
      const draft = await generateArticleDraft({
        profile,
        topic: msg.promptTopic || 'Zagadnienie prawa pracy',
        categoryName: categoryById(2).name,
        deviceId: store.getDeviceId(),
        onQuotaUpdate: (q) => store.updateQuotaState(q)
      });
      const saved = store.saveArticle({
        categoryId: 2,
        title: draft.title,
        subtitle: draft.subtitle,
        legalBasis: draft.legalBasis,
        readingMinutes: draft.readingMinutes,
        takeaways: draft.takeaways,
        content: draft.content,
        source: 'AI'
      });
      state.feedback = { type: 'article', text: `Zapisano artykuł: ${saved.title}`, targetId: saved.id };
      showToast('Dodano artykuł do Atlasu.');
    } catch (err) {
      state.feedback = { type: 'error', text: formatAiError(err) };
      if (isQuotaLimitError(err)) triggerByokGuide(err.code, store.getQuotaState());
    }
    render();
  }

  async function createQuiz(msg) {
    const profile = store.getEffectiveAiProfile();
    if (!profile) return triggerByokGuide('PROXY_UNCONFIGURED');
    state.feedback = { type: 'busy', text: 'Generuję mini-quiz (5 pytań) na podstawie odpowiedzi…' };
    render();
    try {
      const draft = await generateQuizDraft({
        profile,
        topic: msg.promptTopic || msg.text.slice(0, 80),
        categoryName: categoryById(2).name,
        questionCount: 5,
        deviceId: store.getDeviceId(),
        onQuotaUpdate: (q) => store.updateQuotaState(q)
      });
      const qz = store.saveCustomQuiz({
        title: draft.title,
        description: draft.description,
        categoryId: 2,
        source: 'AI',
        questions: draft.questions
      });
      state.feedback = { type: 'quiz', text: `Utworzono test: ${qz.title}`, targetId: qz.id };
      showToast('Dodano mini-quiz do Centrum testów.');
    } catch (err) {
      state.feedback = { type: 'error', text: formatAiError(err) };
      if (isQuotaLimitError(err)) triggerByokGuide(err.code, store.getQuotaState());
    }
    render();
  }

  function render() {
    clear(container);
    const active = store.getEffectiveAiProfile();
    const isFree = Boolean(active?.isPublicFree);
    const quota = store.getQuotaState();

    const eyebrow = isFree
      ? 'WBUDOWANE DARMOWE AI • OPENROUTER FREE'
      : active
        ? 'ASYSTENT AI (WŁASNY KLUCZ API)'
        : 'TRYB OFFLINE + OPCJONALNE AI';

    const header = h(
      'div',
      { className: 'page-header', style: { marginBottom: '12px' } },
      h(
        'div',
        null,
        h('p', { className: 'eyebrow' }, eyebrow),
        h('h2', { className: 'page-title' }, 'Prawo pracy w pigułce')
      ),
      h(
        'div',
        { style: { display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'center' } },
        h(
          'button',
          {
            type: 'button',
            className: 'model-pill',
            style: { width: 'auto', maxWidth: '280px' },
            onClick: onOpenSettings
          },
          h('span', { className: `model-dot${active ? ' ready' : ''}` }),
          h('span', { className: 'model-pill-text' }, store.getActiveModelLabel())
        ),
        state.messages.length
          ? h(
              'button',
              {
                type: 'button',
                className: 'btn btn-ghost btn-sm',
                onClick: () => {
                  cancelStream();
                  state.messages = [];
                  state.feedback = null;
                  render();
                }
              },
              svgIcon(ICONS.trash),
              'Nowa rozmowa'
            )
          : null
      )
    );

    container.appendChild(header);

    if (state.feedback) {
      if (state.feedback.type === 'busy') {
        container.appendChild(h('div', { className: 'ai-panel', style: { flexDirection: 'row', alignItems: 'center', marginBottom: '10px' } }, h('span', { className: 'spinner sm' }), state.feedback.text));
      } else if (state.feedback.type === 'error') {
        container.appendChild(h('div', { className: 'error-banner', style: { marginBottom: '10px' } }, state.feedback.text));
      } else {
        container.appendChild(
          h(
            'div',
            { className: 'success-banner', style: { marginBottom: '10px' } },
            h('span', null, state.feedback.text),
            h(
              'button',
              {
                type: 'button',
                className: 'btn btn-primary btn-sm',
                onClick: () => {
                  const { type, targetId } = state.feedback;
                  state.feedback = null;
                  if (type === 'article') onOpenArticle(targetId);
                  else if (type === 'quiz') onStartQuiz(targetId);
                }
              },
              state.feedback.type === 'article' ? 'Otwórz artykuł' : 'Rozwiąż quiz'
            )
          )
        );
      }
    }

    const body = h('div', { className: 'chat-messages' });
    if (!state.messages.length) {
      const heroTitle = isFree
        ? 'Zapytaj za darmo — bez logowania i klucza'
        : active
          ? 'Zapytaj o dowolny przepis prawa pracy'
          : 'Wyszukuj offline lub podłącz własny klucz AI';

      const heroDesc = isFree
        ? 'Odpowiadają modele OpenRouter :free (GLM 5.3 Free, Nemotron Ultra Free, openrouter/free) przez bezpieczne proxy z limitem na urządzenie. Gdy skończy się pula, zawsze masz pod ręką 38 lekcji i 407 wyjaśnień offline oraz prostą instrukcję własnego klucza.'
        : active
          ? 'Wyjaśnię przepisy z podaniem artykułów ustaw i pomogę zamienić odpowiedź w artykuł do Atlasu lub mini-quiz. Wszystko zapisuje się lokalnie w Twojej przeglądarce.'
          : 'Wszystkie 38 lekcji i 407 wyjaśnień działają w pełni offline — możesz wyszukiwać je tutaj od razu. Aby uruchomić czat AI, dodaj własny darmowy klucz (Gemini AI Studio, OpenRouter lub Groq) albo poczekaj, aż właściciel podłączy proxy Cloudflare.';

      body.appendChild(
        h(
          'div',
          { className: 'card' },
          h('strong', { style: { fontSize: '16px' } }, heroTitle),
          h('p', { style: { fontSize: '13.5px', color: 'var(--ink-muted)', marginTop: '6px', lineHeight: '1.55' } }, heroDesc),
          !active
            ? h(
                'div',
                { style: { display: 'flex', gap: '8px', flexWrap: 'wrap', marginTop: '12px' } },
                h(
                  'button',
                  {
                    type: 'button',
                    className: 'btn btn-primary btn-sm',
                    onClick: () => triggerByokGuide('PROXY_UNCONFIGURED')
                  },
                  svgIcon(ICONS.key),
                  'Dodaj własny darmowy klucz'
                ),
                h(
                  'button',
                  {
                    type: 'button',
                    className: 'btn btn-outline btn-sm',
                    onClick: () => runOfflineLookup('urlop wypoczynkowy')
                  },
                  'Przykład wyszukiwania offline'
                )
              )
            : isFree
              ? h(
                  'div',
                  { style: { display: 'flex', gap: '8px', flexWrap: 'wrap', marginTop: '12px', alignItems: 'center' } },
                  h(
                    'span',
                    { className: 'quota-pill' },
                    quota.updatedAt > 0
                      ? `Pozostało: ${quota.remaining} / ${quota.limit} darmowych pytań`
                      : `Pula: ${quota.limit} pytań / 6 godz.`
                  ),
                  h(
                    'button',
                    {
                      type: 'button',
                      className: 'btn btn-ghost btn-sm',
                      onClick: () => triggerByokGuide('INFO', quota)
                    },
                    'Chcesz bez limitu?'
                  )
                )
              : null
        )
      );
      body.appendChild(
        h(
          'div',
          { className: 'prompt-grid' },
          ...QUICK_PROMPTS.map((p) =>
            h('button', { type: 'button', className: 'prompt-card', onClick: () => (active ? send(p) : runOfflineLookup(p)) }, p)
          )
        )
      );
    } else {
      for (const msg of state.messages) {
        if (msg.isUser) {
          body.appendChild(h('div', { className: 'chat-bubble-row user' }, h('div', { className: 'chat-bubble user' }, msg.text)));
        } else {
          const col = h('div', { style: { maxWidth: 'min(720px, 96%)', minWidth: '0' } });
          const bubble = h(
            'div',
            {
              className: `chat-bubble ${msg.isError ? 'error' : 'assistant'}`,
              dataset: { msgId: msg.id }
            }
          );
          if (msg.isStreaming && !msg.text) {
            bubble.textContent = 'Szukam podstawy prawnej…';
          } else if (msg.isError) {
            bubble.textContent = msg.text;
          } else {
            renderMarkdownInto(bubble, msg.text);
          }
          col.appendChild(bubble);
          if (Array.isArray(msg.offlineResults)) {
            col.appendChild(renderOfflineSearchCard(msg.offlineResults, { onOpenLesson, onOpenArticle }));
          }
          if (!msg.isStreaming && !msg.isError && !msg.isOfflineOnly && msg.text.trim()) {
            col.appendChild(
              h(
                'div',
                { className: 'chat-actions' },
                h('button', { type: 'button', className: 'btn btn-outline btn-sm', onClick: () => saveAsArticle(msg) }, 'Zapisz jako artykuł'),
                h('button', { type: 'button', className: 'btn btn-tonal btn-sm', onClick: () => createQuiz(msg) }, 'Utwórz mini-quiz')
              )
            );
          }
          body.appendChild(h('div', { className: 'chat-bubble-row' }, col));
        }
      }
    }

    container.appendChild(body);

    const lowQuotaBanner = isFree
      ? renderLowQuotaBanner({
          quota,
          dismissed: state.lowQuotaDismissed,
          onDismiss: () => {
            state.lowQuotaDismissed = true;
            render();
          },
          onOpenByokGuide: () => triggerByokGuide('INFO', quota)
        })
      : null;
    if (lowQuotaBanner) container.appendChild(lowQuotaBanner);

    const autoSize = (el) => {
      el.style.height = 'auto';
      el.style.height = `${Math.min(140, Math.max(44, el.scrollHeight))}px`;
    };
    const textarea = h('textarea', {
      rows: '1',
      placeholder: active ? 'Zapytaj o prawo pracy…' : 'Wpisz hasło offline lub dodaj klucz…',
      value: state.input,
      onInput: (e) => {
        state.input = e.target.value;
        autoSize(e.target);
      },
      onKeydown: (e) => {
        if (e.key === 'Enter' && !e.shiftKey) {
          e.preventDefault();
          if (active) send();
          else runOfflineLookup();
        }
      }
    });
    if (state.input) {
      queueMicrotask(() => autoSize(textarea));
    }

    const composer = h(
      'div',
      { className: 'chat-composer' },
      textarea,
      h(
        'button',
        {
          type: 'button',
          className: 'btn btn-outline btn-sm',
          style: { minHeight: '44px' },
          title: 'Przeszukaj 38 lekcji i 407 pytań bez zużywania limitu AI',
          onClick: () => runOfflineLookup()
        },
        'Offline'
      ),
      state.isGenerating
        ? h(
            'button',
            {
              type: 'button',
              className: 'btn btn-danger btn-sm',
              style: { minHeight: '44px' },
              onClick: () => {
                cancelStream();
                render();
              }
            },
            'Stop'
          )
        : h(
            'button',
            {
              type: 'button',
              className: 'btn btn-primary btn-sm',
              style: { minHeight: '44px' },
              'aria-label': 'Wyślij pytanie',
              onClick: () => (active ? send() : runOfflineLookup())
            },
            svgIcon(ICONS.send)
          )
    );

    container.appendChild(composer);
  }

  return {
    getElement() {
      render();
      return container;
    },
    refresh() {
      render();
    },
    ask(prompt) {
      send(prompt);
    }
  };
}
