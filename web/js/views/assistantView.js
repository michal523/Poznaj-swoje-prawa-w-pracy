import { QUICK_PROMPTS, categoryById } from '../catalog.js';
import { streamChatReply, generateArticleDraft, generateQuizDraft, formatAiError } from '../aiClient.js';
import { clear, h, svgIcon, ICONS, showToast, uuid } from '../dom.js';

export function createAssistantView({ store, onOpenSettings, onOpenArticle, onStartQuiz }) {
  let state = {
    messages: [], // { id, isUser, text, isStreaming, isError, promptTopic }
    input: '',
    isGenerating: false,
    feedback: null // { type: 'busy'|'article'|'quiz'|'error', text, targetId? }
  };
  let abortController = null;
  const container = h('div', { className: 'chat-shell' });

  function cancelStream() {
    if (abortController) {
      abortController.abort();
      abortController = null;
    }
    state.isGenerating = false;
  }

  async function send(overridePrompt = null) {
    const prompt = String(overridePrompt ?? state.input).trim();
    if (!prompt || state.isGenerating) return;
    const profile = store.getActiveAiProfile();
    if (!profile) {
      onOpenSettings();
      return;
    }

    const historyTurns = state.messages
      .filter((m) => !m.isError && m.text.trim())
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
        onChunk: (partial) => {
          const m = target();
          if (m) m.text = partial;
          const bubble = container.querySelector(`[data-msg-id="${msgId}"]`);
          if (bubble) bubble.textContent = partial;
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
      }
    } finally {
      state.isGenerating = false;
      abortController = null;
      render();
    }
  }

  async function saveAsArticle(msg) {
    const profile = store.getActiveAiProfile();
    if (!profile) return onOpenSettings();
    state.feedback = { type: 'busy', text: 'Tworzę artykuł do Atlasu na podstawie odpowiedzi…' };
    render();
    try {
      const draft = await generateArticleDraft({
        profile,
        topic: msg.promptTopic || 'Zagadnienie prawa pracy',
        categoryName: categoryById(2).name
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
    }
    render();
  }

  async function createQuiz(msg) {
    const profile = store.getActiveAiProfile();
    if (!profile) return onOpenSettings();
    state.feedback = { type: 'busy', text: 'Generuję mini-quiz (5 pytań) na podstawie odpowiedzi…' };
    render();
    try {
      const draft = await generateQuizDraft({
        profile,
        topic: msg.promptTopic || msg.text.slice(0, 80),
        categoryName: categoryById(2).name,
        questionCount: 5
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
    }
    render();
  }

  function render() {
    clear(container);
    const active = store.getActiveAiProfile();

    const header = h(
      'div',
      { className: 'page-header', style: { marginBottom: '12px' } },
      h(
        'div',
        null,
        h('p', { className: 'eyebrow' }, 'ASYSTENT AI (WŁASNY KLUCZ API)'),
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
      body.appendChild(
        h(
          'div',
          { className: 'card' },
          h('strong', { style: { fontSize: '16px' } }, active ? 'Zapytaj o dowolny przepis prawa pracy' : 'Podłącz własny klucz API, aby rozmawiać z AI'),
          h(
            'p',
            { style: { fontSize: '13.5px', color: 'var(--ink-muted)', marginTop: '6px' } },
            active
              ? 'Wyjaśnię przepisy z podaniem artykułów ustaw i pomogę zamienić odpowiedź w artykuł do Atlasu lub mini-quiz. Wszystko zapisuje się lokalnie w Twojej przeglądarce.'
              : 'Strona nie zawiera żadnych wbudowanych kluczy autora ani logowania. Dodaj swój własny klucz (np. darmowy Gemini z Google AI Studio albo Groq) — zapisze się tylko u Ciebie w przeglądarce.'
          ),
          !active
            ? h(
                'button',
                {
                  type: 'button',
                  className: 'btn btn-primary btn-sm',
                  style: { marginTop: '12px' },
                  onClick: onOpenSettings
                },
                svgIcon(ICONS.key),
                'Dodaj własny klucz API'
              )
            : null
        )
      );
      body.appendChild(
        h(
          'div',
          { className: 'prompt-grid' },
          ...QUICK_PROMPTS.map((p) =>
            h('button', { type: 'button', className: 'prompt-card', onClick: () => send(p) }, p)
          )
        )
      );
    } else {
      for (const msg of state.messages) {
        if (msg.isUser) {
          body.appendChild(h('div', { className: 'chat-bubble-row user' }, h('div', { className: 'chat-bubble user' }, msg.text)));
        } else {
          const col = h('div', { style: { maxWidth: 'min(680px, 92%)' } });
          const bubble = h(
            'div',
            {
              className: `chat-bubble ${msg.isError ? 'error' : 'assistant'}`,
              dataset: { msgId: msg.id }
            },
            msg.isStreaming && !msg.text ? 'Szukam podstawy prawnej…' : msg.text
          );
          col.appendChild(bubble);
          if (!msg.isStreaming && !msg.isError && msg.text.trim()) {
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

    const textarea = h('textarea', {
      rows: '1',
      placeholder: active ? 'Zadaj pytanie z prawa pracy… (Enter wysyła)' : 'Najpierw kliknij wyżej, aby dodać swój klucz API…',
      value: state.input,
      onInput: (e) => {
        state.input = e.target.value;
      },
      onKeydown: (e) => {
        if (e.key === 'Enter' && !e.shiftKey) {
          e.preventDefault();
          send();
        }
      }
    });

    const composer = h(
      'div',
      { className: 'chat-composer' },
      textarea,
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
              onClick: () => send()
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
