// DNS Dig's options and the command they make, as the desktop has them in DigOptions, DigCommand and
// CommandLines (dframework-dig-core and dframework-core). The labels, descriptions and order are the desktop's.
// No React here.

/** dig's own default timeout: the command only mentions +time when it differs. */
export const DEFAULT_TIMEOUT = 5;

/** The form's timeout, in seconds, as on the desktop. */
export const MIN_TIMEOUT = 1;
export const MAX_TIMEOUT = 30;

/** Record types offered in the form. */
export const TYPES = ['A', 'AAAA', 'MX', 'NS', 'TXT', 'CNAME', 'SOA', 'CAA', 'SRV', 'PTR', 'DS', 'DNSKEY', 'ANY'] as const;
export type RecordType = (typeof TYPES)[number];

/** An on/off option. {@link key} is the word the local API uses for it. */
export interface Flag {
  key: FlagKey;
  label: string;
  description: string;
  /** What it adds to the dig command. */
  args: string[];
}

export type FlagKey = 'short' | 'trace' | 'dnssec' | 'tcp' | 'answer-only' | 'no-recursion' | 'reverse';

export const FLAGS: Flag[] = [
  { key: 'short', label: 'Short', description: 'Print just the answers (+short)', args: ['+short'] },
  { key: 'trace', label: 'Trace', description: 'Follow delegation from the root servers down (+trace)', args: ['+trace'] },
  { key: 'dnssec', label: 'DNSSEC', description: 'Include DNSSEC signature records (+dnssec)', args: ['+dnssec'] },
  { key: 'tcp', label: 'TCP', description: 'Query over TCP instead of UDP (+tcp)', args: ['+tcp'] },
  { key: 'answer-only', label: 'Answer only', description: 'Show only the answer section (+noall +answer)', args: ['+noall', '+answer'] },
  { key: 'no-recursion', label: 'No recursion', description: 'Ask the server not to recurse (+norecurse)', args: ['+norecurse'] },
  { key: 'reverse', label: 'Reverse (-x)', description: 'Look up the name for an IP address (-x)', args: ['-x'] },
];

/** The public DNS servers in the Server menu, for Local dig: label, then address ('' is the system resolver). */
export const SERVERS: [string, string][] = [
  ['System resolver', ''],
  ['Cloudflare  1.1.1.1', '1.1.1.1'],
  ['Google  8.8.8.8', '8.8.8.8'],
  ['Quad9  9.9.9.9', '9.9.9.9'],
  ['OpenDNS  208.67.222.222', '208.67.222.222'],
];

/** Everything that decides the lookup. */
export interface DigOptions {
  name: string;
  type: RecordType;
  /** For Local dig: the server to ask, or '' for the system resolver. */
  server: string;
  flags: FlagKey[];
  timeout: number;
}

export const DEFAULT_OPTIONS: DigOptions = { name: '', type: 'A', server: '', flags: [], timeout: DEFAULT_TIMEOUT };

export function has(options: DigOptions, flag: FlagKey): boolean {
  return options.flags.includes(flag);
}

/** The dig command, program first, as DigCommand.arguments builds it. */
export function commandArguments(options: DigOptions): string[] {
  const args = ['dig'];
  if (options.server.trim() !== '') {
    args.push('@' + options.server.trim());
  }
  if (has(options, 'reverse')) {
    args.push('-x', options.name.trim());
  } else {
    args.push(options.name.trim(), options.type);
  }
  for (const flag of FLAGS) {
    if (flag.key === 'reverse' || !has(options, flag.key)) {
      continue;
    }
    // +short already prints only the answers, so "answer only" would add nothing.
    if (flag.key === 'answer-only' && has(options, 'short')) {
      continue;
    }
    args.push(...flag.args);
  }
  if (options.timeout !== DEFAULT_TIMEOUT) {
    args.push('+time=' + options.timeout);
  }
  return args;
}

// ~ and ^ are fine inside a word (HEAD~1) but a shell treats them specially at the start. As CommandLines.
const SAFE = /^[A-Za-z0-9@%+=:,./_-][A-Za-z0-9@%+=:,./_^~-]*$/;

/** Quotes one argument for a POSIX shell, if it needs it, as CommandLines.quote does. */
export function quote(arg: string): string {
  return arg !== '' && SAFE.test(arg) ? arg : "'" + arg.replaceAll("'", "'\\''") + "'";
}

/** The command as it would be typed in a terminal, as CommandLines.display writes it. */
export function display(args: string[]): string {
  return args.map(quote).join(' ');
}

/** The command for the preview. "NAME" stands in until a name is typed, as in DigReport.preview. */
export function preview(options: DigOptions): string {
  const named = options.name.trim() === '' ? { ...options, name: 'NAME' } : options;
  return display(commandArguments(named));
}
