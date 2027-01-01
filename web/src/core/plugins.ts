// The desktop plugins the web app knows by name. On the desktop each plugin describes itself from its jar
// (the *Info classes in each plugin's core module); the browser can't load those, so V1 keeps this short copy.
// In V2 the Java service can send it instead.

export interface KnownPlugin {
  id: string;
  name: string;
  /** Its icon's id in Erin's packs. */
  iconId: string;
  description: string;
}

export const KNOWN_PLUGINS: KnownPlugin[] = [
  { id: 'com.dframework.dig', name: 'DNS Dig', iconId: 'dns-dig',
    description: 'Look up DNS records with dig, and see exactly what runs.' },
  { id: 'com.dframework.git', name: 'Git Browser', iconId: 'git-browser',
    description: 'Explore a git repository, read-only, and see every command that runs.' },
  { id: 'com.dframework.time', name: 'Time in Java', iconId: 'time-in-java',
    description: "Why time is hard: Java's date and time APIs from 1996 to today, then GPS and Einstein, run live." },
  { id: 'com.dframework.apps', name: 'App Manager', iconId: 'app-manager',
    description: "See the apps and services you're running, and quit, restart or reset one that's misbehaving." },
  { id: 'com.dframework.serve', name: 'D Server', iconId: 'd-server',
    description: 'Serve a folder over HTTP, watch the requests arrive, and see the jwebserver command that does the same.' },
  { id: 'com.dframework.ports', name: 'Port Watch', iconId: 'port-watch',
    description: "See which programs are listening on which ports, who they're talking to, and which app each belongs to." },
  { id: 'com.dframework.certs', name: 'Certificate Inspector', iconId: 'certificate-inspector',
    description: "See a server's whole TLS certificate chain: who it's for, who signed what, and when each certificate expires." },
  { id: 'com.dframework.os', name: 'OS Commander', iconId: 'os-commander',
    description: "See what's in this computer, what it's doing and what's gone wrong, with the command behind every answer." },
  { id: 'com.dframework.sig', name: 'Signature Manager', iconId: 'shield',
    description: "Check a download's hash or its GPG signature, and see the keys on this computer's GPG keyring." },
  { id: 'com.dframework.connectors', name: 'Connectors Demo', iconId: 'database',
    description: 'Try a SQL connector and a REST API connector: query a sample SQLite database (or a MySQL or '
      + 'PostgreSQL server), and call a sample API that runs on this computer.' },
  { id: 'com.dframework.substack', name: 'Substack RSS reader', iconId: 'notes',
    description: 'Read the public RSS feeds of the Substack publications you add, with no sign-in: hide and show '
      + 'publications, and filter the posts by a subject.' },
  { id: 'com.dframework.kb.controlm', name: 'Control-M Knowledge', iconId: 'notes',
    description: "BMC's Control-M in depth: its parts, jobs, folders, scheduling, dependencies and monitoring, jobs as "
      + 'code, reading results, logs and output, and file transfer over SFTP.' },
  { id: 'com.dframework.kb.java', name: 'Java Knowledge', iconId: 'notes',
    description: "Java's history from Java 1.0 to Java 27, release by release, with examples and teaching sections "
      + 'on the trickier features.' },
  { id: 'com.dframework.kb.security', name: 'Security Knowledge', iconId: 'notes',
    description: "Computer security's history from SSL to post-quantum TLS: ciphers, public keys, hashes, cipher "
      + 'suites and where security is heading, with worked examples.' },
  { id: 'com.dframework.relativity', name: 'Special Relativity', iconId: 'time-in-java',
    description: "A visual tutorial of Einstein's special relativity: choose a speed, and see a moving object "
      + 'shorten and a moving clock slow down, with the numbers and graphs.' },
  { id: 'com.dframework.escape', name: 'Escape Velocity', iconId: 'upload',
    description: 'A visual tutorial of escape velocity: choose a planet and the speed a rocket has when its engines '
      + 'stop, and see whether it falls back or keeps going away.' },
  { id: 'com.dframework.spring', name: 'Spring and Spring Boot', iconId: 'services',
    description: 'A visual tutorial of Spring, Spring Boot and Spring Cloud Data Flow: step through a web request, a '
      + 'Spring Boot application, a stream and a task.' },
  { id: 'com.dframework.orbits', name: 'Orbits', iconId: 'refresh',
    description: 'A visual tutorial of orbits: choose a planet, a height and the sideways speed a rocket has when its '
      + 'engines stop, and see whether it falls back, goes round, or leaves.' },
  { id: 'com.dframework.gravity', name: 'General Relativity', iconId: 'download',
    description: 'A visual tutorial of general relativity: gravity is the curving of space and time by mass, seen in '
      + 'a lift, a dipped grid, starlight bending past the Sun, and clocks at different heights.' },
  { id: 'com.dframework.processor', name: 'How a Processor Works', iconId: 'cpu',
    description: 'A visual tutorial of how a processor carries out a program: step through fetch, decode and execute, '
      + 'and watch memory, the registers and the program counter change.' },
  { id: 'com.dframework.sets', name: 'Sets and Numbers', iconId: 'packages',
    description: 'Mathematics, lesson 1: what a set is, and how sets fit together, with things to drag, pictures to '
      + 'colour, and exercises.' },
  { id: 'com.dframework.towers', name: 'Adding to Towers', iconId: 'packages',
    description: 'Mathematics, lesson 2: adding, multiplying as adding again and again, and multiplying fractions and '
      + 'negative numbers, with things to drag, and exercises.' },
];

export function knownPlugin(id: string): KnownPlugin | undefined {
  return KNOWN_PLUGINS.find((plugin) => plugin.id === id);
}

/** What OS Commander calls its settings (from OsSettings), so the preview can show them as the desktop does. */
const SETTING_LABELS: Record<string, Record<string, string>> = {
  'com.dframework.os': {
    'limit.seconds': 'Time limit',
    'limit.lines': 'Most lines',
    'safety.level': 'Safety',
    never: 'Never run',
    allow: 'Allow',
  },
};

/** The words for a setting's value, where the plugin has some: "look" is "Only look". */
const VALUE_LABELS: Record<string, Record<string, Record<string, string>>> = {
  'com.dframework.os': {
    'safety.level': { look: 'Only look', ask: 'Ask before each change' },
  },
};

export function settingLabel(plugin: string, name: string): string {
  return SETTING_LABELS[plugin]?.[name] ?? name;
}

/** A setting's value as text: a list joined with commas, a word as the plugin says it. */
export function settingValue(plugin: string, name: string, value: unknown): string {
  if (Array.isArray(value)) {
    return value.join(', ');
  }
  const text = String(value);
  return VALUE_LABELS[plugin]?.[name]?.[text] ?? text;
}
