// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.backend;

public sealed interface FlareReply permits FlareReply.Scored, FlareReply.Disabled, FlareReply.Limited,
        FlareReply.Unavailable, FlareReply.Failed {

    String DISABLED_CODE = "FLARE_DISABLED";

    record Scored(double probability, String kind, double threshold, String model, String modelVersion)
            implements FlareReply {
    }

    record Disabled(int status, String code) implements FlareReply {
    }

    record Limited() implements FlareReply {
    }

    record Unavailable(String reason) implements FlareReply {
    }

    record Failed(String reason) implements FlareReply {
    }
}
