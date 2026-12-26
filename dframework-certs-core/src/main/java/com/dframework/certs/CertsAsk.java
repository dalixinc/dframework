package com.dframework.certs;

/**
 * What Certificate Inspector's <b>Explain with AI</b> menu can ask about a chain, in menu order. Each has its own
 * instructions; {@link CertsExplainPrompt} adds what they share.
 */
public enum CertsAsk {

    /** The general explanation, and what the menu starts with. */
    EXPLAIN("Explain the chain", "What it is, whether anything is wrong, and what to do",
            "Explain this certificate chain and whether anything needs doing.", """
            Cover:
            - what the chain is: who the server's certificate is for, who signed it, and how it leads \
            to a trusted root (or why it doesn't)
            - whether anything is wrong or about to be: expiry, a name that doesn't match, a missing \
            intermediate, a self-signed certificate, a weak key or old signature algorithm
            - what to do, if anything, for the person who runs the server and for someone just visiting it
            - when the chain is fine, say so plainly and briefly
            """, "about 150 to 250 words"),

    SIMPLY("Explain simply", "In everyday words, for someone new to certificates",
            "Explain this certificate chain in everyday words, for someone who has never met one.", """
            Your reader has never met a certificate. Cover:
            - what a certificate is for, in a sentence or two
            - what this chain says about this server, and whether they can trust it
            - the one thing to do, if there is anything to do

            Use everyday words. When a technical term can't be avoided, say what it means where it first \
            appears.
            """, "about 100 to 150 words"),

    TECHNICAL("Full technical detail", "Every certificate, key, signature and date, for an expert",
            "Go through this certificate chain in full technical detail.", """
            Your reader is an expert. Go through each certificate in order, from the server's own to the root:
            - who it is for and who issued it, its names, its dates, its key and signature algorithm, and \
            whether it can sign others
            - how it links to the next one, and which certificates the server sent and which came from the \
            trust store
            - what the TLS version and cipher suite agreed mean
            - anything unusual, and what it would affect
            """, "at most about 500 words"),

    FIX("What's wrong and how to fix it", "Each problem, its cause and the steps to put it right",
            "Say what is wrong with this certificate chain and how to fix it.", """
            Start with whether anything is wrong. If nothing is, say so in a sentence or two, mention \
            anything that will need doing soon, and stop: don't look for problems that aren't there.

            For each problem, most serious first:
            - what is wrong, and what visitors to the server see because of it
            - the likely cause
            - the steps to fix it, for the person who runs the server
            - how to check that it worked
            """, "at most about 350 words"),

    RENEW("How to renew it", "When, with whom, and the steps",
            "Say how to renew this server's certificate.", """
            Cover:
            - when the server's certificate expires, how long that leaves, and when to renew
            - who issued it, and how certificates from that issuer are usually renewed: automatically, for \
            example with an ACME client such as Certbot, or by hand with a new signing request
            - the steps, in order, including installing the intermediate certificates and reloading the server
            - how to check that the new certificate is in use

            You can't see which server software or renewal tool is in use, so say what depends on it and \
            don't guess. If the certificate looks managed by a hosting company or content network, say that \
            they may renew it themselves.
            """, "at most about 350 words"),

    SECURITY("Security check", "How strong the keys, signatures and connection are",
            "Check how secure this certificate chain and connection are.", """
            Start with a one-line verdict. Then judge, from what is shown:
            - each key's type and size, and each signature algorithm
            - the TLS version and cipher suite agreed
            - how long the certificates last, and which names the server's certificate covers, including \
            wildcards
            - whether the chain is trusted
            Say what to improve, most important first, or that nothing needs improving.

            End with what this check can't tell: it shows one connection, so not which other TLS versions \
            and ciphers the server accepts, nor whether a certificate has been revoked.
            """, "at most about 300 words");

    private final String title;
    private final String hint;
    private final String request;
    private final String instructions;
    private final String length;

    CertsAsk(String title, String hint, String request, String instructions, String length) {
        this.title = title;
        this.hint = hint;
        this.request = request;
        this.instructions = instructions;
        this.length = length;
    }

    /** The menu item's words. */
    public String title() {
        return title;
    }

    /** The menu item's tooltip. */
    public String hint() {
        return hint;
    }

    /** Its name in the command palette. */
    public String command() {
        return this == EXPLAIN ? "Explain Chain with AI" : "Ask AI: " + title;
    }

    String request() {
        return request;
    }

    String instructions() {
        return instructions;
    }

    String length() {
        return length;
    }
}
