// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.suppression.server;

import italy.mlsac.net.suppression.trigger.TriggerContext;

public interface CommandDispatch {

    CommandDispatch NONE = new CommandDispatch() {

        @Override
        public boolean punishing(String ladderText) {
            return false;
        }

        @Override
        public void run(String ladderText, TriggerContext context) {
        }
    };

    boolean punishing(String ladderText);

    void run(String ladderText, TriggerContext context);
}
