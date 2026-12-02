// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.yaml;

import java.util.LinkedHashMap;
import java.util.Map;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

public final class SnakeYamlParser implements YamlParser {

    @Override
    public Map<String, Object> parse(String text) throws YamlFormatException {
        try {
            // The server's own SnakeYAML is used. On 1.x (Minecraft 1.16.5 - 1.19) a plain new Yaml() builds any
            // Java class named by a "!!type" tag (CVE-2022-1471); SafeConstructor allows standard YAML types only.
            // SafeConstructor(LoaderOptions) exists in both SnakeYAML 1.27+ and 2.x, the no-arg one only in 1.x.
            Object loaded = new Yaml(new SafeConstructor(new LoaderOptions())).load(text);
            Map<String, Object> result = new LinkedHashMap<>();
            if (loaded instanceof Map<?, ?> map) {
                map.forEach((key, value) -> result.put(String.valueOf(key), value));
            }
            return result;
        } catch (RuntimeException invalid) {
            throw new YamlFormatException("invalid YAML: " + invalid.getMessage(), invalid);
        }
    }

    @Override
    public String dumpBlock(Map<String, Object> section) {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setIndent(2);
        return new Yaml(options).dump(section);
    }
}
