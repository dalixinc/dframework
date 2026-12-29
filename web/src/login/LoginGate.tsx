// The optional login of an App Deck's page: it asks for one before the App Deck opens, if there has to be one, and again if
// the login ends. It also has the Login window, for the App Deck's Outlook bar. Every App Deck's page can use it.

import { createContext, Fragment, useCallback, useContext, useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { loadPrefs } from '../core/prefs';
import { HelpPanel } from '../help/HelpPanel';
import { HELP_HINT, useHelp, type HelpPages } from '../help/help';
import { onLoginEnded, type LoginApi, type LoginSaid, type LoginSection, type LoginState } from './login';
import './login.css';

interface Login {
  /** Who is logged in, such as "Dana (Owner)", or empty. */
  who: string;
  /** Whether the App Deck is out of sight, behind the login. */
  shut: boolean;
  /** Opens the Login window. */
  show(): void;
  /** Set to what must be true before someone logs out, such as that their work is saved. */
  leaving: { current: (() => Promise<boolean>) | null };
}

const Context = createContext<Login>({ who: '', shut: false, show: () => { /* no login here */ }, leaving: { current: null } });

/** The login, for the App Deck inside a LoginGate. */
export const useLogin = () => useContext(Context);

interface Props {
  name: string;
  api: LoginApi & { logoUrl: string; help(): Promise<HelpPages> };
  /** Where the App Deck keeps its theme. */
  prefsKey: string;
  children: ReactNode;
}

export function LoginGate({ name, api, prefsKey, children }: Props) {
  const [state, setState] = useState<LoginState | null>(null);
  const [problem, setProblem] = useState('');
  const [open, setOpen] = useState(false);
  /** Whose work is on the page. It stays there, out of sight, while the same person logs in again. */
  const [place, setPlace] = useState<string | null>(null);
  const leaving = useRef<(() => Promise<boolean>) | null>(null);
  const shut = state !== null && !state.in;

  const take = useCallback((now: LoginState) => {
    setState(now);
    setProblem('');
    if (now.in) {
      // With the login turned off, whoever was here goes on with what they have open.
      setPlace((was) => now.who || was === null ? now.place : was);
    }
  }, []);
  const look = useCallback(() => api.login().then(take, (e: Error) => setProblem(e.message)), [api, take]);

  useEffect(() => {
    document.documentElement.dataset.theme = loadPrefs(undefined, prefsKey).theme;
    void look();
    return onLoginEnded(() => void look());
  }, [look, prefsKey]);

  const press = async (button: string, typed: Record<string, string>): Promise<LoginSaid | null> => {
    if (button === 'out') {
      setOpen(false);   // the App Deck may have something to ask
      if (leaving.current && !await leaving.current()) {
        return null;
      }
      setPlace(null);   // the App Deck goes while its last requests are still allowed
    }
    let said: LoginSaid;
    try {
      said = await api.press(button, typed);
    } catch (e) {
      await look();
      throw e;
    }
    take(said);
    if (!said.in) {
      setOpen(false);
    }
    return said;
  };

  if (!state) {
    return problem
      ? <div className="login-page" role="alert"><p className="problem">{problem}</p>
          <button type="button" onClick={() => void look()}>Try again</button></div>
      : <p className="login-page" role="status">Starting…</p>;
  }
  return (
    <Context.Provider value={{ who: state.who, shut, show: () => setOpen(true), leaving }}>
      {place !== null && <div className="login-inside" hidden={shut} inert={shut}><Fragment key={place}>{children}</Fragment></div>}
      {shut && <LoginScreen name={name} api={api} state={state} problem={problem} press={press} />}
      {!shut && open && <LoginWindow state={state} press={press} onClose={() => setOpen(false)} />}
    </Context.Provider>
  );
}

type Press = (button: string, typed: Record<string, string>) => Promise<LoginSaid | null>;

function LoginScreen({ name, api, state, problem, press }: { name: string; api: Props['api']; state: LoginState; problem: string; press: Press }) {
  const help = useHelp();
  useEffect(() => {
    const before = document.title;
    document.title = `${state.title} - ${name}`;
    return () => { document.title = before; };
  }, [state.title, name]);
  return (
    <main className="login-page" onKeyDown={(e) => e.stopPropagation()} onPaste={(e) => e.stopPropagation()}>
      <div className="login-box">
        <img src={api.logoUrl} width={260} alt="Image 7 Synthetics" />
        <h1>{state.title}</h1>
        <Sections sections={state.sections} press={press} first={problem} />
        <button type="button" title={HELP_HINT} onClick={help.show}>Help</button>
      </div>
      {help.open && <HelpPanel name={name} load={api.help} onClose={help.close} />}
    </main>
  );
}

function LoginWindow({ state, press, onClose }: { state: LoginState; press: Press; onClose: () => void }) {
  const box = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const before = document.activeElement;
    if (!box.current?.contains(before)) {
      box.current?.querySelector<HTMLElement>('input, select, button')?.focus();
    }
    return () => {
      if (before instanceof HTMLElement && before.isConnected) {
        before.focus();
      }
    };
  }, []);
  return (
    <div className="login-veil" onPaste={(e) => e.stopPropagation()} onKeyDown={(e) => {
      e.stopPropagation();   // these keys aren't for the App Deck behind it
      if (e.key === 'Escape') {
        onClose();
      }
    }}>
      <div ref={box} className="login-box" role="dialog" aria-modal="true" aria-label={state.title}>
        <h2>{state.title}</h2>
        <Sections sections={state.sections} press={press} />
        <div className="login-buttons"><button type="button" onClick={onClose}>Close</button></div>
      </div>
    </div>
  );
}

function Sections({ sections, press, first = '' }: { sections: LoginSection[]; press: Press; first?: string }) {
  const [said, setSaid] = useState({ message: first, bad: true });
  const [round, setRound] = useState(0);
  const [busy, setBusy] = useState(false);
  const alive = useRef(true);
  useEffect(() => {
    alive.current = true;
    return () => { alive.current = false; };
  }, []);

  const run = async (button: string, form: HTMLFormElement) => {
    if (busy) {
      return;
    }
    const typed: Record<string, string> = {};
    new FormData(form).forEach((value, key) => { typed[key] = String(value); });
    setBusy(true);
    let now = { message: '', bad: false };
    try {
      now = await press(button, typed) ?? now;
    } catch (e) {
      now = { message: (e as Error).message, bad: true };
    }
    if (alive.current) {
      setBusy(false);
      setSaid({ message: now.message, bad: now.bad });
      if (now.bad) {
        form.querySelectorAll<HTMLInputElement>('input[type=password]').forEach((box) => { box.value = ''; });
      } else {
        setRound((n) => n + 1);   // what was typed is done with
      }
    }
  };

  return (
    <>
      <p className={said.bad ? 'login-said problem' : 'login-said'} role="status">{said.message}</p>
      {sections.map((section) => (
        <form key={`${round} ${section.heading} ${section.buttons[0]?.id ?? ''}`} className="login-section" onSubmit={(e: FormEvent<HTMLFormElement>) => {
          e.preventDefault();
          const button = (e.nativeEvent as SubmitEvent).submitter as HTMLButtonElement | null;
          const id = button?.value || section.buttons[0]?.id;
          if (id) {
            void run(id, e.currentTarget);
          }
        }}>
          {section.heading && <h3>{section.heading}</h3>}
          {section.text && <p>{section.text}</p>}
          {section.fields.map((field) => (
            <label key={field.key}>{field.label}
              {field.kind === 'CHOICE'
                ? <select name={field.key}>{field.options.map((o) => <option key={o.id} value={o.id}>{o.label}</option>)}</select>
                : <input name={field.key} type={field.kind === 'PASSWORD' ? 'password' : 'text'}
                    autoComplete={field.kind === 'TEXT' ? 'username' : field.key === 'password' ? 'current-password' : 'new-password'} />}
            </label>
          ))}
          {section.buttons.length > 0 && (
            <div className="login-buttons">
              {section.buttons.map((b) => <button key={b.id} type="submit" value={b.id} disabled={busy}>{b.label}</button>)}
            </div>
          )}
        </form>
      ))}
    </>
  );
}
