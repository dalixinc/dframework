// What may be typed into the dig form, as the desktop's DigInput decides, with the same messages.
//
// The important rule is that a name or server can never begin with -, + or @. dig would read those as its own
// options: for example -f /etc/passwd makes dig read queries from a local file. Local dig's server checks
// everything again with the Java rules themselves, so these are for the person typing, not the only guard.

const LABEL = String.raw`(?:\*|[A-Za-z0-9_](?:[A-Za-z0-9_-]{0,61}[A-Za-z0-9_])?)`;
const HOSTNAME = new RegExp(String.raw`^(?:(?:${LABEL}\.)*${LABEL}\.?|\.)$`);
const OCTET = String.raw`(?:25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)`;
const IPV4 = new RegExp(String.raw`^(?:${OCTET}\.){3}${OCTET}$`);
const IPV6 = /^[0-9A-Fa-f:.]*:[0-9A-Fa-f:.]*$/;

/** The longest name DNS allows. */
export const MAX_NAME = 253;

/** Characters allowed while typing a name: letters, digits, dot, hyphen, underscore, colon, asterisk. */
export function allowedName(text: string): boolean {
  return text.length <= MAX_NAME && /^(?![-+@])[A-Za-z0-9._:*-]*$/.test(text);
}

/** Characters allowed while typing a server. */
export function allowedServer(text: string): boolean {
  return text.length <= MAX_NAME && /^(?![-+@])[A-Za-z0-9._:-]*$/.test(text);
}

export function isIpv4(value: string): boolean {
  return IPV4.test(value);
}

export function isIpAddress(value: string): boolean {
  return IPV4.test(value) || (IPV6.test(value) && [...value].filter((c) => c === ':').length >= 2);
}

function startsLikeAnOption(value: string): boolean {
  return value !== '' && '-+@'.includes(value[0]);
}

/** What's wrong with a name, or null. A reverse lookup needs an IP address instead. */
export function nameError(text: string, reverse: boolean): string | null {
  const value = text.trim();
  if (value === '') {
    return 'This field is required';
  }
  if (startsLikeAnOption(value)) {
    return "A name can't start with -, + or @";
  }
  if (value.length > MAX_NAME) {
    return 'Names are at most 253 characters';
  }
  if (reverse) {
    return isIpAddress(value) ? null : 'A reverse lookup needs an IP address, like 8.8.8.8';
  }
  return HOSTNAME.test(value) ? null : 'Enter a domain name, like example.com';
}

/** What's wrong with a server, or null. Blank means the system resolver. */
export function serverError(text: string): string | null {
  const value = text.trim();
  if (value === '') {
    return null;
  }
  if (startsLikeAnOption(value)) {
    return "A server can't start with -, + or @";
  }
  return isIpAddress(value) || HOSTNAME.test(value)
    ? null
    : 'Enter an IP address or host name, or leave blank for the system resolver';
}
