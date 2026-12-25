// XSS-safe DOM-based Markdown renderer for AI chat responses.
// Builds elements strictly via createElement/createTextNode (zero innerHTML).
// Supports headings, paragraphs, bold/italic/inline code, safe http(s) links,
// bullet/ordered lists, blockquotes, fenced code blocks, <br> line breaks, and scrollable tables.

import { clear, h } from './dom.js';

function appendWithLineBreaks(parent, text) {
  const parts = String(text ?? '').split(/<br\s*\/?>/gi);
  parts.forEach((part, idx) => {
    if (idx > 0) parent.appendChild(document.createElement('br'));
    if (part) parent.appendChild(document.createTextNode(part));
  });
}

function appendSafeLink(parent, label, rawHref) {
  const trimmed = String(rawHref || '').trim();
  let safeUrl = '';
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol === 'https:' || parsed.protocol === 'http:') {
      safeUrl = parsed.href;
    }
  } catch {
    safeUrl = '';
  }
  if (!safeUrl) {
    appendWithLineBreaks(parent, label);
    return;
  }
  parent.appendChild(
    h('a', { href: safeUrl, target: '_blank', rel: 'noopener noreferrer', className: 'md-link' }, label)
  );
}

// Inline parser: `code`, **bold**, __bold__, *italic*, [label](url), <br>
function appendInline(parent, rawText) {
  const text = String(rawText ?? '');
  const tokenRe = /(`[^`\n]+`|\*\*[\s\S]+?\*\*|__[\s\S]+?__|\[[^\]\n]+\]\((?:https?:\/\/[^\s)]+)\)|(?<!\*)\*[^*\n]+?\*(?!\*)|<br\s*\/?>)/gi;
  let lastIndex = 0;
  let match;
  while ((match = tokenRe.exec(text)) !== null) {
    if (match.index > lastIndex) {
      parent.appendChild(document.createTextNode(text.slice(lastIndex, match.index)));
    }
    const token = match[0];
    if (/^<br\s*\/?>$/i.test(token)) {
      parent.appendChild(document.createElement('br'));
    } else if (token.startsWith('`') && token.endsWith('`')) {
      parent.appendChild(h('code', { className: 'md-inline-code' }, token.slice(1, -1)));
    } else if ((token.startsWith('**') && token.endsWith('**')) || (token.startsWith('__') && token.endsWith('__'))) {
      const strong = h('strong');
      appendInline(strong, token.slice(2, -2));
      parent.appendChild(strong);
    } else if (token.startsWith('*') && token.endsWith('*')) {
      const em = h('em');
      appendInline(em, token.slice(1, -1));
      parent.appendChild(em);
    } else if (token.startsWith('[')) {
      const m = token.match(/^\[([^\]\n]+)\]\((https?:\/\/[^\s)]+)\)$/);
      if (m) {
        appendSafeLink(parent, m[1], m[2]);
      } else {
        parent.appendChild(document.createTextNode(token));
      }
    } else {
      parent.appendChild(document.createTextNode(token));
    }
    lastIndex = tokenRe.lastIndex;
  }
  if (lastIndex < text.length) {
    parent.appendChild(document.createTextNode(text.slice(lastIndex)));
  }
}

function splitTableRow(line) {
  let s = line.trim();
  if (s.startsWith('|')) s = s.slice(1);
  if (s.endsWith('|')) s = s.slice(0, -1);
  return s.split('|').map((cell) => cell.trim());
}

function isTableSeparator(line) {
  const s = line.trim();
  if (!s.includes('|') && !s.includes('-')) return false;
  const cells = splitTableRow(s);
  return cells.length >= 2 && cells.every((c) => /^:?-{2,}:?$/.test(c.replace(/\s+/g, '')));
}

function isLikelyTableRow(line) {
  const t = line.trim();
  return t.includes('|') && splitTableRow(t).length >= 2;
}

function buildTable(headerCells, bodyRows) {
  const theadRow = h('tr');
  headerCells.forEach((cell) => {
    const th = h('th');
    appendInline(th, cell);
    theadRow.appendChild(th);
  });

  const tbody = h('tbody');
  bodyRows.forEach((cells) => {
    const tr = h('tr');
    const colCount = Math.max(headerCells.length, cells.length);
    for (let c = 0; c < colCount; c++) {
      const td = h('td');
      appendInline(td, cells[c] ?? '');
      tr.appendChild(td);
    }
    tbody.appendChild(tr);
  });

  return h(
    'div',
    { className: 'md-table-wrap' },
    h('table', { className: 'md-table' }, h('thead', null, theadRow), tbody)
  );
}

export function renderMarkdownInto(container, markdownText) {
  clear(container);
  container.classList.add('md-rendered');
  const raw = String(markdownText ?? '').replace(/\r\n?/g, '\n');
  if (!raw.trim()) return container;

  const lines = raw.split('\n');
  let i = 0;

  while (i < lines.length) {
    const line = lines[i];
    const trimmed = line.trim();

    if (!trimmed) {
      i++;
      continue;
    }

    // Fenced code block
    if (trimmed.startsWith('```')) {
      const codeLines = [];
      i++;
      while (i < lines.length && !lines[i].trim().startsWith('```')) {
        codeLines.push(lines[i]);
        i++;
      }
      if (i < lines.length) i++; // skip closing ```
      container.appendChild(h('pre', { className: 'md-pre' }, h('code', null, codeLines.join('\n'))));
      continue;
    }

    // Horizontal rule
    if (/^(-{3,}|\*{3,}|_{3,})$/.test(trimmed)) {
      container.appendChild(h('hr', { className: 'md-hr' }));
      i++;
      continue;
    }

    // ATX Heading
    const headingMatch = trimmed.match(/^(#{1,4})\s+(.+)$/);
    if (headingMatch) {
      const level = Math.min(4, Math.max(2, headingMatch[1].length + 1)); // render # as h3/h4 inside bubbles
      const tag = `h${level}`;
      const el = h(tag, { className: 'md-heading' });
      appendInline(el, headingMatch[2]);
      container.appendChild(el);
      i++;
      continue;
    }

    // Markdown Table (header + separator + rows)
    if (isLikelyTableRow(line) && i + 1 < lines.length && isTableSeparator(lines[i + 1])) {
      const headerCells = splitTableRow(line);
      i += 2; // skip header and separator
      const rows = [];
      while (i < lines.length && lines[i].trim() && isLikelyTableRow(lines[i])) {
        if (!isTableSeparator(lines[i])) {
          rows.push(splitTableRow(lines[i]));
        }
        i++;
      }
      container.appendChild(buildTable(headerCells, rows));
      continue;
    }

    // Blockquote
    if (trimmed.startsWith('>')) {
      const qLines = [];
      while (i < lines.length && lines[i].trim().startsWith('>')) {
        qLines.push(lines[i].trim().replace(/^>\s?/, ''));
        i++;
      }
      const bq = h('blockquote', { className: 'md-quote' });
      qLines.forEach((ql, idx) => {
        if (idx > 0) bq.appendChild(document.createElement('br'));
        appendInline(bq, ql);
      });
      container.appendChild(bq);
      continue;
    }

    // Unordered list
    if (/^[-*•]\s+/.test(trimmed)) {
      const ul = h('ul', { className: 'md-list' });
      while (i < lines.length && /^[-*•]\s+/.test(lines[i].trim())) {
        const li = h('li');
        appendInline(li, lines[i].trim().replace(/^[-*•]\s+/, ''));
        ul.appendChild(li);
        i++;
      }
      container.appendChild(ul);
      continue;
    }

    // Ordered list
    if (/^\d+[.)]\s+/.test(trimmed)) {
      const ol = h('ol', { className: 'md-list md-ol' });
      while (i < lines.length && /^\d+[.)]\s+/.test(lines[i].trim())) {
        const li = h('li');
        appendInline(li, lines[i].trim().replace(/^\d+[.)]\s+/, ''));
        ol.appendChild(li);
        i++;
      }
      container.appendChild(ol);
      continue;
    }

    // Paragraph (gather consecutive plain lines until a block boundary)
    const pLines = [];
    while (
      i < lines.length &&
      lines[i].trim() &&
      !lines[i].trim().startsWith('```') &&
      !lines[i].trim().startsWith('>') &&
      !/^#{1,4}\s+/.test(lines[i].trim()) &&
      !/^[-*•]\s+/.test(lines[i].trim()) &&
      !/^\d+[.)]\s+/.test(lines[i].trim()) &&
      !/^(-{3,}|\*{3,}|_{3,})$/.test(lines[i].trim()) &&
      !(isLikelyTableRow(lines[i]) && i + 1 < lines.length && isTableSeparator(lines[i + 1]))
    ) {
      pLines.push(lines[i].trim());
      i++;
    }
    if (pLines.length) {
      const p = h('p', { className: 'md-p' });
      pLines.forEach((pl, idx) => {
        if (idx > 0) p.appendChild(document.createElement('br'));
        appendInline(p, pl);
      });
      container.appendChild(p);
    }
  }

  return container;
}
