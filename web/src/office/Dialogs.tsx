// Office's windows: questions and messages, a link, the page, and a name to save under.

import { useState, type ReactNode } from 'react';
import type { Info, PageSetup } from './api';
import { canChoose } from '../core/saving';
import { bare, ENDINGS, LABELS, type AnyKind } from './files';

export function Dialog({ title, onCancel, onSubmit, children }: { title: string; onCancel: () => void; onSubmit?: () => void; children: ReactNode }) {
  return (
    <div className="verba-veil" onKeyDown={(e) => {
      e.stopPropagation();
      if (e.key === 'Escape') {
        onCancel();
      }
    }}>
      <form className="verba-window" role="dialog" aria-modal="true" aria-label={title} onSubmit={(e) => {
        e.preventDefault();
        onSubmit?.();
      }}>
        <h2>{title}</h2>
        {children}
      </form>
    </div>
  );
}

export function Buttons({ yes, onCancel }: { yes: string; onCancel: () => void }) {
  return (
    <div className="verba-buttons">
      <button type="submit">{yes}</button>
      <button type="button" onClick={onCancel}>Cancel</button>
    </div>
  );
}

/** The first answer is what Enter does, and Escape is the last. */
export function Ask({ title, words, answers, onAnswer }: { title: string; words: string; answers: string[]; onAnswer: (answer: string) => void }) {
  return (
    <Dialog title={title} onCancel={() => onAnswer(answers[answers.length - 1])}>
      <p>{words}</p>
      <div className="verba-buttons">
        {answers.map((answer, i) => <button key={answer} type="button" autoFocus={i === 0} onClick={() => onAnswer(answer)}>{answer}</button>)}
      </div>
    </Dialog>
  );
}

export function LinkDialog({ words, address, onDone }: { words: string; address: string; onDone: (link: { words: string; address: string } | null) => void }) {
  const [link, setLink] = useState({ words, address });
  return (
    <Dialog title="Link" onCancel={() => onDone(null)} onSubmit={() => onDone(link)}>
      <label className="verba-row">Words <input type="text" value={link.words} onChange={(e) => setLink({ ...link, words: e.target.value })} /></label>
      <label className="verba-row">Address <input type="text" autoFocus value={link.address} placeholder="example.com, or me@example.com"
        onChange={(e) => setLink({ ...link, address: e.target.value })} /></label>
      <p className="muted">Leave the address empty to take the link off.</p>
      <Buttons yes="OK" onCancel={() => onDone(null)} />
    </Dialog>
  );
}

const SIDES = ['Top', 'Bottom', 'Left', 'Right'];

/** @param more what else there is to choose, below the margins */
export function PageDialog({ info, was, more, onDone }: { info: Info; was: Pick<PageSetup, 'paper' | 'sideways' | 'margins'>; more?: ReactNode; onDone: (page: { paper: string; sideways: boolean; margins: number[] } | null) => void }) {
  const [page, setPage] = useState({ paper: was.paper, sideways: was.sideways });
  const [typed, setTyped] = useState(was.margins.map(String));
  return (
    <Dialog title="Page Setup" onCancel={() => onDone(null)} onSubmit={() => onDone({ ...page, margins: typed.map(Number) })}>
      <label className="verba-row">Paper
        <select autoFocus value={page.paper} onChange={(e) => setPage({ ...page, paper: e.target.value })}>
          {!was.paper && <option value="">As it is</option>}
          {info.papers.map((paper) => <option key={paper.id} value={paper.id}>{paper.label}</option>)}
        </select>
      </label>
      <label className="verba-row">Sideways <input type="checkbox" checked={page.sideways} onChange={(e) => setPage({ ...page, sideways: e.target.checked })} /></label>
      {SIDES.map((side, i) => (
        <label key={side} className="verba-row">{side} margin
          <span><input type="number" min={0} max={20} step="any" required value={typed[i]}
            onChange={(e) => setTyped(typed.map((each, j) => j === i ? e.target.value : each))} /> cm</span>
        </label>
      ))}
      {more}
      <Buttons yes="OK" onCancel={() => onDone(null)} />
    </Dialog>
  );
}

/** For a browser that saves to its downloads folder, and doesn't ask for a name. */
export function NameDialog({ name, kind, kinds, onDone }: { name: string; kind: AnyKind; kinds: AnyKind[]; onDone: (name: string | null) => void }) {
  const [typed, setTyped] = useState(bare(name, kind));
  const [as, setAs] = useState(kind);
  return (
    <Dialog title="Save As" onCancel={() => onDone(null)} onSubmit={() => typed.trim() && onDone(bare(typed.trim(), as) + ENDINGS[as])}>
      <label className="verba-row">Name <input type="text" required autoFocus value={typed} onFocus={(e) => e.target.select()} onChange={(e) => setTyped(e.target.value)} /></label>
      <label className="verba-row">Kind
        <select value={as} onChange={(e) => setAs(e.target.value as AnyKind)}>
          {kinds.map((each) => <option key={each} value={each}>{LABELS[each]}</option>)}
        </select>
      </label>
      <p className="muted">{canChoose() ? 'Next, choose where it goes.' : "It goes in your browser's downloads folder."}</p>
      <Buttons yes={canChoose() ? 'Next…' : 'Save'} onCancel={() => onDone(null)} />
    </Dialog>
  );
}
