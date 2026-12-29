// An App Deck's online help, beside its screen: the same words as the desktop's, which the server sends. See DeckHelp.java.

import { useEffect, useRef, useState, type ReactNode } from 'react';
import type { Block, HelpPages, Inline } from './help';
import './help.css';

type Page = 'topics' | 'guide';

/** How the help's links to the User Guide's chapter start. */
const GUIDE_LINK = 'guide#';

export interface HelpPanelProps {
  /** The App Deck's name. */
  name: string;
  load: () => Promise<HelpPages>;
  onClose: () => void;
}

export function HelpPanel({ name, load, onClose }: HelpPanelProps) {
  const [pages, setPages] = useState<HelpPages | null>(null);
  const [problem, setProblem] = useState('');
  const [page, setPage] = useState<Page>('topics');
  /** The heading to go to, once its page is shown. */
  const [target, setTarget] = useState({ anchor: '' });
  const text = useRef<HTMLDivElement>(null);
  const first = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    first.current?.focus();
    load().then(setPages, (e: Error) => setProblem(e.message));
  }, [load]);

  useEffect(() => {
    if (text.current) {
      const heading = Array.from(text.current.querySelectorAll<HTMLElement>('[data-anchor]'))
        .find((each) => each.dataset.anchor === target.anchor);
      text.current.scrollTop = heading ? heading.offsetTop - text.current.offsetTop : 0;
    }
  }, [target, page]);

  const follow = (to: string) => {
    if (to.startsWith(GUIDE_LINK)) {
      setPage('guide');
      setTarget({ anchor: to.slice(GUIDE_LINK.length) });
    } else if (to.startsWith('#')) {
      setTarget({ anchor: to.slice(1) });
    }
  };
  const turn = (to: Page) => {
    setPage(to);
    setTarget({ anchor: '' });
  };

  const words = (inlines: Inline[]): ReactNode => inlines.map((each, i) => {
    switch (each.kind) {
      case 'text': return each.text;
      case 'code': return <code key={i}>{each.text}</code>;
      case 'strong': return <strong key={i}>{words(each.children)}</strong>;
      case 'emphasis': return <em key={i}>{words(each.children)}</em>;
      case 'link': return <button key={i} type="button" className="deck-link" onClick={() => follow(each.to)}>{words(each.children)}</button>;
      case 'break': return <br key={i} />;
    }
  });
  const block = (each: Block, i: number): ReactNode => {
    switch (each.kind) {
      case 'heading': {
        const Heading = each.level === 1 ? 'h2' : each.level === 2 ? 'h3' : 'h4';
        return <Heading key={i} data-anchor={each.anchor}>{words(each.text)}</Heading>;
      }
      case 'paragraph': return <p key={i}>{words(each.text)}</p>;
      case 'list': {
        const List = each.ordered ? 'ol' : 'ul';
        return <List key={i}>{each.items.map((item, n) => <li key={n}>{words(item.text)}{item.lists.map(block)}</li>)}</List>;
      }
      case 'code': return <pre key={i}>{each.text}</pre>;
      case 'table': return (
        <table key={i}>
          <thead><tr>{each.header.map((cell, n) => <th key={n}>{words(cell)}</th>)}</tr></thead>
          <tbody>{each.rows.map((row, r) => <tr key={r}>{row.map((cell, n) => <td key={n}>{words(cell)}</td>)}</tr>)}</tbody>
        </table>
      );
      case 'rule': return <hr key={i} />;
    }
  };

  const blocks = pages ? pages[page] : [];
  const headings = blocks.filter((each) => each.kind === 'heading').filter((each) => each.level === 2 || each.level === 3);
  const plain = (inlines: Inline[]): string => inlines.map((each) =>
    'text' in each ? each.text : 'children' in each ? plain(each.children) : ' ').join('');

  return (
    <section className="deck-help" role="dialog" aria-label={pages?.title ?? `${name} Help`} onKeyDown={(e) => {
      if (e.key === 'Escape') {
        onClose();
      }
    }}>
      <div className="deck-help-top">
        <button ref={first} type="button" aria-pressed={page === 'topics'} onClick={() => turn('topics')}>{pages?.title ?? `${name} Help`}</button>
        <button type="button" aria-pressed={page === 'guide'} onClick={() => turn('guide')}>{pages?.guideTitle ?? 'User Guide'}</button>
        <button type="button" className="deck-help-close" onClick={onClose}>Close</button>
      </div>
      <label className="deck-help-go">Go to
        <select value="" onChange={(e) => setTarget({ anchor: e.target.value })}>
          <option value="" disabled>Choose a topic</option>
          {headings.map((each) => (
            <option key={each.anchor} value={each.anchor}>{(each.level === 3 ? '\u00a0\u00a0\u00a0' : '') + plain(each.text)}</option>
          ))}
        </select>
      </label>
      <div className="deck-help-text" ref={text} tabIndex={0}>
        {problem ? <p role="alert">{problem}</p> : pages ? blocks.map(block) : <p>Opening…</p>}
      </div>
    </section>
  );
}
