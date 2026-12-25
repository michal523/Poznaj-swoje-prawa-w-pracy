// Fast client-side offline search across 38 lessons, 18+ Atlas articles, and 407 PIP explanations.
// Normalizes Polish diacritics so queries like "urlop na zadanie" or "staz pracy" match reliably.

const STOP_WORDS = new Set([
  'a', 'i', 'o', 'u', 'w', 'z', 'że', 'ze', 'to', 'na', 'do', 'od', 'po', 'za', 'czy',
  'jak', 'jaki', 'jaka', 'jakie', 'kiedy', 'kto', 'co', 'ile', 'jest', 'sa', 'są', 'się',
  'sie', 'nie', 'lub', 'oraz', 'dla', 'przy', 'przez', 'bez', 'nad', 'pod', 'przed',
  'może', 'moze', 'czy', 'ten', 'ta', 'te', 'tym', 'tego', 'który', 'ktory', 'albo', 'mi'
]);

const DIACRITICS = {
  ą: 'a', ć: 'c', ę: 'e', ł: 'l', ń: 'n', ó: 'o', ś: 's', ź: 'z', ż: 'z',
  Ą: 'a', Ć: 'c', Ę: 'e', Ł: 'l', Ń: 'n', Ó: 'o', Ś: 's', Ź: 'z', Ż: 'z'
};

export function normalizePolish(text) {
  return String(text || '')
    .replace(/[ąćęłńóśźżĄĆĘŁŃÓŚŹŻ]/g, (ch) => DIACRITICS[ch] || ch)
    .toLowerCase()
    .replace(/[^a-z0-9\s]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function tokenizeQuery(query) {
  const norm = normalizePolish(query);
  if (!norm) return [];
  const rawTokens = norm.split(' ').filter((t) => t.length >= 2);
  const meaningful = rawTokens.filter((t) => !STOP_WORDS.has(t));
  return Array.from(new Set(meaningful.length ? meaningful : rawTokens));
}

function scoreField(normText, tokens, weight, fullPhrase) {
  if (!normText) return 0;
  let score = 0;
  if (fullPhrase.length >= 4 && normText.includes(fullPhrase)) {
    score += weight * 3;
  }
  for (const tok of tokens) {
    if (normText.includes(tok)) {
      score += weight;
    } else if (tok.length >= 5 && normText.includes(tok.slice(0, tok.length - 1))) {
      // Light stem fallback for Polish inflections (np. "urlopu" -> "urlop")
      score += weight * 0.65;
    }
  }
  return score;
}

export function searchOfflineKnowledge(store, rawQuery, { limit = 5 } = {}) {
  const tokens = tokenizeQuery(rawQuery);
  const fullPhrase = normalizePolish(rawQuery);
  if (!tokens.length) return [];

  const results = [];

  for (const lesson of store.seedLessons || []) {
    const titleNorm = normalizePolish(lesson.title);
    const subNorm = normalizePolish(lesson.subtitle);
    const legalNorm = normalizePolish(lesson.legalBasis);
    const bodyNorm = normalizePolish([
      lesson.overview,
      ...(lesson.sections || []).map((s) => `${s.title || ''} ${s.body || ''} ${(s.bullets || []).join(' ')}`),
      ...(lesson.exceptions || []),
      lesson.example?.scenario || '',
      lesson.example?.solution || ''
    ].join(' '));

    const score =
      scoreField(titleNorm, tokens, 6, fullPhrase) +
      scoreField(subNorm, tokens, 3.5, fullPhrase) +
      scoreField(legalNorm, tokens, 3, fullPhrase) +
      scoreField(bodyNorm, tokens, 1.2, fullPhrase);

    if (score >= 2.2) {
      results.push({
        type: 'lesson',
        id: lesson.id,
        title: `L${lesson.id}: ${lesson.title}`,
        legalBasis: lesson.legalBasis || '',
        snippet: (lesson.overview || lesson.subtitle || '').slice(0, 175),
        score,
        isExtended: Boolean(lesson.isExtended)
      });
    }
  }

  for (const article of store.getAllArticles ? store.getAllArticles() : []) {
    const titleNorm = normalizePolish(article.title);
    const subNorm = normalizePolish(article.subtitle);
    const legalNorm = normalizePolish(article.legalBasis);
    const bodyNorm = normalizePolish(`${(article.takeaways || []).join(' ')} ${article.content || ''}`);

    const score =
      scoreField(titleNorm, tokens, 5.5, fullPhrase) +
      scoreField(subNorm, tokens, 3, fullPhrase) +
      scoreField(legalNorm, tokens, 2.8, fullPhrase) +
      scoreField(bodyNorm, tokens, 1, fullPhrase);

    if (score >= 2.2) {
      results.push({
        type: 'article',
        id: article.id,
        title: article.title,
        legalBasis: article.legalBasis || '',
        snippet: (article.subtitle || article.content || '').slice(0, 175),
        score
      });
    }
  }

  for (const q of store.seedQuestions || []) {
    const qNorm = normalizePolish(q.questionText);
    const legalNorm = normalizePolish(q.legalBasis);
    const expNorm = normalizePolish(`${q.explanation || ''} ${q.tip || ''} ${q.optionA} ${q.optionB} ${q.optionC}`);

    const score =
      scoreField(qNorm, tokens, 4.5, fullPhrase) +
      scoreField(legalNorm, tokens, 2.8, fullPhrase) +
      scoreField(expNorm, tokens, 1.5, fullPhrase);

    if (score >= 3.2) {
      const letters = ['A', 'B', 'C'];
      const correctAns = q.correctIndex === 0 ? q.optionA : q.correctIndex === 1 ? q.optionB : q.optionC;
      results.push({
        type: 'question',
        id: q.id,
        lessonId: q.lessonId || 0,
        title: q.questionText,
        legalBasis: q.legalBasis || '',
        correctLabel: `${letters[q.correctIndex] || 'A'}) ${correctAns}`,
        snippet: (q.explanation || q.tip || '').slice(0, 210),
        score
      });
    }
  }

  results.sort((a, b) => b.score - a.score);
  // Keep a balanced mix (avoid 5 identical question hits hiding a great lesson).
  const picked = [];
  const counts = { lesson: 0, article: 0, question: 0 };
  const caps = { lesson: 2, article: 2, question: 3 };
  for (const item of results) {
    if (picked.length >= limit) break;
    if (counts[item.type] >= caps[item.type]) continue;
    counts[item.type] += 1;
    picked.push(item);
  }
  return picked;
}
