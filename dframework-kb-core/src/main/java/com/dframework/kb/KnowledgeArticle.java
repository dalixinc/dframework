package com.dframework.kb;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import com.dframework.core.icon.DIcons;

/**
 * One entry of the Knowledge Base group: its name and picture, and the article it opens. The articles are copied
 * into DFramework from the Image 7 knowledge base, so they open with no internet and stay as they were when this
 * version was released. An entry whose article isn't written yet opens a short note saying so.
 */
public record KnowledgeArticle(
        /* The plugin id in both toolkits. */
        String id,
        /* The name on the Outlook bar, such as "Java Knowledge". */
        String name,
        /* One line saying what it holds. */
        String description,
        /* Its picture among DFramework's icons. */
        String iconId,
        /* The article's file among this package's resources, or null while it isn't written yet. */
        String resource,
        /* Where the article came from, for the line under its title; or, with no article, what to say instead. */
        String source) {

    /** Java's history from 1.0 to 27, with examples and teaching sections, written by Una. */
    public static final KnowledgeArticle JAVA = new KnowledgeArticle(
            "com.dframework.kb.java",
            "Java Knowledge",
            "Java's history from Java 1.0 to Java 27, release by release, with examples and teaching sections on "
                    + "the trickier features.",
            // Erin's notes, until Erin draws one of its own.
            "notes",
            "java-history-1-to-27-v1.md",
            "Written by Una, Knowledge-base Custodian. Copied from " + KnowledgeBaseInfo.REPOSITORY
                    + " (java-history/java-history-1-to-27-v1.md, Version 1, 24 December 2026).");

    /** Computer security's history from SSL to post-quantum TLS, with worked examples, written by Una. */
    public static final KnowledgeArticle SECURITY = new KnowledgeArticle(
            "com.dframework.kb.security",
            "Security Knowledge",
            "Computer security's history from SSL to post-quantum TLS: ciphers, public keys, hashes, cipher suites "
                    + "and where security is heading, with worked examples.",
            // Erin's notes, until Erin draws one of its own.
            "notes",
            "security-history-v1.md",
            "Written by Una, Knowledge-base Custodian. Copied from " + KnowledgeBaseInfo.REPOSITORY
                    + " (security-history/security-history-v1.md, Version 1, 24 December 2026).");

    /** BMC's Control-M, workload orchestration, in depth, with jobs-as-code examples, written by Una. */
    public static final KnowledgeArticle CONTROL_M = new KnowledgeArticle(
            "com.dframework.kb.controlm",
            "Control-M Knowledge",
            "BMC's Control-M in depth: its parts, jobs, folders, scheduling, dependencies and monitoring, jobs as "
                    + "code, reading results, logs and output, and file transfer over SFTP.",
            // Erin's notes, until Erin draws one of its own.
            "notes",
            "control-m-v2.md",
            "Written by Una, Knowledge-base Custodian. Copied from " + KnowledgeBaseInfo.REPOSITORY
                    + " (control-m/control-m-v2.md, Version 2, 24 December 2026).");

    /** Every entry, in the order the Outlook bar lists them: by name. */
    public static List<KnowledgeArticle> all() {
        return List.of(CONTROL_M, JAVA, SECURITY);
    }

    /** True when the article is in this version of DFramework. */
    public boolean isAvailable() {
        return resource != null;
    }

    /** The article, read; empty while it isn't written yet. */
    public Optional<Article> read() {
        if (resource == null) {
            return Optional.empty();
        }
        try (InputStream in = KnowledgeArticle.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("The article " + resource + " is missing from DFramework");
            }
            return Optional.of(MarkdownReader.read(new String(in.readAllBytes(), StandardCharsets.UTF_8), name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A 32-pixel icon either toolkit can load, for the Classic icon set: its flat icon. */
    public URL iconUrl() {
        return DIcons.spectrum(iconId, 32, false).orElseThrow();
    }
}
