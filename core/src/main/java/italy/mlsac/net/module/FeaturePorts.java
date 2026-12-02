// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.module;

import italy.mlsac.net.detection.DetectionStates;
import italy.mlsac.net.penalty.PenaltyCommands;
import italy.mlsac.net.staff.StaffChannel;
import java.util.Objects;

public record FeaturePorts(PenaltyCommands penalties, StaffChannel staff, DetectionStates detections,
                           PenaltyCommands crystalPenalties, DetectionStates crystalDetections) {

    public FeaturePorts {
        Objects.requireNonNull(penalties, "penalties");
        Objects.requireNonNull(staff, "staff");
        Objects.requireNonNull(detections, "detections");
        Objects.requireNonNull(crystalPenalties, "crystalPenalties");
        Objects.requireNonNull(crystalDetections, "crystalDetections");
    }

    public FeaturePorts(PenaltyCommands penalties, StaffChannel staff, DetectionStates detections) {
        this(penalties, staff, detections, PenaltyCommands.NONE, DetectionStates.NONE);
    }
}
