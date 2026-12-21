package com.dframework.webapi;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Semaphore;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandLines;
import com.dframework.core.exec.CommandRunner;
import com.dframework.sig.Gpg;
import com.dframework.sig.GpgKey;
import com.dframework.sig.GpgKeyring;
import com.dframework.sig.GpgListener;
import com.dframework.sig.GpgReport;
import com.dframework.sig.SigInfo;
import com.dframework.sig.SigSetup;

/**
 * Signature Manager's Keys tab for DFramework Web's Local mode: this computer's GPG keyring, listed with the desktop
 * Signature Manager's own engine. It only reads, as the desktop does.
 *
 * <table>
 *   <caption>What it answers, both GET</caption>
 *   <tr><td>{@code sig/keys}</td><td>the keyring's public and private keys, with the desktop's wording</td></tr>
 *   <tr><td>{@code sig/key?fingerprint=…}</td><td>a public key as armoured text, as the desktop's key window shows
 *       it. The fingerprint must be 40 or 64 hex digits and on the keyring as a public key. A private key is never
 *       written out.</td></tr>
 * </table>
 *
 * <p>gpg runs with an argument list, never a shell, with the desktop's flags: {@code --batch --no-tty}, and nothing
 * that imports, exports secrets, signs, trusts or fetches. With no keyring yet, nothing runs at all, so asking never
 * creates one. Each gpg command is audited as the desktop audits it, with {@code "via": "DFramework Web"} added.
 */
public final class SigEndpoint {

    /** How many gpg requests may run at once. More are refused until one finishes. */
    public static final int AT_ONCE = 2;

    private static final Set<String> KEY_PARAMETERS = Set.of("fingerprint");

    /** An answer: the HTTP status and the JSON object to send. */
    public record Answer(int status, Map<String, Object> body) {
    }

    private final AuditLog audit;
    private final SigSetup setup;
    private final Semaphore slots = new Semaphore(AT_ONCE);

    /** The keyring gpg uses here, recorded in {@code audit}. */
    public SigEndpoint(AuditLog audit) {
        this(audit, SigSetup.current());
    }

    /** For tests: {@code setup} names the environment, so the keyring is a throwaway one. */
    SigEndpoint(AuditLog audit, SigSetup setup) {
        this.audit = audit;
        this.setup = setup;
    }

    /** Whether gpg is installed. Part of {@code /dframework-api/status}. */
    public Map<String, Object> status() {
        Map<String, Object> body = new LinkedHashMap<>();
        boolean found = setup.findGpg().isPresent();
        body.put("gpgFound", found);
        if (!found) {
            body.put("missingGpg", GpgReport.MISSING_GPG);
        }
        return body;
    }

    /** Lists the keyring's keys. */
    public Answer keys(String rawQuery) {
        if (rawQuery != null && !rawQuery.isEmpty()) {
            return refused(400, "Listing the keys takes nothing more.");
        }
        Optional<Gpg> gpg = setup.findGpg();
        if (gpg.isEmpty()) {
            return missing();
        }
        if (!slots.tryAcquire()) {
            return refused(429, AT_ONCE + " gpg requests are running already. Try again when one has finished.");
        }
        try {
            GpgKeyring.Listing listing = GpgKeyring.list(gpg.get(), setup.runner(), setup.keyringHome(), auditing());
            ZoneId zone = ZoneId.systemDefault();
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("ok", listing.problem().isEmpty());
            body.put("statusText", GpgReport.keysStatus(listing));
            body.put("problem", listing.problem());
            body.put("keyring", setup.keyringHome().toString());
            body.put("commands", listing.commands().stream().map(CommandLines::display).toList());
            body.put("output", listing.output());
            List<Map<String, Object>> keys = new ArrayList<>();
            for (GpgKey k : listing.keys()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("kind", k.kind().name().toLowerCase(Locale.ROOT));
                row.put("label", k.kind().label());
                row.put("owner", k.owner());
                row.put("fingerprint", k.fingerprint());
                row.put("keyId", k.keyId());
                row.put("algorithm", k.algorithm());
                row.put("state", GpgReport.state(k, zone));
                row.put("uses", GpgReport.uses(k.capabilities()));
                row.put("created", k.created().toString());
                row.put("expires", k.expires().map(Object::toString).orElse(""));
                row.put("userIds", k.userIds());
                List<List<String>> details = new ArrayList<>();
                GpgReport.keyDetails(k, zone).forEach(e -> details.add(List.of(e.getKey(), e.getValue())));
                row.put("details", details);
                keys.add(row);
            }
            body.put("keys", keys);
            return new Answer(200, body);
        } finally {
            slots.release();
        }
    }

    /** A public key on the keyring, as armoured text. */
    public Answer key(String rawQuery) {
        Query query = Query.read(rawQuery, KEY_PARAMETERS);
        if (query.refusal().isPresent()) {
            return refused(400, query.refusal().get());
        }
        String fingerprint = query.get("fingerprint").toUpperCase(Locale.ROOT);
        if (!fingerprint.matches("[0-9A-F]{40}|[0-9A-F]{64}")) {
            return refused(400, "A key's fingerprint is 40 (or 64) hex digits.");
        }
        Optional<Gpg> gpg = setup.findGpg();
        if (gpg.isEmpty()) {
            return missing();
        }
        if (!slots.tryAcquire()) {
            return refused(429, AT_ONCE + " gpg requests are running already. Try again when one has finished.");
        }
        try {
            GpgKeyring.Listing listing = GpgKeyring.list(gpg.get(), setup.runner(), setup.keyringHome(), auditing());
            Optional<GpgKey> key = GpgKeyring.find(listing, fingerprint, GpgKey.Kind.PUBLIC);
            if (key.isEmpty()) {
                boolean secret = GpgKeyring.find(listing, fingerprint, GpgKey.Kind.PRIVATE).isPresent();
                return refused(404, secret ? GpgReport.PRIVATE_NOT_SHOWN : "That key isn't on the keyring.");
            }
            GpgKeyring.Shown shown = GpgKeyring.show(gpg.get(), setup.runner(), key.get(), auditing());
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("ok", shown.problem().isEmpty());
            body.put("command", CommandLines.display(shown.command()));
            body.put("armour", shown.armour());
            body.put("problem", shown.problem());
            return new Answer(200, body);
        } finally {
            slots.release();
        }
    }

    /** Records each gpg command as the desktop's Keys tab does. */
    private GpgListener auditing() {
        return new GpgListener() {
            @Override
            public void finished(List<String> command, CommandRunner.Outcome outcome, boolean timedOut) {
                Map<String, Object> details = new LinkedHashMap<>(GpgReport.keysDetails(command, outcome, timedOut));
                details.put("via", "DFramework Web");
                audit.record(SigInfo.ID, SigInfo.GPG_ACTION, details);
            }
        };
    }

    private static Answer missing() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", false);
        body.put("gpgFound", false);
        body.put("error", GpgReport.MISSING_GPG);
        return new Answer(200, body);
    }

    private static Answer refused(int status, String why) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", false);
        body.put("refused", true);
        body.put("error", why);
        return new Answer(status, body);
    }
}
