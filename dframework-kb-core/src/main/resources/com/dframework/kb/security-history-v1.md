# A History of Computer Security: From SSL to Post-Quantum TLS (Version 1)

*Written by Una (Knowledge-base Custodian) for Dalix (Dale) Man and the Image 7 Synthetics team.*  
*Date: 24 December 2026.*  
*Document file: `/workspace/dframework-docs/knowledge-base/security-history-v1.md` (Version 1).*  
*Runnable Java examples: `/workspace/dframework-docs/knowledge-base/examples/security-history/`.*

This article is the second entry in the knowledge base being prepared for the DFramework Master Suite, sitting beside the Java history article (`java-history-1-to-27-v1.md`). It tells the story of modern computer security from the arrival of the Secure Sockets Layer in the mid-1990s through the cryptographic building blocks that power the web today, and finishes with where security is heading in the post-quantum era.

Every standard number, publication date, and Java Development Kit Enhancement Proposal cited below was verified against primary sources (Internet Engineering Task Force Requests for Comments, National Institute of Standards and Technology Federal Information Processing Standards, World Wide Web Consortium specifications, and OpenJDK proposal pages) on 24 December 2026. All Java examples in Section 10 were compiled and run on OpenJDK 27.0.1.1.

---

## Contents

1. [Introduction: What Computer Security Tries to Achieve](#1-introduction-what-computer-security-tries-to-achieve)
2. [Before the Web: From Classical Ciphers to Public-Key Cryptography](#2-before-the-web-from-classical-ciphers-to-public-key-cryptography)
3. [When SSL Kicks Off: The Story of SSL and TLS (1994 to 2018)](#3-when-ssl-kicks-off-the-story-of-ssl-and-tls-1994-to-2018)
4. [Stream Ciphers and Block Ciphers Explained](#4-stream-ciphers-and-block-ciphers-explained)
5. [The Great Symmetric Ciphers: DES, Triple DES, AES, and ChaCha20-Poly1305](#5-the-great-symmetric-ciphers-des-triple-des-aes-and-chacha20-poly1305)
6. [Public-Key Cryptography in Depth (With Worked Examples)](#6-public-key-cryptography-in-depth-with-worked-examples)
7. [Hash Functions and Message Authentication Codes](#7-hash-functions-and-message-authentication-codes)
8. [Cipher Suites: Putting the Pieces Together](#8-cipher-suites-putting-the-pieces-together)
9. [Where Security Is Heading: Post-Quantum Cryptography, Passkeys, and the Next Decade](#9-where-security-is-heading-post-quantum-cryptography-passkeys-and-the-next-decade)
10. [Runnable Java Standard-Library Examples (File by File)](#10-runnable-java-standard-library-examples-file-by-file)
11. [Sources and Primary Standards](#11-sources-and-primary-standards)

---

## 1. Introduction: What Computer Security Tries to Achieve

When two computers talk across a network such as the internet, every packet of data passes through routers, cables, wireless links, and switches owned by many different organisations. Without cryptography, sending a password or a bank instruction across the internet is like writing it on the back of a postcard and dropping it into a public letterbox.

Modern network security is built to deliver four practical guarantees, plus a fifth property that became essential once attackers began recording encrypted traffic for later inspection:

| Property | Plain-English Meaning | Cryptographic Tool |
| --- | --- | --- |
| **Confidentiality** | Nobody watching the wire can read the message. | Symmetric encryption (such as AES or ChaCha20). |
| **Integrity** | Nobody can alter a single bit of the message in transit without the receiver noticing. | Authentication tags, message authentication codes, and cryptographic hashes. |
| **Authentication** | You know for certain that you are talking to the genuine server or person, not an impostor. | Public-key digital signatures and digital certificates. |
| **Non-repudiation** | The sender of a signed document cannot credibly claim later that they did not sign it. | Digital signatures bound to a verified private key. |
| **Forward Secrecy** | Even if a server's long-term private key is stolen years later, recordings of past conversations remain unreadable. | Ephemeral key exchange (fresh temporary keys created and discarded for every session). |

No single algorithm provides all of these at once. Instead, a security protocol such as Transport Layer Security (TLS) combines several specialised algorithms into a coordinated toolkit. Understanding how each piece works—and why each piece was invented—turns intimidating names like `TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384` into plain, readable English.

```mermaid
flowchart TD
    A["1976-1977: Mathematical Foundations<br/>Diffie-Hellman (1976), DES (1977), RSA (1977)"]
    B["1994-1996: SSL Launches Web Security<br/>Netscape SSL 1.0 (unreleased), SSL 2.0 (1995), SSL 3.0 (1996)"]
    C["1999-2008: Standardisation as TLS and AES<br/>TLS 1.0 (1999), AES FIPS 197 (2001), TLS 1.1 (2006), TLS 1.2 (2008)"]
    D["2015-2018: Modern Authenticated Encryption<br/>SSL 3.0 retired (2015), ChaCha20-Poly1305 and TLS 1.3 (2018)"]
    E["2021-2026: Post-Quantum Transition and Passkeys<br/>TLS 1.0/1.1 retired (2021), NIST ML-KEM/ML-DSA (2024),<br/>Java 27 Hybrid TLS and WebAuthn Level 3 (2026)"]
    A --> B --> C --> D --> E
```

---

## 2. Before the Web: From Classical Ciphers to Public-Key Cryptography

For thousands of years, cryptography was **symmetric**: the sender and the receiver had to share the exact same secret key in advance. Julius Caesar shifted letters by three places; sixteenth-century diplomats used rotating substitution alphabets; and twentieth-century militaries built electro-mechanical rotor machines such as Enigma.

Symmetric ciphers can be remarkably fast and strong, but they share one crippling weakness when you try to build a global computer network: **the key-distribution problem**. If you have never met an online bookshop before, how do you agree on a shared secret key over a public network that eavesdroppers can see? Sending the key in plain text defeats the entire point of encrypting.

### The 1976 Breakthrough: Diffie and Hellman

In November 1976, Whitfield Diffie and Martin Hellman published their landmark paper *New Directions in Cryptography*. They showed two ideas that changed computing forever:

1. **Key exchange over an open channel:** Two strangers can perform simple modular arithmetic in full view of an eavesdropper and arrive at the exact same shared secret number, without the eavesdropper being able to work out what that number is.
2. **Public-key (asymmetric) cryptography:** Instead of one shared key, a participant can hold a mathematically linked pair of keys—a **public key** that anyone may copy, and a **private key** that never leaves its owner's machine.

(It was declassified in 1997 that researchers at the United Kingdom's Government Communications Headquarters—James Ellis, Clifford Cocks, and Malcolm Williamson—had independently discovered similar ideas between 1970 and 1974, though their work remained secret while Diffie and Hellman published openly.)

### 1977: RSA Turns the Idea into a Complete System

Diffie and Hellman's 1976 protocol solved key exchange, but did not by itself provide public-key encryption or digital signatures. One year later, in 1977, Ron Rivest, Adi Shamir, and Leonard Adleman at the Massachusetts Institute of Technology published **RSA** (named after their initials). RSA allowed anyone to encrypt a message with a recipient's public key so that only the recipient's private key could decrypt it—and, in reverse, allowed the holder of a private key to sign a message so anyone with the public key could verify its authenticity.

### 1994: The Digital Signature Algorithm (DSA)

Because RSA was patented in the United States until September 2000, the National Institute of Standards and Technology (NIST) proposed a royalty-free alternative specifically for digital signatures in 1991, and published it in May 1994 as the **Digital Signature Standard** (Federal Information Processing Standard 186, commonly called **DSA**). DSA only signs and verifies—it does not encrypt data—and relies on the discrete logarithm problem, the same family of mathematics behind Diffie-Hellman.

With symmetric ciphers (for speed) and public-key algorithms (for key exchange and identity) both in place, the stage was set for the World Wide Web.

---

## 3. When SSL Kicks Off: The Story of SSL and TLS (1994 to 2018)

In 1994, the World Wide Web was moving rapidly from university research into everyday commerce. Netscape Communications needed a way for its Navigator browser to protect credit-card numbers and logins over ordinary Transmission Control Protocol (TCP) connections. Netscape's engineers, led by chief scientist Taher Elgamal—often called the father of the Secure Sockets Layer—designed **Secure Sockets Layer (SSL)** to sit directly between the network transport layer (TCP) and application protocols such as the Hypertext Transfer Protocol (HTTP). When HTTP runs inside SSL or TLS, it becomes **HTTPS**.

### The Evolution from SSL 1.0 to TLS 1.3

| Version | Year | Standard | Key Milestone and Status Today |
| --- | --- | --- | --- |
| **SSL 1.0** | 1994 | Internal Netscape design | Never released publicly due to serious security flaws found during internal review. |
| **SSL 2.0** | February 1995 | Netscape specification | First public release (shipped in Netscape Navigator). Used the same key for encryption and authentication, relied on weak Message Digest 5 (MD5) hashes, and was vulnerable to downgrade and truncation attacks. Prohibited by RFC 6176 (March 2011). |
| **SSL 3.0** | November 1996 | Netscape (later documented in RFC 6101, August 2011) | Complete redesign by Alan Freier, Philip Karlton, and Paul Kocher. Separated encryption and authentication keys and introduced the record-layer architecture that still underpins modern TLS. Retired by RFC 7568 (June 2015) after weaknesses in Cipher Block Chaining padding (including the 2014 POODLE issue) showed SSL 3.0 could no longer be patched safely. |
| **TLS 1.0** | January 1999 | IETF RFC 2246 | Handed from Netscape to the Internet Engineering Task Force (IETF) and renamed **Transport Layer Security** so it was vendor-neutral. Essentially a cleaned-up SSL 3.1 (its wire version number is literally `3.1`). Replaced ad-hoc message authentication with Keyed-Hash Message Authentication Code (HMAC). Deprecated by RFC 8996 (March 2021). |
| **TLS 1.1** | April 2006 | IETF RFC 4346 | Added explicit per-record initialisation vectors for Cipher Block Chaining mode to prevent predictable-vector attacks, and hardened padding error handling. Deprecated by RFC 8996 (March 2021). |
| **TLS 1.2** | August 2008 | IETF RFC 5246 | A major workhorse that powered the web for over a decade. Allowed SHA-256 and SHA-384 in place of MD5 and SHA-1, and—crucially—added **Authenticated Encryption with Associated Data** (such as AES in Galois/Counter Mode). Still widely supported alongside TLS 1.3 when restricted to strong cipher suites. |
| **TLS 1.3** | August 2018 | IETF RFC 8446 | A thorough modernisation authored by Eric Rescorla and the IETF TLS Working Group. Removed all legacy non-forward-secret key exchanges (such as static RSA key transport), removed all weak ciphers (RC4, DES, Triple DES, and Cipher Block Chaining modes), encrypted the server certificate during the handshake, and cut the handshake from two round trips to **one round trip**. The current gold standard. |

### Why Export Ciphers Haunt Security History

During the 1990s, United States export regulations classified strong cryptography as munitions. Software companies shipping browsers internationally had to include intentionally weakened "export-grade" cipher suites—such as 40-bit RC4 or 512-bit RSA—so they could legally distribute their products outside the United States. Even after export controls were relaxed in 2000, legacy server code that still accepted export suites caused serious downgrade vulnerabilities fifteen years later (such as FREAK and Logjam in 2015). That painful lesson is one reason TLS 1.3 deleted legacy algorithm negotiation altogether rather than leaving weak options switched off by default.

### How a TLS 1.3 Handshake Works

A TLS connection happens in two phases:

1. **The Handshake (Asymmetric Cryptography):** The client and server agree on a protocol version and cipher suite, authenticate the server using its digital certificate, and run an ephemeral Diffie-Hellman key exchange (or, in Java 27 and modern browsers, a post-quantum hybrid key exchange) to derive fresh shared session keys.
2. **The Record Layer (Symmetric Cryptography):** Once both sides hold the same session keys, every subsequent application byte—web pages, form fields, images, or DFramework messages—is protected with a fast symmetric authenticated cipher such as AES-256-GCM or ChaCha20-Poly1305.

```mermaid
sequenceDiagram
    participant C as Client (Browser or Java App)
    participant S as Server
    Note over C,S: Round Trip 1: Key Exchange and Authentication
    C->>S: ClientHello (supported TLS 1.3 suites + ephemeral key share)
    S->>C: ServerHello (chosen suite + server ephemeral key share)
    Note over C,S: Both sides now compute shared handshake keys
    S->>C: [Encrypted] Server Certificate + CertificateVerify + Finished
    C->>S: [Encrypted] Finished (confirms handshake transcript)
    Note over C,S: Application Data Phase (Symmetric Authenticated Encryption)
    C->>S: [Encrypted] HTTP Request or Application Message
    S->>C: [Encrypted] HTTP Response or Application Reply
```

Notice the elegance of TLS 1.3: because the client guesses the most likely key-exchange group (such as `X25519` or `X25519MLKEM768`) and sends its ephemeral public key share inside the very first `ClientHello` message, the server can immediately compute the shared secret and encrypt its certificate and `Finished` message in the very first reply. The client verifies the certificate chain, checks the server's digital signature, and starts sending encrypted application data after a single network round trip.

---

## 4. Stream Ciphers and Block Ciphers Explained

Once the TLS handshake finishes, the bulk of the work belongs to **symmetric ciphers**, where both sides use the same secret session key. Symmetric ciphers come in two classic families: **stream ciphers** and **block ciphers**.

### Stream Ciphers

A **stream cipher** works like a cryptographic one-time pad generator. It takes a secret **key** and a unique per-message **nonce** ("number used once") and feeds them into a deterministic generator that produces a seemingly random stream of bytes called the **keystream**. To encrypt, the sender combines each byte of plaintext with the matching byte of keystream using the **exclusive-OR (XOR)** operation. Because XOR is its own inverse (`(P XOR K) XOR K = P`), the receiver generates the exact same keystream and XORs it with the ciphertext to recover the original plaintext.

- **Strengths:** Fast in plain software, works on messages of any length without padding, and processes data one byte at a time.
- **Golden rule:** **Never reuse the same key and nonce twice.** If two messages are encrypted with the same keystream, XORing the two ciphertexts cancels out the keystream completely and leaves `Plaintext1 XOR Plaintext2`, which is easily broken.
- **Historical example:** **RC4** (designed by Ron Rivest in 1987) was the dominant stream cipher of the SSL 2.0, SSL 3.0, and early TLS era because it was tiny and blazingly fast. Over time, statistical biases were discovered in RC4's output bytes, and the IETF formally prohibited RC4 in TLS in February 2015 (RFC 7465).
- **Modern example:** **ChaCha20**, covered in Section 5.

### Block Ciphers

A **block cipher** does not encrypt one byte at a time. Instead, it slices the message into fixed-size chunks called **blocks**—64 bits (8 bytes) in DES, and 128 bits (16 bytes) in AES—and passes each block through multiple rounds of substitution, row shifting, column mixing, and key addition. Each round scrambles the bits thoroughly so that changing one input bit flips roughly half of the output bits.

**Stream cipher (for example ChaCha20):**

```mermaid
flowchart LR
    SK["Secret Key +<br/>Unique Nonce"] --> KS["Keystream<br/>Generator"]
    KS --> SXOR["Exclusive-OR<br/>(byte by byte)"]
    SP["Plaintext<br/>Stream"] --> SXOR
    SXOR --> SC["Ciphertext<br/>Stream"]
```

**Block cipher (for example AES-128 or AES-256):**

```mermaid
flowchart LR
    BP["128-Bit Plaintext<br/>Block"] --> BR["Multiple Rounds of<br/>Substitution and Permutation"]
    BK["Secret Key<br/>(Round Keys)"] --> BR
    BR --> BC["128-Bit Ciphertext<br/>Block"]
```

### Modes of Operation: How Block Ciphers Encrypt Longer Messages

A raw block cipher only knows how to encrypt one 16-byte block. To encrypt a 10-megabyte file or a stream of web traffic, you wrap the block cipher in a **mode of operation**. History taught security engineers hard lessons about choosing the right mode:

1. **Electronic Codebook (ECB) — Never use for real data:** Each 16-byte block is encrypted independently with the same key. If two blocks of plaintext are identical, their ciphertext blocks are identical too. Encrypting a bitmap image in ECB mode famously leaves the outline of the picture completely visible in the ciphertext.
2. **Cipher Block Chaining (CBC) — Legacy mode, retired in TLS 1.3:** Before encrypting each block, the sender XORs it with the *previous* ciphertext block (using a random Initialisation Vector for the very first block). Identical plaintext blocks now produce completely different ciphertext. However, CBC requires padding the final block to 16 bytes, cannot encrypt blocks in parallel, and when paired carelessly with separate message authentication codes it led to a long chain of "padding oracle" vulnerabilities in SSL 3.0 and early TLS.
3. **Counter Mode (CTR) — Turning a block cipher into a stream cipher:** Instead of encrypting the plaintext directly, Counter Mode encrypts a unique `Nonce + Counter` value (counter = 1, 2, 3, ...) with AES to generate a keystream, then XORs that keystream with the plaintext. It requires no padding and can run across multiple processor cores in parallel—but by itself, Counter Mode only provides confidentiality, not tamper detection.
4. **Galois/Counter Mode (GCM) — The modern standard:** GCM combines Counter Mode encryption with a fast polynomial authenticator called **GHASH** (computed over finite-field mathematics known as a Galois field). In one pass, it encrypts the payload *and* produces a 128-bit **authentication tag** covering both the ciphertext and any unencrypted packet headers (called **Associated Data**).

**Electronic Codebook (ECB) — leaks repeated patterns:**

```mermaid
flowchart LR
    E1["Plaintext Block 1<br/>(identical)"] --> EA1["AES(Key)"] --> EC1["Ciphertext A"]
    E2["Plaintext Block 2<br/>(identical)"] --> EA2["AES(Key)"] --> EC2["Ciphertext A<br/>(identical!)"]
```

**Galois/Counter Mode (GCM) — encrypted and tamper-checked:**

```mermaid
flowchart LR
    G1["Nonce +<br/>Counter 1"] --> GA1["AES(Key)"] --> GX1["XOR with<br/>Plaintext 1"] --> GC1["Ciphertext 1"]
    G2["Nonce +<br/>Counter 2"] --> GA2["AES(Key)"] --> GX2["XOR with<br/>Plaintext 2"] --> GC2["Ciphertext 2"]
    GC1 --> GH["GHASH<br/>(+ Headers)"]
    GC2 --> GH
    GH --> TAG["128-Bit Auth Tag<br/>(Rejects Tampering)"]
```

### Why Authenticated Encryption Matters

One of the greatest engineering lessons of the last thirty years is that **encryption without authentication is dangerous**. Even if an attacker cannot read a ciphertext, if they can silently flip bits in transit and watch how the server reacts (for example, returning "bad padding" versus "bad checksum"), they can sometimes recover the plaintext byte by byte. **Authenticated Encryption with Associated Data (AEAD)**—represented by AES-GCM and ChaCha20-Poly1305—solves this structurally: the receiver checks the authentication tag *before* trusting or processing the decrypted bytes. If a single bit was altered, decryption fails immediately (as `Security01SymmetricCiphers.java` demonstrates with `AEADBadTagException`).

---

## 5. The Great Symmetric Ciphers: DES, Triple DES, AES, and ChaCha20-Poly1305

### DES: The Data Encryption Standard (1977)

In the early 1970s, the United States National Bureau of Standards (now NIST) asked industry for a standard cipher to protect non-classified government and banking data. IBM submitted a design called **Lucifer**, developed by Horst Feistel and his team. After review and modifications with the National Security Agency, it was published in **January 1977** as **Federal Information Processing Standard 46 (FIPS 46)**: the **Data Encryption Standard (DES)**.

- **Design:** A 16-round Feistel block cipher operating on **64-bit blocks** with a **56-bit effective key** (stored as 64 bits with 8 parity bits).
- **Historical verdict:** The internal mathematical design of DES (its substitution boxes) turned out to be remarkably resilient against differential cryptanalysis, an attack technique not publicly known until 1990. Its fatal flaw was its short **56-bit key**: there are only `2^56` (about 72 quadrillion) possible keys. In July 1998, the Electronic Frontier Foundation built a custom hardware machine ("Deep Crack") for under $250,000 that cracked a DES key by brute force in 56 hours.

### Triple DES (3DES)

To buy time while a replacement was chosen, engineers applied DES three times in sequence—**Encrypt with Key 1, Decrypt with Key 2, Encrypt with Key 3**—standardised in **FIPS 46-3 (October 1999)**. Using three distinct keys gave 168 nominal key bits (112 bits of effective security against meet-in-the-middle attacks). However, Triple DES was slow in software and still suffered from DES's small **64-bit block size** (which causes collisions after roughly 32 gigabytes of data under the same key, demonstrated by the 2016 Sweet32 attack). NIST formally deprecated Triple DES and disallowed it for new applications after 2023.

### AES: The Advanced Encryption Standard (2001)

In 1997, NIST opened a transparent, public international competition to replace DES. Fifteen candidate algorithms were submitted from around the world and scrutinised by cryptographers for three years. In October 2000, NIST selected **Rijndael**, designed by Belgian cryptographers **Joan Daemen** and **Vincent Rijmen**, and published it on **26 November 2001** as **FIPS 197: Advanced Encryption Standard (AES)**.

- **Block size:** Always **128 bits** (16 bytes), eliminating the 64-bit block-size problem of DES and Triple DES.
- **Key sizes:** **128 bits** (10 rounds), **192 bits** (12 rounds), or **256 bits** (14 rounds).
- **Structure:** Unlike DES's Feistel network, AES is a **Substitution-Permutation Network**. Each round treats the 16-byte block as a 4x4 grid of bytes and applies four clean steps:
  1. *SubBytes:* Replace each byte using a carefully chosen non-linear lookup table (the S-box).
  2. *ShiftRows:* Cyclically shift the rows of the 4x4 grid so bytes spread across columns.
  3. *MixColumns:* Mix each column mathematically so every output byte depends on all four bytes in that column.
  4. *AddRoundKey:* XOR the grid with the round key derived from the master secret key.
- **Hardware speed:** Modern Intel, AMD, and ARM processors include dedicated silicon instructions (AES-NI on x86, ARMv8 Crypto Extensions on ARM) that run AES-GCM at several gigabytes per second per core while resisting cache-timing side channels.

### ChaCha20 and Poly1305 (2008 to 2018)

What if a device—such as an older smartphone, a router, or a small embedded controller—does *not* have dedicated AES hardware instructions? Pure-software AES is either slower or harder to write without subtle timing leaks.

In 2008, cryptographer **Daniel J. Bernstein** published **ChaCha20**, a refined successor to his 2005 stream cipher **Salsa20**. ChaCha20 operates on a 4x4 matrix of 32-bit integers using only three simple processor instructions—**Add, Rotate, and XOR (ARX)**—which run in constant time on virtually every CPU ever built, with no lookup tables that could leak secrets through processor caches.

In 2014, Google paired ChaCha20 with Bernstein's fast one-time message authenticator **Poly1305** to speed up HTTPS on mobile Android devices. The IETF standardised the combination first in **RFC 7539 (May 2015)** and then in the updated **RFC 8439 (June 2018)**. Today, **AES-GCM** and **ChaCha20-Poly1305** stand side by side as the two universal symmetric authenticated ciphers of TLS 1.3.

| Cipher | Standard | Type | Block / Key Size | Status Today |
| --- | --- | --- | --- | --- |
| **DES** | NIST FIPS 46 (1977) | Block cipher | 64-bit block / 56-bit key | Broken (56-bit key too small); retired. |
| **Triple DES** | NIST FIPS 46-3 (1999) | Block cipher | 64-bit block / 112-bit effective | Deprecated and disallowed for new systems. |
| **RC4** | Proprietary (1987); banned RFC 7465 | Stream cipher | Variable key | Broken (statistical biases); banned in TLS. |
| **AES-GCM** | NIST FIPS 197 (2001) + SP 800-38D | Block cipher (AEAD) | 128-bit block / 128 or 256-bit key | Primary global standard; hardware-accelerated. |
| **ChaCha20-Poly1305** | IETF RFC 8439 (2018) | Stream cipher (AEAD) | 256-bit key / 96-bit nonce | Primary global standard; ideal in pure software. |

---

## 6. Public-Key Cryptography in Depth (With Worked Examples)

Symmetric ciphers require both sides to hold the same key. Public-key cryptography solves how two strangers establish that key and prove their identities over an untrusted network.

### 6.1 Diffie-Hellman Key Exchange (With a Real Worked Example)

Imagine Alice and Bob want to agree on a secret paint colour while an eavesdropper, Eve, watches everything they send through the post:

1. Alice and Bob publicly agree on a common starting colour: **yellow**.
2. Alice picks her own secret colour (**red**), mixes it with yellow to make **orange**, and mails orange to Bob.
3. Bob picks his own secret colour (**blue**), mixes it with yellow to make **green**, and mails green to Alice.
4. Eve sees yellow, orange, and green—but separating mixed paint back into its original colours is hard.
5. Alice mixes her secret red into Bob's green; Bob mixes his secret blue into Alice's orange. Both end up with the exact same **brown** (yellow + red + blue), which Eve cannot reproduce.

In mathematics, "mixing paint" is **modular exponentiation**: raising a number to a power and taking the remainder after dividing by a prime number `p`. Going forward (`g^a mod p`) is fast even for huge numbers; going backwards to find `a` (the **discrete logarithm problem**) is computationally infeasible when `p` is thousands of bits long.

#### Small-Number Worked Example (Verified in `Security02DiffieHellmanAndRsa.java`)

*(These tiny numbers are strictly for teaching so you can verify every step by hand. Real finite-field Diffie-Hellman uses primes of at least 2,048 bits, or switches to elliptic curves.)*

1. **Public agreement (visible to Eve):**
   - Prime modulus: `p = 23`
   - Base (generator): `g = 5`

2. **Private secrets (never transmitted):**
   - Alice secretly picks `a = 6`.
   - Bob secretly picks `b = 15`.

3. **Public values sent over the network:**
   - Alice computes `A = g^a mod p = 5^6 mod 23 = 15,625 mod 23 = 8`, and sends `8` to Bob.
   - Bob computes `B = g^b mod p = 5^15 mod 23 = 30,517,578,125 mod 23 = 19`, and sends `19` to Alice.

4. **Shared secret computed independently:**
   - Alice computes `s = B^a mod p = 19^6 mod 23 = 47,045,881 mod 23 = 2`.
   - Bob computes `s = A^b mod p = 8^15 mod 23 = 35,184,372,088,832 mod 23 = 2`.

5. **Result:** Both Alice and Bob hold the shared secret **`2`** (because `(g^b)^a = g^(a*b) = (g^a)^b mod p`). Eve only saw `p = 23`, `g = 5`, `A = 8`, and `B = 19`.

When a TLS server generates a fresh secret `a` and `b` for *every single connection* and throws them away afterwards, the exchange is called **Ephemeral Diffie-Hellman (DHE)** or **Ephemeral Elliptic-Curve Diffie-Hellman (ECDHE)**. This delivers **Forward Secrecy**: stealing the server's long-term certificate private key later cannot unlock past sessions.

---

### 6.2 RSA: Rivest-Shamir-Adleman (With a Real Worked Example)

RSA rests on a different one-way mathematical trapdoor: **multiplying two large prime numbers is instant, but factoring their product back into the two primes is extraordinarily hard.**

#### Small-Number Worked Example (Verified in `Security02DiffieHellmanAndRsa.java`)

*(Again, tiny numbers for hand calculation; real RSA uses 2,048-bit to 4,096-bit moduli and randomised padding such as OAEP or PSS.)*

1. **Choose two secret prime numbers:**
   - `p = 61` and `q = 53`.

2. **Compute the public modulus `n`:**
   - `n = p * q = 61 * 53 = 3,233`.

3. **Compute Euler's totient `phi(n) = (p - 1) * (q - 1)`:**
   - `phi(n) = 60 * 52 = 3,120`. (This stays secret; anyone who knows `phi(n)` can derive the private key.)

4. **Choose a public exponent `e`** that shares no common factors with `3,120`:
   - `e = 17`. (In real life, `65,537` is the standard choice.)
   - **Public key:** `(n = 3,233, e = 17)`.

5. **Compute the private exponent `d`** such that `(e * d) mod 3,120 = 1`:
   - `17 * 2,753 = 46,801 = (15 * 3,120) + 1`, so `d = 2,753`.
   - **Private key:** `(n = 3,233, d = 2,753)`.

6. **Encrypt a message `m = 65`** (the ASCII code for the letter `A`):
   - `c = m^e mod n = 65^17 mod 3,233 = 2,790`.
   - Anyone with the public key can turn `65` into `2,790`.

7. **Decrypt ciphertext `c = 2,790`** using the private key:
   - `m = c^d mod n = 2,790^2,753 mod 3,233 = 65`.

**How RSA Digital Signatures Work:** Instead of encrypting the whole document, the signer computes a short cryptographic hash of the document (for example SHA-256), pads it safely, and applies the **private exponent `d`** to produce a signature. Any verifier applies the **public exponent `e`** and checks that the result matches their own SHA-256 hash of the document. In TLS 1.3, RSA is no longer used for key exchange at all—it is used purely for **digital signatures** that prove the server's identity.

---

### 6.3 The Digital Signature Algorithm (DSA)

Published by NIST in **FIPS 186 (May 1994)**, **DSA** uses modular exponentiation (like Diffie-Hellman) to sign hashes of messages. To sign a message, DSA generates a fresh random per-signature secret number `k`. That design detail became a famous cautionary tale in security engineering: if a signer ever reuses the same random number `k` across two different signatures—or uses a predictable random-number generator—an observer can solve two simple linear equations and recover the permanent private signing key directly. (The same rule applies to Elliptic-Curve DSA, which is why modern implementations often derive `k` deterministically using RFC 6979, or prefer Ed25519.) Classic finite-field DSA is largely retired today in favour of elliptic-curve signatures and post-quantum signatures.

---

### 6.4 Elliptic-Curve Cryptography (ECDH and ECDSA)

As computers grew faster, keeping classical Diffie-Hellman and RSA safe required larger and larger keys: 512 bits in the 1990s, 1,024 bits in the 2000s, and 2,048 to 3,072 bits today. Big keys make handshakes slower and larger.

**Elliptic-Curve Cryptography**, proposed independently by Neal Koblitz and Victor Miller in 1985, replaces ordinary modular multiplication with point addition on a smooth algebraic curve defined over a finite field. Because the best known classical attacks on elliptic curves are much less efficient than factoring large integers, elliptic curves achieve **equivalent classical security with dramatically smaller keys**:

| Classical Security Level | RSA / Finite-Field Diffie-Hellman Key Size | Elliptic-Curve Key Size | Symmetric Cipher Equivalent |
| --- | --- | --- | --- |
| **112 bits** | 2,048 bits | 224 bits | Triple DES (legacy) |
| **128 bits** | 3,072 bits | 256 bits (e.g., `secp256r1`, `X25519`) | AES-128 |
| **192 bits** | 7,680 bits | 384 bits (e.g., `secp384r1`) | AES-192 |
| **256 bits** | 15,360 bits | 521 bits (`secp521r1`) | AES-256 |

Two elliptic-curve algorithms dominate modern TLS:

- **Elliptic-Curve Diffie-Hellman (ECDH / ECDHE):** Specifically **X25519** (based on Daniel Bernstein's Curve25519, RFC 7748) and NIST's **`secp256r1`** (also called P-256).
- **Elliptic-Curve Digital Signature Algorithm (ECDSA)** and **Edwards-Curve Digital Signature Algorithm (Ed25519, RFC 8032):** Fast, compact signatures used in modern web certificates and SSH keys.

---

### 6.5 Certificates, Certificate Authorities, and the Chain of Trust

Diffie-Hellman and RSA have one subtle gap if used alone: **how do you know that a public key actually belongs to `bank.example.com` and not to an attacker sitting in the middle of the network?**

The answer is **Public Key Infrastructure (PKI)** and **X.509 digital certificates**. A certificate is a small signed document stating: *"I, a trusted Certificate Authority, have verified that this public key belongs to `bank.example.com`, valid from date X to date Y."*

Your operating system, web browser, and Java Development Kit (`cacerts`) ship with a curated list of roughly 100 to 150 trusted **Root Certificate Authorities**. To keep those ultra-sensitive root keys offline in hardware vaults, roots sign **Intermediate Certificate Authorities**, which in turn sign individual **Server (Leaf) Certificates**.

```mermaid
flowchart TD
    Root["Root Certificate Authority<br/>(Pre-installed in OS / Browser / JDK cacerts trust store)<br/>Private key kept offline in hardware vault"]
    Inter["Intermediate Certificate Authority<br/>(Signed by Root CA)<br/>Issues day-to-day certificates"]
    Leaf["Server Leaf Certificate<br/>(Signed by Intermediate CA)<br/>Binds domain name to server public key"]
    Client["Client Verifies Chain During TLS Handshake<br/>1. Leaf signature valid under Intermediate?<br/>2. Intermediate signature valid under trusted Root?<br/>3. Domain name matches and dates not expired?"]
    Root -->|"signs"| Inter
    Inter -->|"signs"| Leaf
    Leaf -->|"sent in TLS handshake"| Client
```

Two modern milestones transformed certificates from an expensive, manual chore into universal infrastructure:

- **Let's Encrypt (launched 2015–2016):** Provided free, automated certificates via the Automated Certificate Management Environment (ACME) protocol, helping push global web traffic from under 40% HTTPS to well over 90%.
- **Certificate Transparency (RFC 6962 / RFC 9162):** Public, append-only cryptographic logs where Certificate Authorities must publish every web certificate they issue, making misissued or rogue certificates rapidly detectable.

---

## 7. Hash Functions and Message Authentication Codes

A **cryptographic hash function** takes an input of any size—a single word or a ten-gigabyte disk image—and distils it into a fixed-length digital fingerprint called a **digest** (for example, 256 bits = 32 bytes = 64 hexadecimal characters).

To be cryptographically secure, a hash function must have three properties:

1. **One-way (pre-image resistance):** Given a digest, you cannot reconstruct the original input.
2. **Avalanche effect:** Changing a single bit of the input scrambles roughly half of the output bits completely (as `Security03HashingAndHmac.java` demonstrates: changing a full stop `.` to an exclamation mark `!` flips 136 out of 256 bits).
3. **Collision resistance:** It must be infeasible to find two different inputs that produce the exact same digest.

### The Hash Timeline: MD5, SHA-1, SHA-2, and SHA-3

| Hash Family | Year | Digest Size | Historical Role and Status Today |
| --- | --- | --- | --- |
| **MD5** | 1992 (RFC 1321) | 128 bits | Designed by Ron Rivest; used heavily in SSL 2.0/3.0 and early file checksums. Practical collision attacks were demonstrated in 2004, and researchers forged a rogue Certificate Authority certificate using MD5 collisions in 2008. **Retired for all security uses.** |
| **SHA-1** | 1995 (FIPS 180-1) | 160 bits | Used widely in TLS 1.0–1.2 certificates and Git commits. Theoretical weaknesses appeared in 2005, and Google and CWI Amsterdam demonstrated a practical collision between two PDF files ("SHAttered") in February 2017. **Retired for certificates and TLS.** |
| **SHA-2** (`SHA-256`, `SHA-384`, `SHA-512`) | 2001 (FIPS 180-2; current FIPS 180-4) | 224 to 512 bits | The workhorse of modern computing: TLS 1.2/1.3, code signing, software checksums, and certificate chains. **Secure and recommended.** |
| **SHA-3** (`SHA3-256`, `SHA3-512`) | August 2015 (FIPS 202) | 224 to 512 bits | Selected via a public NIST competition as an independent backup to SHA-2. Built on the **Keccak sponge construction**—a completely different internal design from SHA-2's Merkle-Damgard structure—so a mathematical breakthrough against SHA-2 would not affect SHA-3. **Secure and recommended.** |

### Message Authentication Codes (HMAC)

A plain hash detects accidental corruption, but it cannot stop a deliberate attacker: if someone modifies your message in transit, they can simply compute a new SHA-256 hash of their forged message and replace the old hash.

A **Keyed-Hash Message Authentication Code (HMAC, RFC 2104)** mixes a **shared secret key** into the hash function twice (an inner pass and an outer pass). Without knowing the secret key, an attacker cannot forge a valid HMAC tag. When checking a received tag, programs must always use a **constant-time comparison** (such as `MessageDigest.isEqual` in Java) so that tiny timing differences do not leak how many leading bytes matched.

---

## 8. Cipher Suites: Putting the Pieces Together

When a client connects to a server, both sides must agree on which algorithms to use together. That bundle of choices is called a **cipher suite**.

### Reading a TLS 1.2 Cipher Suite Name

In TLS 1.2 and earlier, a single cipher suite name packed four separate decisions into one long string. Take this widely used TLS 1.2 suite:

`TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384`

Read from left to right, every piece tells a clear story:

- **`TLS`** — The protocol family.
- **`ECDHE`** — **Key exchange:** Ephemeral Elliptic-Curve Diffie-Hellman (gives Forward Secrecy).
- **`RSA`** — **Authentication:** The server proves its identity with an RSA certificate and signature.
- **`AES_256_GCM`** — **Bulk symmetric cipher:** 256-bit AES in Galois/Counter Mode (authenticated encryption).
- **`SHA384`** — **Hash / Pseudorandom Function:** SHA-384 used for the handshake transcript and key derivation.

### How TLS 1.3 Simplified Cipher Suites

Because TLS 1.2 bundled key exchange, certificate type, bulk cipher, and hash into one name, servers ended up juggling dozens of combinations—many of them legacy traps. TLS 1.3 (RFC 8446) broke that knot cleanly:

1. **Key exchange** is negotiated separately through the `supported_groups` extension (for example `X25519` or `X25519MLKEM768`), and is *always* ephemeral.
2. **Authentication** is negotiated separately through the `signature_algorithms` extension (for example RSA-PSS, ECDSA, or Ed25519).
3. The **cipher suite name** now specifies *only* the authenticated symmetric cipher and the hash function.

**TLS 1.2 cipher suite — all four choices bundled into one name:**

```mermaid
flowchart LR
    A1["TLS_"] --> A2["ECDHE<br/>(Key Exchange)"] --> A3["RSA<br/>(Server Auth)"] --> A4["WITH_AES_256_GCM<br/>(Bulk AEAD Cipher)"] --> A5["SHA384<br/>(Hash / PRF)"]
```

**TLS 1.3 cipher suite — cleanly separated:**

```mermaid
flowchart LR
    B1["TLS_"] --> B2["AES_256_GCM<br/>(Bulk AEAD Cipher Only)"] --> B3["SHA384<br/>(Hash / HKDF)"]
    B4["Key Exchange (e.g. X25519MLKEM768) and Signature Algorithm<br/>negotiated independently in handshake extensions"]
```

As a result, TLS 1.3 defines just five cipher suites in RFC 8446, and **OpenJDK 27 enables the three primary ones by default** (verified in `Security04TlsCipherSuitesAndGroups.java`):

1. `TLS_AES_256_GCM_SHA384`
2. `TLS_AES_128_GCM_SHA256`
3. `TLS_CHACHA20_POLY1305_SHA256`

---

## 9. Where Security Is Heading: Post-Quantum Cryptography, Passkeys, and the Next Decade

Modern cryptography has solved the weaknesses of the 1990s SSL era remarkably well—yet the largest transition in the history of public-key cryptography is already under way.

### 9.1 The Quantum Threat and Harvest Now, Decrypt Later

In 1994, mathematician **Peter Shor** proved that a sufficiently large, fault-tolerant **quantum computer** could factor large integers and compute discrete logarithms exponentially faster than any classical computer. That single theoretical result threatens **RSA, Diffie-Hellman, DSA, ECDH, and ECDSA** alike.

By contrast, symmetric ciphers and hashes are far more resilient. **Lov Grover's** 1996 quantum search algorithm gives at most a quadratic speed-up against brute-force search—meaning doubling the key size (for example using **AES-256** and **SHA-256 / SHA-384**) keeps symmetric cryptography comfortably secure even against a large quantum computer.

Even though a cryptographically relevant quantum computer does not exist in December 2026, migration cannot wait. Adversaries can record encrypted traffic today—medical records, financial deals, diplomatic messages—and store it until a future quantum computer can break the classical key exchange. This threat is called **Harvest Now, Decrypt Later**.

### 9.2 NIST's Finalised Post-Quantum Standards (August 2024 and Beyond)

After an eight-year open international evaluation of 82 candidate submissions, **NIST released its first three finalised post-quantum cryptography standards on 13 August 2024**:

| Standard | Full Name | Role | Mathematical Family |
| --- | --- | --- | --- |
| **FIPS 203** | **ML-KEM** (Module-Lattice-Based Key-Encapsulation Mechanism, formerly CRYSTALS-Kyber) | General encryption / key establishment | Structured lattices |
| **FIPS 204** | **ML-DSA** (Module-Lattice-Based Digital Signature Algorithm, formerly CRYSTALS-Dilithium) | Primary digital signatures | Structured lattices |
| **FIPS 205** | **SLH-DSA** (Stateless Hash-Based Digital Signature Algorithm, formerly SPHINCS+) | Backup digital signatures | Cryptographic hashes (no lattice assumptions) |

To ensure diversity if a flaw were ever found in lattice mathematics, NIST also selected **HQC** (Hamming Quasi-Cyclic, a code-based key encapsulation algorithm) in **March 2025** as a fifth post-quantum algorithm for standardisation as a backup to ML-KEM.

### 9.3 Hybrid Key Exchange in Browsers and in Java 24 to 27

Rather than trusting brand-new post-quantum mathematics on its own overnight, the internet is adopting **hybrid key exchange**: combining a battle-tested classical algorithm (**X25519**) with a quantum-resistant algorithm (**ML-KEM-768**) into a single TLS 1.3 named group called **`X25519MLKEM768`**. An attacker would have to break *both* algorithms to compromise the session secret.

Major browsers (including Chrome, Edge, and Firefox) and large content-delivery networks have already deployed `X25519MLKEM768` across a large share of web traffic. On the **Java platform**, the transition progressed step by step across three releases:

- **Java 21 (JEP 452, September 2023):** Introduced the standard `javax.crypto.KEM` Key Encapsulation Mechanism API—the foundation for post-quantum key exchange.
- **Java 24 (JEP 496 and JEP 497, March 2025):** Added standard-library implementations of **ML-KEM** (FIPS 203) and **ML-DSA** (FIPS 204).
- **Java 27 (JEP 527, September 2026):** Delivered **Post-Quantum Hybrid Key Exchange for TLS 1.3** in `javax.net.ssl`, adding `X25519MLKEM768`, `SecP256r1MLKEM768`, and `SecP384r1MLKEM1024`, with **`X25519MLKEM768` placed first in the default preference list** so Java applications gain quantum-resistant TLS automatically without code changes.

The main engineering trade-off of post-quantum algorithms is **size**: as `Security05PostQuantumMlKemAndMlDsa.java` measures directly on OpenJDK 27, an ML-KEM-768 public key is **1,206 bytes** (versus 32 bytes for X25519), and an ML-DSA-65 signature is **3,309 bytes** (versus 64 bytes for Ed25519). Network stacks and certificate chains are being tuned to carry those larger keys smoothly.

### 9.4 Passkeys, Hardware Roots of Trust, and Shorter Certificates

Three other shifts are reshaping everyday security alongside post-quantum cryptography:

1. **Passkeys (FIDO2 and WebAuthn):** Passwords fail because humans reuse them and phishing sites can trick users into typing them. **Passkeys** replace passwords with public-key cryptography built into your phone, laptop, or hardware security key: the private key never leaves the device, and the browser binds every login challenge to the exact website domain, making traditional phishing pages useless. The World Wide Web Consortium published **Web Authentication (WebAuthn) Level 3** as a W3C Recommendation on **25 August 2026**.
2. **Shorter-Lived, Automated Certificates:** Browser root programmes are steadily shortening maximum TLS certificate lifetimes (moving from years down toward months and weeks), pushing organisations toward full automation so key rotation becomes routine rather than an emergency.
3. **Memory Safety and Hardware Isolation:** Because many real-world breaches stem from buffer overflows and use-after-free bugs rather than broken mathematics, industry is shifting critical security parsers toward memory-safe languages (including Java and Rust) and hardware-backed key storage (Trusted Platform Modules and Secure Enclaves).

---

## 10. Runnable Java Standard-Library Examples (File by File)

All five teaching programs below live in `/workspace/dframework-docs/knowledge-base/examples/security-history/`. Every program uses only the standard Java library—no third-party jars—and generates fresh temporary toy keys in memory at run time without storing or printing secrets.

### How to Compile and Run All Five Examples (OpenJDK 27)

```bash
mkdir -p /tmp/sec-classes
/tmp/jdk-27/bin/javac -d /tmp/sec-classes \
  /workspace/dframework-docs/knowledge-base/examples/security-history/*.java

/tmp/jdk-27/bin/java -cp /tmp/sec-classes Security01SymmetricCiphers
/tmp/jdk-27/bin/java -cp /tmp/sec-classes Security02DiffieHellmanAndRsa
/tmp/jdk-27/bin/java -cp /tmp/sec-classes Security03HashingAndHmac
/tmp/jdk-27/bin/java -cp /tmp/sec-classes Security04TlsCipherSuitesAndGroups
/tmp/jdk-27/bin/java -cp /tmp/sec-classes Security05PostQuantumMlKemAndMlDsa
```

---

### File 1: `Security01SymmetricCiphers.java` — AES-256-GCM and ChaCha20-Poly1305

Demonstrates both modern TLS 1.3 symmetric authenticated ciphers using `javax.crypto.Cipher`, including Associated Data (`updateAAD`) and a deliberate 1-bit tamper test proving that `AES/GCM/NoPadding` rejects modified ciphertext with `AEADBadTagException`.

Key excerpt:
```java
// A nonce ("number used once") must NEVER be reused with the same key in GCM.
byte[] nonce = new byte[12];
secureRandom.nextBytes(nonce);

Cipher encryptor = Cipher.getInstance("AES/GCM/NoPadding");
encryptor.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));
encryptor.updateAAD(associatedData);
byte[] ciphertextWithTag = encryptor.doFinal(plaintext);
```

Observed output on OpenJDK 27.0.1.1:
```text
=== 1. AES-256 in Galois/Counter Mode (AES-GCM) ===
Plaintext length:  88 bytes
Ciphertext + tag:  104 bytes (plaintext + 16-byte authentication tag)
Decrypted text:    DFramework knowledge base: authenticated encryption protects both secrecy and integrity.
Tamper test:       REJECTED as expected (AEADBadTagException)

=== 2. ChaCha20-Poly1305 (RFC 8439) ===
Ciphertext + tag:  104 bytes (plaintext + 16-byte Poly1305 tag)
Decrypted text:    DFramework knowledge base: authenticated encryption protects both secrecy and integrity.
```

---

### File 2: `Security02DiffieHellmanAndRsa.java` — Worked Examples Plus Real X25519 and RSA

Part A verifies the small-number Diffie-Hellman (`p = 23, g = 5`) and RSA (`p = 61, q = 53`) worked examples from Section 6 using `java.math.BigInteger.modPow`. Part B runs real standard-library **X25519** key agreement (`javax.crypto.KeyAgreement`) and **2048-bit RSA** digital signing and verification (`SHA256withRSA`).

Observed output on OpenJDK 27.0.1.1:
```text
=== Part A1: Small-Number Diffie-Hellman Worked Example (Teaching Only) ===
Public parameters:  p = 23, g = 5
Alice sends A = 5^6 mod 23  = 8
Bob   sends B = 5^15 mod 23 = 19
Alice computes B^6 mod 23   = 2
Bob   computes A^15 mod 23  = 2
Both derived the same secret: true

=== Part A2: Small-Number RSA Worked Example (Teaching Only) ===
Modulus n = 61 * 53 = 3233, totient = 3120
Public exponent e = 17, private exponent d = 2753
Message m = 65 -> ciphertext c = m^e mod n = 2790
Decrypted c^d mod n = 65 (matches original: true)

=== Part B1: Real X25519 Elliptic-Curve Diffie-Hellman ===
Shared secret length: 32 bytes (256 bits)
Secrets match exactly: true

=== Part B2: Real 2048-Bit RSA Digital Signature (SHA256withRSA) ===
Signature length:             256 bytes (2048 bits)
Original document verified:   true
Altered document verified:    false
```

---

### File 3: `Security03HashingAndHmac.java` — SHA-256, SHA3-256, Avalanche Effect, and HMAC

Demonstrates `java.security.MessageDigest` for SHA-256 and SHA3-256, counts how many of the 256 digest bits flip when a single punctuation mark changes, and shows `javax.crypto.Mac` with `HmacSHA256` verified in constant time via `MessageDigest.isEqual`.

Observed output on OpenJDK 27.0.1.1:
```text
=== 1. SHA-256 and the Avalanche Effect ===
Original text:  Transport Layer Security protects data in transit.
SHA-256:        7a4dacff55e41642ad8e4f9f9987f004b000d59e59b323876b799623be347fa8
Modified text:  Transport Layer Security protects data in transit!
SHA-256:        5fb56585ae7f1bf325b7ae42d56d7a85756b2e51c2cfe940146c3bd0bf4421a8
Bits changed:   136 out of 256

=== 2. SHA3-256 (NIST FIPS 202, Keccak Sponge Construction) ===
SHA3-256:       2404e333872a843b159d4f2c5e0135fe1af02127441e573b8b4f3ced902779e6

=== 3. Keyed-Hash Message Authentication Code (HMAC-SHA256) ===
HMAC-SHA256 tag length:  32 bytes (256 bits)
Constant-time match:     true
```

---

### File 4: `Security04TlsCipherSuitesAndGroups.java` — Live TLS Defaults and JEP 527 in OpenJDK 27

Inspects `SSLContext.getDefault().getDefaultSSLParameters()` without making any network call. It confirms directly on OpenJDK 27.0.1.1 that only TLS 1.3 and TLS 1.2 are enabled by default, lists the three TLS 1.3 suites alongside a sample of TLS 1.2 suites, and prints the default key-exchange named groups led by Java 27's post-quantum hybrid group **`X25519MLKEM768`**.

Observed output on OpenJDK 27.0.1.1:
```text
=== 1. Default Enabled TLS Protocols (OpenJDK 27.0.1.1+4-22) ===
Protocols: [TLSv1.3, TLSv1.2]

=== 2. Default TLS 1.3 Cipher Suites (3 enabled) ===
  TLS_AES_256_GCM_SHA384
  TLS_AES_128_GCM_SHA256
  TLS_CHACHA20_POLY1305_SHA256

=== 3. Sample of Default TLS 1.2 Cipher Suites (of 31 total) ===
  TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384
  TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256
  TLS_ECDHE_ECDSA_WITH_CHACHA20_POLY1305_SHA256
  TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384
  TLS_ECDHE_RSA_WITH_CHACHA20_POLY1305_SHA256
  TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256

=== 4. Default Key-Exchange Named Groups (JEP 527 in Java 27) ===
Configured named groups: [X25519MLKEM768, x25519, secp256r1, secp384r1, secp521r1, x448, ffdhe2048, ffdhe3072, ffdhe4096]
```

---

### File 5: `Security05PostQuantumMlKemAndMlDsa.java` — ML-KEM-768 and ML-DSA-65

Runs NIST's finalised post-quantum algorithms directly through the Java standard library: `javax.crypto.KEM` with `ML-KEM-768` (JEP 496) and `java.security.Signature` with `ML-DSA-65` (JEP 497), reporting exact encoded public-key, encapsulation, and signature sizes.

Observed output on OpenJDK 27.0.1.1:
```text
=== 1. Post-Quantum Key Encapsulation: ML-KEM-768 (FIPS 203 / JEP 496) ===
Public key encoded length:    1206 bytes
Encapsulation message length: 1088 bytes
Shared secret length:         32 bytes (256 bits)
Shared secrets match:         true

=== 2. Post-Quantum Digital Signature: ML-DSA-65 (FIPS 204 / JEP 497) ===
Public key encoded length:    1974 bytes
Signature length:             3309 bytes
Signature verified:           true
```

---

## 11. Sources and Primary Standards

### Foundational Papers
- W. Diffie and M. E. Hellman, *New Directions in Cryptography*, IEEE Transactions on Information Theory, Vol. IT-22, No. 6, November 1976.
- R. L. Rivest, A. Shamir, and L. Adleman, *A Method for Obtaining Digital Signatures and Public-Key Cryptosystems*, Communications of the ACM, Vol. 21, No. 2, February 1978 (MIT Laboratory for Computer Science Technical Memo, April 1977).
- D. J. Bernstein, *ChaCha, a variant of Salsa20*, January 2008.

### Internet Engineering Task Force (IETF) Requests for Comments
- **RFC 2104** (February 1997): *HMAC: Keyed-Hashing for Message Authentication*.
- **RFC 2246** (January 1999): *The TLS Protocol Version 1.0* (T. Dierks, C. Allen).
- **RFC 4346** (April 2006): *The Transport Layer Security (TLS) Protocol Version 1.1* (T. Dierks, E. Rescorla).
- **RFC 5246** (August 2008): *The Transport Layer Security (TLS) Protocol Version 1.2* (T. Dierks, E. Rescorla).
- **RFC 6101** (August 2011): *The Secure Sockets Layer (SSL) Protocol Version 3.0* (Historic record of Netscape's November 1996 specification; A. Freier, P. Karlton, P. Kocher).
- **RFC 6176** (March 2011): *Prohibiting Secure Sockets Layer (SSL) Version 2.0*.
- **RFC 7465** (February 2015): *Prohibiting RC4 Cipher Suites*.
- **RFC 7568** (June 2015): *Deprecating Secure Sockets Layer Version 3.0* (R. Barnes, M. Thomson, A. Pironti, A. Langley).
- **RFC 8439** (June 2018, obsoletes RFC 7539): *ChaCha20 and Poly1305 for IETF Protocols* (Y. Nir, A. Langley).
- **RFC 8446** (August 2018): *The Transport Layer Security (TLS) Protocol Version 1.3* (E. Rescorla).
- **RFC 8996** (March 2021): *Deprecating TLS 1.0 and TLS 1.1* (K. Moriarty, S. Farrell).

### National Institute of Standards and Technology (NIST) Publications
- **FIPS 46** (January 1977) and **FIPS 46-3** (October 1999, withdrawn 2005): *Data Encryption Standard (DES)* and *Triple DES*.
- **FIPS 186** (May 1994, through FIPS 186-5): *Digital Signature Standard (DSS)*.
- **FIPS 197** (26 November 2001): *Advanced Encryption Standard (AES)*.
- **FIPS 180-4** (current SHA-2 specification) and **FIPS 202** (August 2015): *SHA-3 Standard: Permutation-Based Hash and Extendable-Output Functions*.
- **FIPS 203, FIPS 204, and FIPS 205** (13 August 2024): *ML-KEM*, *ML-DSA*, and *SLH-DSA* Post-Quantum Cryptography Standards; NIST HQC fourth-round selection announcement (March 2025).

### OpenJDK and Web Standards
- **OpenJDK JEP 452** (Java 21): *Key Encapsulation Mechanism API*.
- **OpenJDK JEP 496** (Java 24): *Quantum-Resistant Module-Lattice-Based Key Encapsulation Mechanism*.
- **OpenJDK JEP 497** (Java 24): *Quantum-Resistant Module-Lattice-Based Digital Signature Algorithm*.
- **OpenJDK JEP 527** (Java 27): *Post-Quantum Hybrid Key Exchange for TLS 1.3*.
- **W3C Web Authentication (WebAuthn) Level 3** (W3C Recommendation, 25 August 2026).
