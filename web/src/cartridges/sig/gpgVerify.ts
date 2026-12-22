// Checking a detached GPG signature in the browser, against a public key file the person chooses, with OpenPGP.js.
// Nothing is uploaded: the file, the signature and the key are read here. The verdicts and their words are the
// desktop's (GpgReport in dframework-sig-core), for a check against a chosen key file. No React here.
//
// OpenPGP.js is loaded only when a check starts, so the page itself stays small. The file is streamed through it in
// pieces, as the hash check reads it, so a large download isn't held in memory whole.

import type { Tone } from './hashReport';

export type GpgOutcome = 'good' | 'bad' | 'no-key' | 'expired-or-revoked' | 'unreadable' | 'cancelled';

export interface GpgResult {
  outcome: GpgOutcome;
  tone: Tone;
  headline: string;
  text: string;
  /** The rows under the result, as the desktop shows them. */
  details: [string, string][];
  /** The signing key's fingerprint, for Copy, or "". */
  fingerprint: string;
}

export const GPG_IDLE = 'Choose the file, its signature file (.asc, .sig or .gpg) and the publisher\'s public key file '
  + '(.asc or .gpg), then press Verify. All three are read in this browser, and nothing is uploaded.';

export const GPG_CAPTION = 'This browser checks the signature itself, with OpenPGP.js, against the chosen key file only. '
  + 'In a terminal, with the key in a keyring of its own, gpg does the same:';

export const KEYS_IN_BROWSER = 'A browser can\'t read this computer\'s GPG keyring. To see its keys, open DFramework Web '
  + 'from a desktop demo (Web › DFramework Web) and choose Local, or use Signature Manager in the Swing or JavaFX demo.';

// The desktop's words (GpgReport).
export const CLEARSIGNED = "That's a clearsigned file: the signature is inside the text, not in a separate file. Signature "
  + 'Manager checks detached signatures (.asc, .sig or .gpg beside the download) in this version. In a terminal, gpg '
  + '--verify <file> checks it.';
export const INLINE = 'That file holds a signed message, with the signature inside it, not a detached signature. Signature '
  + 'Manager checks detached signatures (.asc, .sig or .gpg beside the download) in this version.';
export const PRIVATE_KEY_FILE = "That's a private key. Choose the publisher's public key file (.asc or .gpg) instead: a "
  + 'private key should never leave the computer it belongs to.';

/**
 * Said when the page isn't secure. Browsers give a page their cryptography (WebCrypto) only over https, or from
 * this computer itself (localhost, 127.0.0.1), and OpenPGP.js needs it. The hash check doesn't, so it still works.
 */
export function insecurePage(host: string): string {
  return `GPG signatures can't be checked on this page, because it's served over plain http from ${host}. Browsers `
    + 'only let secure pages check signatures: open it with https, or on the computer that serves it (localhost or '
    + '127.0.0.1). The hash check works here as usual.';
}

/** Whether this browser offers the cryptography OpenPGP.js needs here. */
export function canCheckSignatures(): boolean {
  return typeof globalThis.crypto?.subtle?.verify === 'function';
}

/** gpg's way of showing a fingerprint: groups of four, with two spaces in the middle. */
export function grouped(fingerprint: string): string {
  const f = fingerprint.toUpperCase();
  const parts: string[] = [];
  for (let i = 0; i < f.length; i += 4) {
    parts.push((i > 0 ? (i === f.length / 2 ? '  ' : ' ') : '') + f.slice(i, i + 4));
  }
  return parts.join('');
}

/** The gpg command that does the same in a terminal, with the key in a keyring of its own. */
export function gpgCommand(file: string, signature: string, key: string): string {
  const q = (s: string) => (/^[A-Za-z0-9._\/-]+$/.test(s) ? s : `'${s.replace(/'/g, `'\\''`)}'`);
  return `gpg --homedir "$(mktemp -d)" --import ${q(key)} && gpg --homedir … --verify ${q(signature)} ${q(file)}`;
}

/** Thrown, and turned into a result, when the person stops a check. */
class StoppedCheck extends Error {}

function result(outcome: GpgOutcome, tone: Tone, headline: string, text: string, details: [string, string][] = [],
  fingerprint = ''): GpgResult {
  return { outcome, tone, headline, text, details, fingerprint };
}

const couldntRead = (text: string) => result('unreadable', 'bad', "Couldn't check", text);

/** The first bytes of a file as text, to tell armour from binary. */
async function startOf(blob: Blob): Promise<string> {
  return new TextDecoder().decode(await blob.slice(0, 200).arrayBuffer()).trimStart();
}

/** A stream of the file that says how far it has got and stops when asked. */
function counted(file: Blob, onProgress: (read: number, size: number) => void, signal?: AbortSignal): ReadableStream<Uint8Array> {
  let read = 0;
  const reader = file.stream().getReader();
  return new ReadableStream<Uint8Array>({
    async pull(controller) {
      if (signal?.aborted) {
        await reader.cancel();
        controller.error(new StoppedCheck());
        return;
      }
      const { done, value } = await reader.read();
      if (done) {
        controller.close();
        return;
      }
      read += value.byteLength;
      onProgress(read, file.size);
      controller.enqueue(value);
    },
    cancel: () => reader.cancel(),
  });
}

export interface GpgCheck {
  file: Blob;
  fileName: string;
  signature: Blob;
  key: Blob;
  onProgress?: (read: number, size: number) => void;
  signal?: AbortSignal;
  /** When "now" is, for whether the key has expired. Tests pass their own. */
  now?: Date;
}

/** Checks {@code signature} of {@code file} against the public key(s) in {@code key}. Never throws. */
export async function verifyDetached(check: GpgCheck): Promise<GpgResult> {
  const { file, fileName, signature, key, onProgress = () => {}, signal, now = new Date() } = check;
  if (!canCheckSignatures()) {
    return couldntRead(insecurePage(typeof location === 'undefined' ? 'this address' : location.host));
  }
  let openpgp: typeof import('openpgp');
  try {
    openpgp = await import('openpgp');
  } catch (e) {
    return couldntRead(`The GPG checker couldn't be loaded: ${e instanceof Error ? e.message : String(e)}`);
  }

  // The signature: armoured or binary, and detached.
  const sigStart = await startOf(signature);
  if (sigStart.startsWith('-----BEGIN PGP SIGNED MESSAGE-----')) {
    return couldntRead(CLEARSIGNED);
  }
  if (sigStart.startsWith('-----BEGIN PGP MESSAGE-----')) {
    return couldntRead(INLINE);
  }
  let sig: Awaited<ReturnType<typeof openpgp.readSignature>>;
  try {
    sig = sigStart.startsWith('-----BEGIN PGP SIGNATURE-----')
      ? await openpgp.readSignature({ armoredSignature: await signature.text() })
      : await openpgp.readSignature({ binarySignature: new Uint8Array(await signature.arrayBuffer()) });
  } catch {
    return couldntRead("That isn't a GPG signature file. Choose the .asc, .sig or .gpg file the publisher gives beside the download.");
  }

  // The key file: public keys only.
  const keyStart = await startOf(key);
  if (keyStart.startsWith('-----BEGIN PGP PRIVATE KEY BLOCK-----')) {
    return couldntRead(PRIVATE_KEY_FILE);
  }
  let keys: Awaited<ReturnType<typeof openpgp.readKeys>>;
  try {
    keys = keyStart.startsWith('-----BEGIN PGP PUBLIC KEY BLOCK-----')
      ? await openpgp.readKeys({ armoredKeys: await key.text() })
      : await openpgp.readKeys({ binaryKeys: new Uint8Array(await key.arrayBuffer()) });
  } catch {
    return couldntRead("That isn't a GPG public key file. Choose the key file (.asc or .gpg) the publisher gives.");
  }
  if (keys.some((k) => k.isPrivate())) {
    return couldntRead(PRIVATE_KEY_FILE);
  }

  // Which key made it: one in the chosen file, or none of them.
  const signingIds = sig.getSigningKeyIDs();
  const signer = keys.find((k) => signingIds.some((id) => k.getKeys(id).length > 0));
  const created = (sig.packets[0] as { created?: Date | null } | undefined)?.created ?? null;
  const shownId = signingIds[0]?.toHex().toUpperCase() ?? '';
  if (!signer) {
    return result('no-key', 'warning', 'Signing key not found',
      `The chosen key file didn't make this signature${shownId ? ` (key ${shownId})` : ''}. Choose the key file the `
      + 'publisher gives for this download.', shownId ? [['Key id', shownId]] : []);
  }
  const fingerprint = signer.getFingerprint().toUpperCase();
  let who = '';
  try {
    who = (await signer.getPrimaryUser(created ?? undefined)).user.userID?.userID ?? '';
  } catch {
    who = signer.users[0]?.userID?.userID ?? '';
  }
  const details: [string, string][] = [];
  if (who) {
    details.push(['Signed by', who]);
  }
  details.push(['Fingerprint', grouped(fingerprint)]);
  if (created) {
    details.push(['Signed on', dateTime(created)]);
  }
  details.push(['Checked against', 'The chosen key file, in this browser']);
  const by = who ? ` by ${who}` : '';

  // The file, streamed through.
  let verified: boolean;
  let why = '';
  try {
    const message = await openpgp.createMessage({ binary: counted(file, onProgress, signal) });
    const outcome = await openpgp.verify({ message, signature: sig, verificationKeys: keys, format: 'binary', date: created ?? now });
    const data = outcome.data as unknown as ReadableStream<Uint8Array> | Uint8Array;
    if (data instanceof ReadableStream) {
      const reader = data.getReader();
      for (;;) {
        const { done } = await reader.read();
        if (done) {
          break;
        }
      }
    }
    try {
      verified = await outcome.signatures[0].verified;
    } catch (e) {
      verified = false;
      why = e instanceof Error ? e.message : String(e);
    }
  } catch (e) {
    if (e instanceof StoppedCheck || signal?.aborted) {
      return result('cancelled', 'warning', 'Stopped', 'Stopped before the whole file was read, so nothing was checked.');
    }
    return couldntRead(`${fileName} couldn't be checked: ${e instanceof Error ? e.message : String(e)}`);
  }

  // Revoked or expired: checked after, as gpg says EXPKEYSIG or REVKEYSIG for a signature that matches.
  const revoked = await isRevoked(signer, now);
  const expires = await expiry(signer);
  const expired = expires !== null && expires.getTime() <= now.getTime();
  if (verified && (revoked || expired)) {
    const reason = revoked ? 'the key has been revoked by its owner.' : `the key expired on ${dateTime(expires!)}.`;
    return result('expired-or-revoked', 'bad', 'Expired or revoked',
      `The signature matches${by}, but ${reason} Ask the publisher for a current signature or key.`, details, fingerprint);
  }
  if (!verified) {
    if (/revoked/i.test(why) || /expired/i.test(why)) {
      return result('expired-or-revoked', 'bad', 'Expired or revoked',
        `The signature was made${by}, but ${/revoked/i.test(why) ? 'the key has been revoked by its owner.' : 'the key had expired.'}`
        + ' Ask the publisher for a current signature or key.', details, fingerprint);
    }
    return result('bad', 'bad', 'Bad signature',
      "The signature doesn't match this file. The file may be damaged or changed. Don't use it.", details, fingerprint);
  }
  return result('good', 'good', 'Good signature from the chosen key',
    `The signature matches the chosen key file${by}, checked in this browser. Check the key's fingerprint with the `
    + 'publisher, by another route such as their website, to know the key is really theirs.', details, fingerprint);
}

async function isRevoked(key: { isRevoked: (s?: undefined, k?: undefined, d?: Date) => Promise<boolean> }, now: Date): Promise<boolean> {
  try {
    return await key.isRevoked(undefined, undefined, now);
  } catch {
    return false;
  }
}

async function expiry(key: { getExpirationTime: () => Promise<Date | number | null> }): Promise<Date | null> {
  try {
    const t = await key.getExpirationTime();
    return t instanceof Date ? t : null;
  } catch {
    return null;
  }
}

/** 21 Dec 2026, 14:05, as the desktop shows dates. */
export function dateTime(d: Date): string {
  const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  const two = (n: number) => String(n).padStart(2, '0');
  return `${d.getDate()} ${months[d.getMonth()]} ${d.getFullYear()}, ${two(d.getHours())}:${two(d.getMinutes())}`;
}
