// DNumeri's forms: how to read a CSV file, what to sort by, a sheet's name, and the page.

import { useEffect, useState } from 'react';
import type { Action, Info } from './api';
import type { BookInfo, BookPage, CsvForm, Looked, Sortable } from './books';
import { Buttons, Dialog, PageDialog } from './Dialogs';
import { letters } from './sight';

const SEPARATORS = [['COMMA', 'Comma ,'], ['SEMICOLON', 'Semicolon ;'], ['TAB', 'Tab'], ['BAR', 'Bar |']];
const LONGEST = 30;

/** How to read a CSV file, with its first rows as they'd be. */
export function CsvDialog({ name, info, guess, look, onDone }: {
  name: string; info: BookInfo; guess: Looked; look: (form: CsvForm) => Promise<Looked>; onDone: (form: CsvForm | null) => void;
}) {
  const [form, setForm] = useState<CsvForm>({ separator: guess.separator ?? 'COMMA', encoding: Math.max(0, guess.encoding ?? 0), numbers: true, decimal: 'POINT', dates: 'TEXT' });
  const [shown, setShown] = useState(guess);
  const [problem, setProblem] = useState('');
  const { separator, encoding } = form;
  useEffect(() => {
    let late = false;
    look({ separator, encoding, numbers: true, decimal: 'POINT', dates: 'TEXT' }).then((now) => {
      if (!late) {
        setShown(now);
        setProblem(now.damaged ? "Some characters can't be read this way. Try another encoding." : '');
      }
    }, (e: Error) => {
      if (!late) {
        setShown({ kind: 'CSV', rows: [] });
        setProblem(e.message);
      }
    });
    return () => { late = true; };
  }, [look, separator, encoding]);
  const rows = shown.rows ?? [];
  const wide = Math.max(1, ...rows.map((row) => row.length));
  const list = (label: string, value: string, all: string[][], set: (value: string) => void, off = false) => (
    <label className="verba-row">{label}
      <select value={value} disabled={off} onChange={(e) => set(e.target.value)}>
        {all.map(([id, words]) => <option key={id} value={id}>{words}</option>)}
      </select>
    </label>
  );
  return (
    <Dialog title={`Open ${name}`} onCancel={() => onDone(null)} onSubmit={() => onDone(form)}>
      {list('Between the values', separator, SEPARATORS, (now) => setForm({ ...form, separator: now }))}
      {list('Text encoding', String(encoding), info.encodings.map((each, i) => [String(i), each]), (now) => setForm({ ...form, encoding: Number(now) }))}
      {list('Read values as', form.numbers ? 'yes' : 'no', [['yes', "Numbers and dates, where that's plain"], ['no', 'Text, just as it is in the file']],
        (now) => setForm({ ...form, numbers: now === 'yes' }))}
      {list('In a decimal', form.decimal, [['POINT', 'A point, as in 1.5'], ['COMMA', 'A comma, as in 1,5']], (now) => setForm({ ...form, decimal: now }), !form.numbers)}
      {list('Dates such as 3/4/2026', form.dates, [['TEXT', 'Leave them as text'], ['DAY_FIRST', 'The day is first'], ['MONTH_FIRST', 'The month is first']],
        (now) => setForm({ ...form, dates: now }), !form.numbers)}
      <div className="numeri-preview" role="region" aria-label="The first rows" tabIndex={0}>
        <table>
          <thead><tr>{Array.from({ length: wide }, (_, i) => <th key={i}>{letters(i)}</th>)}</tr></thead>
          <tbody>{rows.map((row, i) => <tr key={i}>{Array.from({ length: wide }, (_, j) => <td key={j}>{row[j] ?? ''}</td>)}</tr>)}</tbody>
        </table>
      </div>
      <p role="status">{problem}</p>
      <Buttons yes="Open" onCancel={() => onDone(null)} />
    </Dialog>
  );
}

/** Up to three columns to sort by. */
export function SortDialog({ of, onDone }: { of: Sortable; onDone: (sort: Action | null) => void }) {
  const [by, setBy] = useState([{ which: 0, down: false }, { which: -1, down: false }, { which: -1, down: false }]);
  const [heading, setHeading] = useState(false);
  const left = of.area?.[1] ?? 0;
  const set = (i: number, now: Partial<{ which: number; down: boolean }>) => setBy(by.map((each, j) => i === j ? { ...each, ...now } : each));
  return (
    <Dialog title={`Sort ${of.name}`} onCancel={() => onDone(null)} onSubmit={() => onDone({
      do: 'sort', heading, by: by.filter((each) => each.which >= 0).map((each) => ({ column: left + each.which, down: each.down })),
    })}>
      {by.map((each, i) => (
        <div key={i} className="verba-row">
          <span>{i ? 'and then by' : 'Sort by'}</span>
          <span>
            <select autoFocus={i === 0} aria-label={`Column ${i + 1} to sort by`} value={each.which} onChange={(e) => set(i, { which: Number(e.target.value) })}>
              {i > 0 && <option value={-1}>(nothing more)</option>}
              {(of.headings ?? []).map((words, c) => (
                <option key={c} value={c}>Column {letters(left + c)}{words.trim() && `, ${words.length > LONGEST ? `${words.slice(0, LONGEST)}…` : words}`}</option>
              ))}
            </select>{' '}
            <select aria-label={`Which way for column ${i + 1}`} value={each.down ? 'down' : 'up'} onChange={(e) => set(i, { down: e.target.value === 'down' })}>
              <option value="up">Smallest first, or A to Z</option>
              <option value="down">Largest first, or Z to A</option>
            </select>
          </span>
        </div>
      ))}
      <label className="numeri-tick"><input type="checkbox" checked={heading} onChange={(e) => setHeading(e.target.checked)} /> The first row is a heading, and stays at the top</label>
      <Buttons yes="Sort" onCancel={() => onDone(null)} />
    </Dialog>
  );
}

export function SheetDialog({ name, onDone }: { name: string; onDone: (name: string | null) => void }) {
  const [typed, setTyped] = useState(name);
  return (
    <Dialog title="Rename Sheet" onCancel={() => onDone(null)} onSubmit={() => onDone(typed)}>
      <label className="verba-row">The sheet's name <input type="text" autoFocus required value={typed} onFocus={(e) => e.target.select()} onChange={(e) => setTyped(e.target.value)} /></label>
      <Buttons yes="OK" onCancel={() => onDone(null)} />
    </Dialog>
  );
}

export function BookPageDialog({ info, was, onDone }: { info: Info; was: BookPage; onDone: (page: BookPage | null) => void }) {
  const [fit, setFit] = useState(was.fit);
  const [lines, setLines] = useState(was.lines);
  return (
    <PageDialog info={info} was={was} onDone={(page) => onDone(page && { ...page, fit, lines })} more={<>
      <label className="numeri-tick"><input type="checkbox" checked={fit} onChange={(e) => setFit(e.target.checked)} /> Make it small enough for every column to fit on a page</label>
      <label className="numeri-tick"><input type="checkbox" checked={lines} onChange={(e) => setLines(e.target.checked)} /> Print the lines between the cells</label>
    </>} />
  );
}
