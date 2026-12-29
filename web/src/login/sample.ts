// A server's answers about its login, for the tests of the App Decks' pages: off, as it is at first.

import type { LoginApi, LoginSection, LoginState } from './login';

const field = (key: string, label: string, kind: 'TEXT' | 'PASSWORD') => ({ key, label, kind, options: [] });

export const askSection: LoginSection = { heading: 'Ask for a login', text: 'Off.', fields: [field('name', "Owner's user name", 'TEXT'),
  field('new', 'Password', 'PASSWORD'), field('again', 'Password again', 'PASSWORD')], buttons: [{ id: 'on', label: 'Turn on' }] };

export const off: LoginState = { title: 'Login', in: true, who: '', place: '', sections: [askSection] };

export const shut = (name: string): LoginState => ({ title: `Log in to ${name}`, in: false, who: '', place: '', sections: [{ heading: '', text: '',
  fields: [field('name', 'User name', 'TEXT'), field('password', 'Password', 'PASSWORD')], buttons: [{ id: 'in', label: 'Log in' }] }] });

export const sampleLogin = (): LoginApi => ({
  login: () => Promise.resolve(off),
  press: () => Promise.reject(new Error('Not in this test.')),
});
