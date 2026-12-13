package com.dframework.core.exec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class PowerShellTest {

    @Test
    void runsWithoutAProfileOrPrompts() {
        assertThat(PowerShell.command("Get-Date"))
                .containsExactly("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", "Get-Date");
    }

    @Test
    void scriptsPrintUtf8() {
        assertThat(PowerShell.script(List.of("$a = 1", "$a")).get(4))
                .startsWith("[Console]::OutputEncoding = ").endsWith("; $a = 1; $a");
    }

    @Test
    void refusesDoubleQuotesWhichWindowsWouldMangle() {
        assertThatThrownBy(() -> PowerShell.command("Write-Output \"hi\"")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void quotedTextCannotBreakOut() {
        assertThat(PowerShell.quote("Dale's PC")).isEqualTo("'Dale''s PC'");
        assertThat(PowerShell.quote("a’; Stop-Computer; ‘")).isEqualTo("'a’’; Stop-Computer; ‘‘'");
    }
}
