// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.config.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import italy.mlsac.net.config.ConfigTree;
import italy.mlsac.net.config.local.LocalConfigFile;
import italy.mlsac.net.console.ConsoleLog;
import italy.mlsac.net.resource.ClasspathResources;
import italy.mlsac.net.testkit.CapturingLogSink;
import italy.mlsac.net.testkit.ManualClock;
import italy.mlsac.net.testkit.MemoryDataFolder;
import italy.mlsac.net.testkit.TestConfigs;
import italy.mlsac.net.testkit.TestLogs;
import italy.mlsac.net.yaml.SnakeYamlParser;
import org.junit.jupiter.api.Test;

class SharedBufferSettingTest {

    @Test
    void theSharedBufferIsOffUntilAskedFor() {
        assertEquals(SharedBufferSettings.disabled(), TestConfigs.core().sharedBuffer());
        assertFalse(TestConfigs.core("debug: false\n").sharedBuffer().enabled());
    }

    @Test
    void redisSettingsAreRead() {
        SharedBufferSettings settings = TestConfigs.core("server-identity:\n  shared-buffer:\n    enabled: true\n"
                + "    keep-minutes: 30\n    redis:\n      host: \" redis.local \"\n      port: 6380\n"
                + "      username: mlsac\n      password: \"p@ss\"\n      database: 3\n      ssl: true\n").sharedBuffer();
        assertEquals(new SharedBufferSettings(true, 30, "redis.local", 6380, "mlsac", "p@ss", 3, true), settings);
        assertEquals(30 * 60_000L, settings.keepMillis());
        assertEquals("rediss://redis.local:6380/3", settings.endpoint());
        assertFalse(settings.toString().contains("p@ss"));
    }

    @Test
    void wrongNumbersFallBackToDefaults() {
        CoreSettingsReader.Result result = new CoreSettingsReader().read(TestConfigs.yaml("server-identity:\n"
                + "  shared-buffer:\n    keep-minutes: 0\n    redis:\n      port: 70000\n      database: 1.5\n"
                + "      host: \"\"\n"));
        SharedBufferSettings settings = result.settings().sharedBuffer();
        assertEquals(SharedBufferSettings.DEFAULT_KEEP_MINUTES, settings.keepMinutes());
        assertEquals(SharedBufferSettings.DEFAULT_PORT, settings.port());
        assertEquals(0, settings.database());
        assertEquals(SharedBufferSettings.DEFAULT_HOST, settings.host());
        assertEquals(3, result.warnings().size());
    }

    @Test
    void anOldConfigGetsTheSharedBufferSection() throws Exception {
        MemoryDataFolder folder = new MemoryDataFolder();
        ConsoleLog log = TestLogs.capturing(new CapturingLogSink(), new ManualClock(0), false);
        LocalConfigFile file = new LocalConfigFile(folder, new ClasspathResources(getClass().getClassLoader()),
                new SnakeYamlParser(), log);
        folder.writeText("config.yml", "_schema-version: '2.0'\nlanguage: en\nserver-identity:\n"
                + "  name: lobby\n  family: network\n");
        ConfigTree tree = file.prepare();
        assertEquals("lobby", tree.value("server-identity.name").orElseThrow());
        assertEquals(false, tree.value("server-identity.shared-buffer.enabled").orElseThrow());
        assertEquals(6379, tree.value("server-identity.shared-buffer.redis.port").orElseThrow());
        assertTrue(folder.readText("config.yml").orElseThrow().contains("shared-buffer:"));
    }
}
