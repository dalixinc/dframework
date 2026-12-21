package com.dframework.webapi;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

import com.dframework.certs.CertInfo;
import com.dframework.certs.CertInspector;
import com.dframework.certs.CertTarget;
import com.dframework.certs.CertsInfo;
import com.dframework.certs.CertsReport;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.field.InputFilter;

/**
 * Certificate Inspector for DFramework Web's Local mode: connects to a server over TLS from this computer, with the
 * desktop Certificate Inspector's own engine, and answers with the chain, Java's verdict and the desktop's words.
 *
 * <p>{@code certs?address=example.com:8443} is the only request. The address is read by {@link CertTarget#parse},
 * the rule the desktop's address field uses, after its filter (no spaces, at most 300 characters). Nothing else is
 * accepted. It only reads: it opens one TLS connection, records the chain, and closes it. Each inspection gets
 * {@link CertInspector#DEFAULT_TIMEOUT}, at most {@link #AT_ONCE} run at once, and each is written to the audit log
 * as the desktop writes it, with {@code "via": "DFramework Web"} added.
 */
public final class CertsEndpoint {

    /** How many inspections may run at once. More are refused until one finishes. */
    public static final int AT_ONCE = 2;

    private static final Set<String> PARAMETERS = Set.of("address");

    /** An answer: the HTTP status and the JSON object to send. */
    public record Answer(int status, Map<String, Object> body) {
    }

    private final AuditLog audit;
    private final Supplier<CertInspector> inspectors;
    private final Semaphore slots = new Semaphore(AT_ONCE);

    /** Inspections with Java's own trust store, recorded in {@code audit}. */
    public CertsEndpoint(AuditLog audit) {
        this(audit, CertInspector::new);
    }

    /** For tests: {@code inspectors} makes the inspector each request uses, such as one trusting a test root. */
    CertsEndpoint(AuditLog audit, Supplier<CertInspector> inspectors) {
        this.audit = audit;
        this.inspectors = inspectors;
    }

    /** The address a request names, by the desktop's rules, or empty if it isn't one. */
    static Optional<CertTarget> target(String rawQuery) {
        Query query = Query.read(rawQuery, PARAMETERS);
        if (query.refusal().isPresent()) {
            return Optional.empty();
        }
        String address = query.get("address");
        InputFilter filter = CertTarget.filter();
        if (!filter.accept(address)) {
            return Optional.empty();
        }
        return CertTarget.parse(address);
    }

    /** Inspects the server the request names. Blocks: the server calls it on a thread of its own. */
    public Answer inspect(String rawQuery) {
        Query query = Query.read(rawQuery, PARAMETERS);
        if (query.refusal().isPresent()) {
            return refused(400, query.refusal().get());
        }
        Optional<CertTarget> target = target(rawQuery);
        if (target.isEmpty()) {
            return refused(400, "Type a server, such as example.com, example.com:8443 or https://example.com.");
        }
        if (!slots.tryAcquire()) {
            return refused(429, AT_ONCE + " inspections are running already. Try again when one has finished.");
        }
        try {
            CertInspector.Inspection inspection = inspectors.get().inspect(target.get());
            Map<String, Object> details = new LinkedHashMap<>(CertsReport.details(inspection));
            details.put("via", "DFramework Web");
            audit.record(CertsInfo.ID, CertsInfo.INSPECT_ACTION, details);
            return new Answer(200, body(inspection, ZoneId.systemDefault()));
        } finally {
            slots.release();
        }
    }

    /** What the page is sent: the chain and the desktop's wording, so it needs no TLS knowledge of its own. */
    static Map<String, Object> body(CertInspector.Inspection i, ZoneId zone) {
        Map<String, Object> body = new LinkedHashMap<>();
        CertsReport.Status status = CertsReport.status(i, zone);
        body.put("ok", true);
        body.put("target", i.target().display());
        body.put("command", CertsReport.display(i.target()));
        body.put("connected", i.connected());
        body.put("trusted", i.trusted());
        body.put("statusTone", status.tone().name().toLowerCase(java.util.Locale.ROOT));
        body.put("statusText", status.text());
        body.put("connection", CertsReport.connection(i));
        body.put("durationMs", i.durationMs());
        List<Map<String, Object>> chain = new ArrayList<>();
        for (CertInfo c : i.path()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("role", CertsReport.role(i, c));
            row.put("subjectName", c.subjectName());
            row.put("issuerName", c.issuerName());
            row.put("subject", c.subject());
            row.put("issuer", c.issuer());
            row.put("notBefore", c.notBefore().toString());
            row.put("notAfter", c.notAfter().toString());
            row.put("expiry", CertsReport.expiry(c, i.at()));
            row.put("expiryTone", CertsReport.expiryTone(c, i.at()).name().toLowerCase(java.util.Locale.ROOT));
            row.put("serial", c.serial());
            row.put("signature", c.signature());
            row.put("key", c.key());
            row.put("names", c.names());
            row.put("sha256", c.sha256());
            row.put("authority", c.authority());
            row.put("selfSigned", c.selfSigned());
            row.put("pem", c.pem());
            List<List<String>> details = new ArrayList<>();
            CertsReport.details(i, c, zone).forEach(e -> details.add(List.of(e.getKey(), e.getValue())));
            row.put("details", details);
            chain.add(row);
        }
        body.put("chain", chain);
        return body;
    }

    private static Answer refused(int status, String why) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", false);
        body.put("refused", true);
        body.put("error", why);
        return new Answer(status, body);
    }
}
