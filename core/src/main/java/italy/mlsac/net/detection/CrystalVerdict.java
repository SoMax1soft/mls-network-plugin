// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.detection;

import java.util.UUID;

public record CrystalVerdict(UUID player, String playerNick, String kind, double probability, double threshold,
                             long windowId, String modelVersion) {
}
