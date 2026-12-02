// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.yaml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SnakeYamlParserTest {

    private final SnakeYamlParser parser = new SnakeYamlParser();

    @Test
    void plainConfigKeepsItsStandardTypes() throws Exception {
        Map<String, Object> loaded = parser.parse("language: en\ndebug: false\nnumber: 0.8\ncount: 15\n"
                + "roots: [cmi, \"essentials:mail\"]\nnested:\n  key: 'v'\nempty:\n");
        assertEquals("en", loaded.get("language"));
        assertEquals(false, loaded.get("debug"));
        assertEquals(0.8, loaded.get("number"));
        assertEquals(15, loaded.get("count"));
        assertEquals(List.of("cmi", "essentials:mail"), loaded.get("roots"));
        assertEquals(Map.of("key", "v"), loaded.get("nested"));
        assertTrue(loaded.containsKey("empty"));
    }

    @Test
    void windowsLineEndsAndNonMapDocumentsAreHarmless() throws Exception {
        assertEquals("ru", parser.parse("language: ru\r\ndebug: true\r\n").get("language"));
        assertTrue(parser.parse("").isEmpty());
        assertTrue(parser.parse("- just\n- a list\n").isEmpty());
        assertTrue(parser.parse("plain scalar").isEmpty());
    }

    @Test
    void aJavaTypeTagIsRefusedInsteadOfBuildingTheClass() {
        for (String hostile : List.of(
                "probe: !!java.util.concurrent.atomic.AtomicInteger [7]\n",
                "probe: !!javax.script.ScriptEngineManager [!!java.net.URLClassLoader [[!!java.net.URL [\"http://127.0.0.1:9/\"]]]]\n",
                "!!java.io.File [\"x\"]\n",
                "probe: !<tag:yaml.org,2002:java.lang.ProcessBuilder> [[\"x\"]]\n")) {
            YamlFormatException refused = assertThrows(YamlFormatException.class, () -> parser.parse(hostile), hostile);
            assertTrue(refused.getMessage().startsWith("invalid YAML"), refused.getMessage());
        }
    }

    @Test
    void brokenYamlIsReportedAsAFormatError() {
        assertThrows(YamlFormatException.class, () -> parser.parse("a: [unclosed\n"));
        assertThrows(YamlFormatException.class, () -> parser.parse("a: b\n  c: : d\n\t- x"));
    }

    @Test
    void dumpedBlocksReadBackTheSame() throws Exception {
        Map<String, Object> section = Map.of("violation", Map.of("threshold", 55));
        String dumped = parser.dumpBlock(section);
        assertFalse(dumped.contains("{"), dumped);
        assertEquals(section, parser.parse(dumped));
    }
}
