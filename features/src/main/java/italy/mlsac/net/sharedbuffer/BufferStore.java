// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.sharedbuffer;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface BufferStore extends AutoCloseable {

    Map<UUID, Optional<SharedEntry>> fetch(String scope, List<UUID> players) throws IOException;

    void write(String scope, Map<UUID, SharedEntry> entries) throws IOException;

    @Override
    void close();
}
