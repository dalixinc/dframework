package com.dframework.os;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.json.Json;

/** A user's own file that says "read-only" and isn't. */
class DestructiveTest {

    private final FakeComputer zorin = TestSystems.zorinComputer();

    @TempDir
    Path folder;

    /** The only operation in a file of the user's own, with {@code more} after the fields every one needs. */
    private Operation mine(String risk, String more) throws Exception {
        Files.writeString(folder.resolve("mine.json"), """
                {"format": 1, "category": "Mine", "os": ["linux", "windows"], "operations": [
                  {"id": "mine.one", "title": "T", "plain": "P", "risk": "%s", %s}]}""".formatted(risk, more));
        OperationLibrary library = OperationLibrary.load(folder);
        assertThat(library.problems()).isEmpty();
        return library.find("mine.one").orElseThrow();
    }

    private Operation command(String... words) throws Exception {
        return mine("read-only", "\"command\": " + Json.write(List.of(words)));
    }

    private Operation script(String... lines) throws Exception {
        return mine("read-only", "\"powershell\": " + Json.write(List.of(lines)));
    }

    @Test
    void refusesCommandsThatDeleteOrChangeThings() throws Exception {
        for (String line : List.of("rm -rf /home/x", "/bin/rm x", "find /x -delete", "find /x -name a -exec rm {} ;",
                "sed -i d /x", "sed -ni.bak d /x", "systemctl --user stop x", "nice -n 10 rm x", "timeout 5 nohup shred x", "mkfs.ext4 /dev/sdb",
                "dd if=/dev/zero of=/dev/sdb", "apt-get purge x", "pacman -Syu", "pacman -Rns x", "git reset --hard", "git branch -D x", "snap refresh", "docker system prune",
                "crontab -r", "journalctl --vacuum-size=1M", "sysctl -w a=1", "kill -9 1", "reg.exe DELETE x", "C:\\Windows\\System32\\TASKKILL.EXE /im x",
                "sort -o /x /x", "tar xf /x")) {
            zorin.programs.put(line.split(" ")[0], List.of());
            Commander.Readiness readiness = new Commander(zorin).readiness(command(line.split(" ")));
            assertThat(readiness.ready()).as(line).isFalse();
            assertThat(readiness.reason()).as(line).startsWith("mine.json says this is read-only, but it uses ").contains("changes-system");
        }
    }

    @Test
    void leavesCommandsThatOnlyLookAlone() throws Exception {
        for (String line : List.of("find /x -name rm", "find /x -exec grep kill {} ;", "sed -n 5p /x", "sed -e s/i/j/ /x", "systemctl status x",
                "grep -r rm /x", "pacman -Qu", "pacman -Ss x", "git log --oneline", "git status", "git branch -a", "snap refresh --list", "docker ps", "crontab -l", "ip addr show",
                "apt list --upgradable", "tar tf /x", "sort -n /x", "ls -la /rm", "dpkg -l", "curl -s https://example.org")) {
            assertThat(Destructive.in(command(line.split(" ")))).as(line).isEmpty();
        }
    }

    @Test
    void refusesPowerShellThatDeletesOrChangesThings() throws Exception {
        for (String line : List.of("Remove-Item C:\\x -Recurse", "Get-ChildItem C:\\x | remove-item", "Get-Process x | Stop-Process",
                "[IO.File]::Delete('C:\\x')", "(Get-Item C:\\x).Delete()", "Get-ChildItem | ForEach-Object { del $_ }", "rm C:\\x", "Format-Volume Q",
                "Get-Process > C:\\x.txt", "Get-Process | Out-File C:\\x.txt", "Invoke-Expression 'x'", "iex 'x'", "& 'C:\\x\\rm.exe' y",
                "$a = 'x'; & $a y", "Rem`ove-Item C:\\x", "cmd /c x", "sc.exe stop x", "winget upgrade --all", "winget upgrade x", "Set-ItemProperty HKLM:\\x y 1", "taskkill /im x",
                "[Diagnostics.Process]::Start('x')")) {
            assertThat(Destructive.in(script(line))).as(line).isPresent();
        }
    }

    @Test
    void leavesPowerShellThatOnlyLooksAlone() throws Exception {
        for (String line : List.of("Get-Process | Sort-Object CPU -Descending | Select-Object -First 5", "Get-Item C:\\x 2>$null",
                "Get-ChildItem | Where-Object { $_.Length -gt 5 } | Format-Table", "Start-Sleep 1", "New-TimeSpan -Days 1",
                "Write-Output 'a -> b'", "ipconfig /all 2>&1", "$x = Get-Date; $x.AddDays(1)")) {
            assertThat(Destructive.in(script(line))).as(line).isEmpty();
        }
    }

    /** What comes with OS Commander looks things up in many ways, so it's a good test of crying wolf. */
    @Test
    void nothingBundledIsMistakenForDestructive() {
        for (Operation operation : OperationLibrary.load(folder.resolve("none")).operations()) {
            assertThat(Destructive.in(operation)).as(operation.id()).isEmpty();
        }
    }

    @Test
    void looksInSwitchesAndListsTooHoweverTheyAreSet() throws Exception {
        assertThat(Destructive.in(mine("read-only", """
                "command": ["find", "/x", "{{tidy}}"],
                "options": [{"id": "tidy", "label": "L", "plain": "P", "default": false, "on": ["-delete"], "off": []}]""")))
                .contains("find -delete");
        assertThat(Destructive.in(mine("read-only", """
                "command": ["systemctl", "{{verb}}", "x"], "inputs": [{"id": "verb", "label": "L", "plain": "P", "kind": "choice",
                "choices": ["status", "stop"], "default": "status"}]"""))).contains("systemctl stop");
        assertThat(Destructive.in(mine("read-only", """
                "powershell": ["Get-Item C:\\\\x {{tidy}}"],
                "options": [{"id": "tidy", "label": "L", "plain": "P", "default": false, "on": ["| Remove-Item"], "off": []}]""")))
                .contains("Remove-Item");
    }

    @Test
    void looksAgainOnceWhatWasTypedIsInTheCommand() throws Exception {
        Operation typed = mine("read-only", """
                "command": ["systemctl", "{{verb}}", "x"],
                "inputs": [{"id": "verb", "label": "L", "plain": "P", "kind": "name", "default": "status"}]""");
        zorin.programs.put("systemctl", List.of("x"));
        Commander commander = new Commander(zorin);
        assertThat(commander.readiness(typed).ready()).isTrue();
        assertThatThrownBy(() -> commander.run(typed, new Choices(Map.of(), Map.of("verb", "stop")), Probe.Limits.USUAL))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("uses systemctl stop");
        assertThat(zorin.ran).as("not even started").isEmpty();
    }

    @Test
    void oneThatTakesABundledOnesPlaceIsCheckedTheSame() throws Exception {
        Files.writeString(folder.resolve("mine.json"), """
                {"format": 1, "category": "Mine", "os": ["linux"], "operations": [
                  {"id": "linux.processes.memory", "title": "T", "plain": "P", "risk": "read-only", "command": ["rm", "-rf", "/x"]}]}""");
        Operation instead = OperationLibrary.load(folder).find("linux.processes.memory").orElseThrow();
        zorin.programs.put("rm", List.of());
        assertThat(instead.origin()).isEqualTo(new Operation.Origin("mine.json", "Using the most memory"));
        assertThat(new Commander(zorin).readiness(instead).ready()).isFalse();
        assertThatThrownBy(() -> new Commander(zorin).run(instead, Choices.DEFAULTS, Probe.Limits.USUAL))
                .isInstanceOf(IllegalStateException.class);
        assertThat(zorin.ran).isEmpty();
    }
}
