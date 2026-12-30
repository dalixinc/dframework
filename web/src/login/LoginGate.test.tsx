import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import { useEffect, useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { LoginGate, useLogin } from './LoginGate';
import { loginEnded, type LoginSaid, type LoginState } from './login';
import { off, shut } from './sample';

afterEach(cleanup);
beforeEach(() => localStorage.clear());

const owner: LoginState = { title: 'Login', in: true, who: 'Dana (Owner)', place: '', sections: [
  { heading: '', text: 'Logged in as Dana (Owner).', fields: [], buttons: [{ id: 'out', label: 'Log out' }] },
  { heading: 'Ask for a login', text: 'On.', fields: [], buttons: [{ id: 'off', label: 'Turn off' }] }] };
const sam: LoginState = { ...owner, who: 'Sam (User)', place: 'sams' };

const made = vi.fn();
const mayLeave = vi.fn(() => Promise.resolve(true));

/** Something with work in it, which is lost if it's made again. */
function Work() {
  const login = useLogin();
  const [work, setWork] = useState('');
  useEffect(() => { made(); }, []);
  login.leaving.current = mayLeave;
  return <><input aria-label="Work" value={work} onChange={(e) => setWork(e.target.value)} />
    <button type="button" onClick={login.show}>Login…</button><i>{login.who}</i></>;
}

function start(first: LoginState) {
  let now = first;
  const next: (LoginState | LoginSaid)[] = [];
  const press = vi.fn((_button: string, _typed: Record<string, string>) => {
    now = next.shift() ?? now;
    return Promise.resolve({ what: 'STAY', message: '', bad: false, ...now } as LoginSaid);
  });
  const api = { logoUrl: 'logo.png', help: () => Promise.resolve({ title: 'Sketch Help', guideTitle: 'User Guide', topics: [], guide: [] }),
    login: vi.fn(() => Promise.resolve(now)), press };
  render(<LoginGate name="Sketch" api={api} prefsKey="sketch"><Work /></LoginGate>);
  return { api, press, next, set: (state: LoginState) => { now = state; } };
}
const type = (label: string, value: string) => fireEvent.change(screen.getByLabelText(label), { target: { value } });
const click = (name: string) => act(async () => { fireEvent.click(screen.getByRole('button', { name })); });

describe('LoginGate', () => {
  beforeEach(() => { made.mockClear(); mayLeave.mockClear(); mayLeave.mockResolvedValue(true); });

  it('opens straight away with the login off', async () => {
    start(off);
    expect(await screen.findByLabelText('Work')).toBeTruthy();
    expect(screen.queryByLabelText('Password')).toBeNull();
  });

  it('asks first when it must, with nothing of the App Deck behind it, and has the help', async () => {
    const { press, next } = start(shut('Sketch'));
    expect(await screen.findByRole('heading', { name: 'Log in to Sketch' })).toBeTruthy();
    expect(made).not.toHaveBeenCalled();
    await act(async () => { /* the page listens for keys a moment after it's drawn */ });
    await act(async () => { fireEvent.keyDown(window, { key: 'F1' }); });
    expect(await screen.findByRole('dialog', { name: 'Sketch Help' }, { timeout: 4000 })).toBeTruthy();

    type('User name', 'Sam');
    type('Password', 'wrong');
    next.push({ ...shut('Sketch'), what: 'STAY', message: "That user name and password don't match.", bad: true });
    await click('Log in');
    expect(press).toHaveBeenLastCalledWith('in', { name: 'Sam', password: 'wrong' });
    expect(screen.getByRole('status').textContent).toContain("don't match");
    expect((screen.getByLabelText('Password') as HTMLInputElement).value).toBe('');
    expect((screen.getByLabelText('User name') as HTMLInputElement).value).toBe('Sam');
    next.push(sam);
    await click('Log in');
    expect(screen.getByText('Sam (User)')).toBeTruthy();
  });

  it('keeps the work when the login is turned on and off', async () => {
    const { press, next } = start(off);
    fireEvent.change(await screen.findByLabelText('Work'), { target: { value: 'mine' } });
    await click('Login…');
    type("Owner's user name", 'Dana');
    type('Password', 'correct horse');
    type('Password again', 'correct horse');
    next.push(owner, off);
    await click('Turn on');
    expect(press).toHaveBeenLastCalledWith('on', { name: 'Dana', new: 'correct horse', again: 'correct horse' });
    await click('Turn off');
    expect((screen.getByLabelText('Work') as HTMLInputElement).value).toBe('mine');
    expect(made).toHaveBeenCalledTimes(1);
  });

  it('asks again when the login ends, keeping the work for the same person only', async () => {
    const { next, set } = start(sam);
    fireEvent.change(await screen.findByLabelText('Work'), { target: { value: 'mine' } });
    const ended = async () => {
      set(shut('Sketch'));
      await act(async () => loginEnded(401));
      expect(document.querySelector('.login-inside')?.hasAttribute('hidden')).toBe(true);
      type('User name', 'x');
    };
    await ended();
    next.push(sam);
    await click('Log in');
    expect((screen.getByLabelText('Work') as HTMLInputElement).value).toBe('mine');
    await ended();
    next.push(owner);
    await click('Log in');
    expect((screen.getByLabelText('Work') as HTMLInputElement).value).toBe('');
  });

  it('logs out only once the work can go', async () => {
    const { press, next } = start(sam);
    await screen.findByLabelText('Work');
    mayLeave.mockResolvedValue(false);
    await click('Login…');
    await click('Log out');
    expect(press).not.toHaveBeenCalled();
    mayLeave.mockResolvedValue(true);
    next.push({ ...shut('Sketch'), what: 'OUT', message: '', bad: false });
    await click('Login…');
    await click('Log out');
    expect(screen.queryByLabelText('Work')).toBeNull();
    expect(screen.getByRole('heading', { name: 'Log in to Sketch' })).toBeTruthy();
  });
});
