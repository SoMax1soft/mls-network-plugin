// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.backend.session;

import italy.mlsac.net.backend.FlareReply;
import italy.mlsac.net.backend.http.HttpReply;
import italy.mlsac.net.json.JsonNumber;
import italy.mlsac.net.json.JsonObject;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

final class FlareChannel {

    static final String PATH = "flare";

    private final BackendContext context;
    private final ConnectionState state;

    FlareChannel(BackendContext context, ConnectionState state) {
        this.context = context;
        this.state = state;
    }

    CompletableFuture<FlareReply> score(byte[] body) {
        if (state.stopping() || !state.connected()) {
            return CompletableFuture.completedFuture(new FlareReply.Unavailable("not connected"));
        }
        try {
            return context.post(state.current(), PATH, true, body)
                    .handle((reply, error) -> error != null
                            ? new FlareReply.Failed("transport: " + error.getClass().getSimpleName())
                            : read(reply));
        } catch (RuntimeException failure) {
            return CompletableFuture.completedFuture(new FlareReply.Failed("send: " + failure.getMessage()));
        }
    }

    static FlareReply read(HttpReply reply) {
        int status = reply.status();
        Optional<JsonObject> answer = LenientJson.object(reply.text());
        if (status == 200) {
            Optional<Double> probability = answer.flatMap(o -> o.number("probability")).map(JsonNumber::doubleValue)
                    .filter(p -> Double.isFinite(p) && p >= 0.0 && p <= 1.0);
            if (probability.isEmpty() || answer.flatMap(o -> o.bool("success")).orElse(true) == Boolean.FALSE) {
                return new FlareReply.Failed("bad answer");
            }
            JsonObject o = answer.get();
            return new FlareReply.Scored(probability.get(), o.string("kind").orElse(""),
                    o.number("threshold").map(JsonNumber::doubleValue).orElse(Double.NaN),
                    o.string("model").orElse("flare"), o.string("modelVersion").orElse(""));
        }
        String code = answer.flatMap(o -> o.object("error")).flatMap(e -> e.string("code")).orElse("");
        if (status == 401 || status == 403 || status == 404 || status == 405) {
            return new FlareReply.Disabled(status, code);
        }
        if (status == 429) {
            return new FlareReply.Limited();
        }
        return new FlareReply.Failed("HTTP " + status + (code.isEmpty() ? "" : " " + code));
    }
}
