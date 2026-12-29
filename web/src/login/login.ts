// An App Deck's optional login, as its server describes it (LoginDesk.java): what's on each screen, and what a button did.
// The rules and the words are the server's, and the same as the desktop's.

export interface LoginOption { id: string; label: string }
export interface LoginField { key: string; label: string; kind: 'TEXT' | 'PASSWORD' | 'CHOICE'; options: LoginOption[] }
export interface LoginSection { heading: string; text: string; fields: LoginField[]; buttons: LoginOption[] }

/** The login, or the Login window. */
export interface LoginState {
  title: string;
  /** Whether the App Deck may be used. If not, these sections are the login. */
  in: boolean;
  /** Such as "Dana (Owner)", or empty. */
  who: string;
  /** Whose work it is: empty for the owner's, which is also what there is without a login. */
  place: string;
  sections: LoginSection[];
}

/** What came of pressing a button, and what to show now. */
export interface LoginSaid extends LoginState { what: 'STAY' | 'IN' | 'OUT'; message: string; bad: boolean }

export interface LoginApi {
  login(): Promise<LoginState>;
  press(button: string, typed: Record<string, string>): Promise<LoginSaid>;
}

const ENDED = 'dframework-login-ended';

/** Says that the server wants a login now, so that the page asks for one. */
export function loginEnded(status: number): void {
  if (status === 401) {
    window.dispatchEvent(new Event(ENDED));
  }
}

export function onLoginEnded(run: () => void): () => void {
  window.addEventListener(ENDED, run);
  return () => window.removeEventListener(ENDED, run);
}

/** Asks a server. The header is the one its changes need. */
export function loginApi(name: string, base: string, header: Record<string, string>): LoginApi {
  const ask = async <T,>(init: RequestInit): Promise<T> => {
    let response: Response;
    try {
      response = await fetch(`${base}login`, { credentials: 'same-origin', ...init });
    } catch {
      throw new Error(`${name}'s server isn't answering. Is it still running?`);
    }
    const answer = await response.json() as T & { error?: string };
    if (!response.ok) {
      throw new Error(answer.error ?? `The server said ${response.status}.`);
    }
    return answer;
  };
  return {
    login: () => ask({}),
    press: (button, typed) => ask({ method: 'POST', headers: header, body: JSON.stringify({ button, typed }) }),
  };
}
