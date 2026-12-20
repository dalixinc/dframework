// Turns a DNS-over-HTTPS JSON answer (Cloudflare's and Google's share one shape) into the records and summary
// the desktop DNS Dig shows: its Answers table columns (Section, Name, TTL, Class, Type, Data) and its status
// line's tone. No React here.

import type { DigOptions } from './digOptions';
import { has } from './digOptions';

/** One row of the Answers table. ttl and dnsClass are null when there's none to show, as with +short. */
export interface DnsRecord {
  section: string;
  name: string;
  ttl: number | null;
  dnsClass: string | null;
  type: string;
  data: string;
}

/** What happened overall. */
export interface Summary {
  /** NOERROR, NXDOMAIN and so on, or null if not known. */
  status: string | null;
  answers: number;
  /** Notes from the service, such as "EDE(21): Not Supported". */
  problems: string[];
}

/** One record as the services send it. */
interface JsonRecord {
  name: string;
  type: number;
  TTL?: number;
  data: string;
}

/** The parts of a DNS JSON answer this reads. */
export interface DnsJson {
  Status: number;
  Answer?: JsonRecord[];
  Authority?: JsonRecord[];
  Additional?: JsonRecord[];
  /** Cloudflare sends a list, Google one text. */
  Comment?: string | string[];
}

/** Record types by number, as dig names them. */
const TYPE_NAMES: Record<number, string> = {
  1: 'A', 2: 'NS', 5: 'CNAME', 6: 'SOA', 12: 'PTR', 13: 'HINFO', 15: 'MX', 16: 'TXT', 28: 'AAAA', 33: 'SRV',
  43: 'DS', 46: 'RRSIG', 48: 'DNSKEY', 255: 'ANY', 257: 'CAA',
};

/** DNS response codes by number. */
const STATUS_NAMES: Record<number, string> = {
  0: 'NOERROR', 1: 'FORMERR', 2: 'SERVFAIL', 3: 'NXDOMAIN', 4: 'NOTIMP', 5: 'REFUSED',
};

/** A type's name, or TYPE99 for one without a name here, as dig writes unknown types. */
export function typeName(type: number): string {
  return TYPE_NAMES[type] ?? `TYPE${type}`;
}

export function statusName(status: number): string {
  return STATUS_NAMES[status] ?? `RCODE${status}`;
}

/** Names without the final dot Google adds; the root, which comes as "" or ".", as ".". */
export function displayName(name: string): string {
  if (name === '' || name === '.') {
    return '.';
  }
  return name.endsWith('.') ? name.slice(0, -1) : name;
}

/** Reads the answer into rows and a summary, honouring Short and Answer only as dig would. */
export function readDnsJson(json: DnsJson, options: DigOptions): { records: DnsRecord[]; summary: Summary } {
  const records: DnsRecord[] = [];
  const short = has(options, 'short');
  const answerOnly = short || has(options, 'answer-only');
  const sections: [string, JsonRecord[] | undefined][] = [
    ['Answer', json.Answer],
    ['Authority', answerOnly ? undefined : json.Authority],
    ['Additional', answerOnly ? undefined : json.Additional],
  ];
  for (const [section, list] of sections) {
    for (const r of list ?? []) {
      records.push({
        section,
        name: displayName(r.name),
        // +short prints the data alone, so the desktop's table has no TTL or class for it either.
        ttl: short ? null : (r.TTL ?? null),
        dnsClass: short ? null : 'IN',
        type: typeName(r.type),
        data: r.data.replace(/\s+/g, ' ').trim(),
      });
    }
  }
  const comments = json.Comment === undefined ? [] : Array.isArray(json.Comment) ? json.Comment : [json.Comment];
  return {
    records,
    summary: {
      status: statusName(json.Status),
      answers: records.filter((r) => r.section === 'Answer').length,
      problems: comments,
    },
  };
}

/** How the status line looks: NOERROR good, NXDOMAIN a warning, anything else bad, as DigReport.toneFor. */
export type Tone = 'neutral' | 'good' | 'warning' | 'bad';

export function toneFor(status: string | null): Tone {
  if (status === null || status === 'NOERROR') {
    return 'good';
  }
  return status === 'NXDOMAIN' ? 'warning' : 'bad';
}

/**
 * The status line for an online lookup, in DigReport.summaryText's style:
 * "NOERROR · 2 answers · 31 ms, timed in the browser · asked Cloudflare over HTTPS".
 */
export function onlineSummary(summary: Summary, ms: number, provider: string): string {
  const parts: string[] = [];
  if (summary.status !== null) {
    parts.push(summary.status);
  }
  parts.push(summary.answers + (summary.answers === 1 ? ' answer' : ' answers'));
  parts.push(`${ms} ms, timed in the browser`);
  parts.push(`asked ${provider} over HTTPS`);
  if (summary.problems.length > 0) {
    parts.push(summary.problems.length + (summary.problems.length === 1 ? ' note' : ' notes') + ' (see Raw output)');
  }
  return parts.join('  ·  ');
}
