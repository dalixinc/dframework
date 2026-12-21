Test files for the in-browser GPG check (`gpgVerify.test.ts`), made with gpg 2.4 in a throwaway keyring that
was deleted afterwards. Only public keys and signatures are here: no private key was kept.

- `download.txt`, and `download-changed.txt` (one byte different)
- signatures of `download.txt`: `.asc` (armoured) and `.sig` (binary) by Sample Publisher (ed25519),
  `.rsa.asc` by RSA Publisher (RSA 3072), `.expired.asc` by a key that expired in 2021 (signed in 2020),
  `.revoked.asc` by a key that was then revoked
- public keys: `publisher.asc` and `publisher.gpg` (the same key, armoured and binary), `rsa-publisher.asc`,
  `somebody-else.asc` (didn't sign anything), `expired-publisher.asc`, `revoked-publisher.asc`
- `FINGERPRINTS.txt`: each key's fingerprint
