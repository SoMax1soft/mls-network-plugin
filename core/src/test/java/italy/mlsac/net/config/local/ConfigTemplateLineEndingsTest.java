// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.config.local;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import italy.mlsac.net.config.ConfigTree;
import italy.mlsac.net.console.ConsoleLog;
import italy.mlsac.net.resource.ResourceSource;
import italy.mlsac.net.testkit.CapturingLogSink;
import italy.mlsac.net.testkit.ManualClock;
import italy.mlsac.net.testkit.MemoryDataFolder;
import italy.mlsac.net.testkit.TestLogs;
import italy.mlsac.net.yaml.SnakeYamlParser;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * A jar built on Windows carries config.yml with CRLF line ends. The template must read such a file the
 * same way as an LF one, otherwise a layout migration silently drops the owner's api-key.
 */
class ConfigTemplateLineEndingsTest {

    private static final String LF = "# head\n_schema-version: '2.0'\nlanguage: \"ru\"\n\ndetection:\n"
            + "  # key\n  api-key: \"your-api-key\"\ncommand-guard:\n  enabled: true\n  extra-allowed-roots: []\n";
    private static final String CRLF = LF.replace("\n", "\r\n");

    @Test
    void windowsLineEndsGiveTheSameKeysAsUnixOnes() {
        List<String> expected = List.of("_schema-version", "language", "detection.api-key", "command-guard.enabled",
                "command-guard.extra-allowed-roots");
        assertEquals(expected, new ConfigTemplate(LF).scalarPaths());
        assertEquals(expected, new ConfigTemplate(CRLF).scalarPaths());
        assertEquals(expected, new ConfigTemplate(LF.replace("\n", "\r")).scalarPaths());
    }

    @Test
    void valuesAreCarriedIntoAWindowsTemplateAndNoCarriageReturnIsWritten() {
        String rendered = new ConfigTemplate(CRLF).withValues(Map.of("detection.api-key", "k-123", "language", "en"));
        assertTrue(rendered.contains("  api-key: \"k-123\""), rendered);
        assertTrue(rendered.contains("language: \"en\""), rendered);
        assertFalse(rendered.contains("\r"), "carriage return left in the rewritten config");
        assertEquals(new ConfigTemplate(LF).withValues(Map.of("detection.api-key", "k-123", "language", "en")),
                rendered);
    }

    @Test
    void migrationKeepsTheKeyWhenTheBundledConfigHasWindowsLineEnds() throws Exception {
        MemoryDataFolder folder = new MemoryDataFolder();
        folder.writeText("config.yml", "_schema-version: 'b54'\nlanguage: en\ndetection:\n  api-key: k-old-777\n");
        ConfigTree tree = fileWith(folder, CRLF).prepare();
        assertEquals("k-old-777", tree.value("detection.api-key").orElseThrow());
        assertEquals("en", tree.value("language").orElseThrow());
        assertEquals("2.0", tree.value("_schema-version").orElseThrow());
        assertTrue(folder.files().get("config.yml").contains("k-old-777"));
    }

    @Test
    void aLegacyKeyIsAdoptedWhenTheBundledConfigHasWindowsLineEnds() throws Exception {
        MemoryDataFolder folder = new MemoryDataFolder();
        folder.writeText("config.yml", "ai:\r\n  api-key: legacy-key-99\r\ndetection:\r\n  api-key: your-api-key\r\n");
        assertEquals("legacy-key-99", fileWith(folder, CRLF).prepare().value("detection.api-key").orElseThrow());
    }

    @Test
    void missingKeysAreAddedToAWindowsStyleUserFile() throws Exception {
        MemoryDataFolder folder = new MemoryDataFolder();
        folder.writeText("config.yml", "_schema-version: '2.0'\r\nlanguage: uk\r\ndetection:\r\n  api-key: k-1\r\n");
        ConfigTree tree = fileWith(folder, CRLF).prepare();
        assertEquals("uk", tree.value("language").orElseThrow());
        assertEquals("k-1", tree.value("detection.api-key").orElseThrow());
        assertEquals(true, tree.value("command-guard.enabled").orElseThrow());
    }

    private static LocalConfigFile fileWith(MemoryDataFolder folder, String bundled) {
        ConsoleLog log = TestLogs.capturing(new CapturingLogSink(), new ManualClock(0), false);
        ResourceSource resources = new ResourceSource() {
            @Override
            public Optional<String> text(String path) {
                return path.equals("config.yml") ? Optional.of(bundled) : Optional.empty();
            }

            @Override
            public Optional<byte[]> bytes(String path) {
                return text(path).map(value -> value.getBytes(StandardCharsets.UTF_8));
            }
        };
        return new LocalConfigFile(folder, resources, new SnakeYamlParser(), log);
    }
}
