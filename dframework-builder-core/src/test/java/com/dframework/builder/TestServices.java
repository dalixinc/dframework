package com.dframework.builder;

import java.util.prefs.Preferences;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.plugin.Plugin;
import com.dframework.core.plugin.PluginServices;

/** A built Cartridge's services, with an audit log in memory and nothing else. */
final class TestServices implements PluginServices {

    final AuditLog log = AuditLog.inMemory();

    @Override
    public Plugin plugin() {
        return new Plugin() {
            @Override
            public String id() {
                return "com.dframework.built.test";
            }

            @Override
            public String name() {
                return "Test";
            }
        };
    }

    @Override
    public AuditLog auditLog() {
        return log;
    }

    @Override
    public Preferences preferences() {
        throw new UnsupportedOperationException("not used");
    }

    @Override
    public void addCommand(String category, String name, Runnable action) {
    }

    String everything() {
        return log.recent().stream().map(AuditLog.Entry::toJson).reduce("", String::concat);
    }
}
