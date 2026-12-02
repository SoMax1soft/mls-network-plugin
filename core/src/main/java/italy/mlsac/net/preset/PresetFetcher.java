// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.preset;

import italy.mlsac.net.backend.BackendAddress;
import italy.mlsac.net.backend.Endpoint;
import italy.mlsac.net.backend.http.HttpCall;
import italy.mlsac.net.backend.http.HttpTransport;
import italy.mlsac.net.backend.http.TransportFailure;
import italy.mlsac.net.backend.request.BackendHeaders;
import italy.mlsac.net.config.core.PresetSelection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class PresetFetcher {

    public static final int MAX_BODY_BYTES = 256 * 1024;
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final String PATH = "/api/v1/plugin/config";

    private final HttpTransport transport;
    private final BackendAddress address;
    private final Supplier<Endpoint> preferred;
    private final PresetAnswerReader reader = new PresetAnswerReader();

    public PresetFetcher(HttpTransport transport, String primaryBase) {
        this(transport, BackendAddress.of(primaryBase, ""), () -> Endpoint.PRIMARY);
    }

    public PresetFetcher(HttpTransport transport, BackendAddress address, Supplier<Endpoint> preferred) {
        this.transport = transport;
        this.address = address;
        this.preferred = preferred;
    }

    public URI uri(PresetSelection selection) {
        return uri(Endpoint.PRIMARY, selection);
    }

    public URI uri(Endpoint endpoint, PresetSelection selection) {
        String query = selection.queryName()
                .map(name -> "?preset=" + URLEncoder.encode(name, StandardCharsets.UTF_8))
                .orElse("");
        return URI.create(address.base(endpoint) + PATH + query);
    }

    public CompletableFuture<PresetAnswer> fetch(PresetSelection selection, String accessKey) {
        Endpoint first = preferred.get();
        return fetchFrom(first, selection, accessKey).thenCompose(attempt -> {
            if (attempt.reachedServer() || !address.reserveDistinct()) {
                return CompletableFuture.completedFuture(attempt.answer());
            }
            Endpoint other = first == Endpoint.RESERVE ? Endpoint.PRIMARY : Endpoint.RESERVE;
            return fetchFrom(other, selection, accessKey).thenApply(Attempt::answer);
        });
    }

    private CompletableFuture<Attempt> fetchFrom(Endpoint endpoint, PresetSelection selection, String accessKey) {
        BackendHeaders headers = new BackendHeaders("", accessKey);
        HttpCall call = HttpCall.get(uri(endpoint, selection), headers.presetFetch(), READ_TIMEOUT, MAX_BODY_BYTES);
        return transport.send(call).handle((reply, error) -> {
            if (error == null) {
                return new Attempt(reader.read(reply), true);
            }
            TransportFailure failure = TransportFailure.of(error);
            return new Attempt(new PresetAnswer.Failed("transport: " + failure.kind(), false),
                    !failure.kind().unreachable());
        });
    }

    private record Attempt(PresetAnswer answer, boolean reachedServer) {
    }
}
