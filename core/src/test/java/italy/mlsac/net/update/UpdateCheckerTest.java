// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import italy.mlsac.net.backend.BackendAddress;
import italy.mlsac.net.backend.Endpoint;
import italy.mlsac.net.backend.http.FailureKind;
import italy.mlsac.net.console.LogLevel;
import italy.mlsac.net.testkit.CapturingLogSink;
import italy.mlsac.net.testkit.ManualClock;
import italy.mlsac.net.testkit.ManualScheduler;
import italy.mlsac.net.testkit.ScriptedTransport;
import italy.mlsac.net.testkit.TestLogs;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UpdateCheckerTest {

    private static final String NEWER = "{\"success\":true,\"data\":{\"version\":\"2.0.999\",\"updateAvailable\":true}}";
    private static final String UPDATE_PATH = "/api/v1/plugin/update?java=21&version=2.0.57";
    private static final String PRIMARY_URL = "https://primary.test" + UPDATE_PATH;
    private static final String RESERVE_URL = "https://reserve.test" + UPDATE_PATH;

    private final ManualScheduler scheduler = new ManualScheduler();
    private final ScriptedTransport transport = new ScriptedTransport();
    private final CapturingLogSink sink = new CapturingLogSink();
    private Endpoint endpoint = Endpoint.PRIMARY;

    private ReleaseWatcher checker(String endpoint, String version) {
        return new ReleaseWatcher(scheduler, transport, TestLogs.capturing(sink, new ManualClock(0), false), endpoint,
                version, 21, () -> true);
    }

    @Test
    void buildsTheQueryAndAnnouncesEachVersionOnce() {
        ReleaseWatcher checker = checker("https://api.mlsac.net/", "2.0.57");
        assertEquals("https://api.mlsac.net/api/v1/plugin/update?java=21&version=2.0.57",
                checker.requestUri().toString());
        String answer = "{\"success\":true,\"data\":{\"version\":\"2.0.999\",\"updateAvailable\":true}}";
        transport.otherwise(200, answer);
        checker.start();
        scheduler.runPending();
        scheduler.advance(ReleaseWatcher.CADENCE_TICKS * 5);
        assertEquals(6, transport.calls().size());
        assertEquals(1, sink.texts(LogLevel.WARNING).size());
        assertEquals(Optional.of("2.0.999"), checker.availableVersion());
        assertEquals("MLSAC-Plugin-Updater/2.0.57", transport.calls().get(0).call().headers().get(0).value());
    }

    @Test
    void checksTheAddressTheSessionIsOn() {
        endpoint = Endpoint.RESERVE;
        transport.otherwise(200, NEWER);
        ReleaseWatcher checker = failoverChecker();
        checker.checkOnce();
        assertEquals(List.of(RESERVE_URL), urls());
        assertEquals(Optional.of("2.0.999"), checker.availableVersion());
    }

    @Test
    void unreachablePrimaryIsRetriedOnTheReserve() {
        transport.fail("primary.test" + UPDATE_PATH, FailureKind.TIMEOUT).reply("reserve.test" + UPDATE_PATH, 200, NEWER);
        ReleaseWatcher checker = failoverChecker();
        checker.checkOnce();
        assertEquals(List.of(PRIMARY_URL, RESERVE_URL), urls());
        assertEquals(Optional.of("2.0.999"), checker.availableVersion());
        assertEquals(1, sink.texts(LogLevel.WARNING).size());
        assertTrue(sink.texts(LogLevel.WARNING).get(0).contains("2.0.999 is available"));
    }

    @Test
    void bothAddressesDownWarnsOnceAndTheNextCheckRuns() {
        transport.otherwiseFail(FailureKind.CONNECT);
        ReleaseWatcher checker = failoverChecker();
        checker.checkOnce();
        assertEquals(2, urls().size());
        assertEquals(1, sink.texts(LogLevel.WARNING).size());
        assertTrue(sink.texts(LogLevel.WARNING).get(0).contains("Failed to check for update: CONNECT"));
        checker.checkOnce();
        assertEquals(4, urls().size());
    }

    @Test
    void anHttpAnswerIsNeverRetried() {
        transport.reply("primary.test" + UPDATE_PATH, 503, "{}");
        failoverChecker().checkOnce();
        assertEquals(List.of(PRIMARY_URL), urls());
    }

    private ReleaseWatcher failoverChecker() {
        return new ReleaseWatcher(scheduler, transport, TestLogs.capturing(sink, new ManualClock(0), false),
                BackendAddress.of("https://primary.test", "https://reserve.test"), () -> endpoint, "2.0.57", 21,
                () -> true);
    }

    private List<String> urls() {
        return transport.calls().stream().map(ScriptedTransport.Recorded::url).toList();
    }

    @Test
    void onlyAPlainVersionTokenIsAnnounced() {
        for (String hostile : List.of("2.1.8\\n[Server] fake console line", "&c&lURGENT: get it at evil.example",
                "\u00a7k2.1.8", "2.1.8 run /op x", "${jndi:ldap://x/a}", "", " ",
                "9".repeat(33), "-2.1.8", "2.1.8/../x", "<click:run_command:/op x>2.1.8")) {
            assertEquals(List.of(), announcedFor(hostile), hostile);
        }
        for (String plain : List.of("2.1.8", "2.2.0-rc.1", "3.0.0+build.5", "2.1.dev", "9".repeat(32))) {
            assertEquals(List.of(plain, "[Updater] MLSAC " + plain + " is available"), announcedFor(plain));
        }
    }

    /** The version a fresh watcher offers and the warning it wrote for this reply; empty when it ignored it. */
    private static List<String> announcedFor(String versionInReply) {
        ScriptedTransport answers = new ScriptedTransport();
        CapturingLogSink written = new CapturingLogSink();
        answers.otherwise(200, "{\"success\":true,\"data\":{\"updateAvailable\":true,\"version\":\""
                + versionInReply + "\"}}");
        ReleaseWatcher watcher = new ReleaseWatcher(new ManualScheduler(), answers,
                TestLogs.capturing(written, new ManualClock(0), false), "https://primary.test", "2.0.57", 21,
                () -> true);
        watcher.checkOnce();
        List<String> seen = new java.util.ArrayList<>();
        watcher.availableVersion().ifPresent(seen::add);
        seen.addAll(written.texts(LogLevel.WARNING));
        return seen;
    }

    @Test
    void theUpdateReplyIsReadWithASmallCap() {
        transport.otherwise(200, NEWER);
        failoverChecker().checkOnce();
        assertEquals(ReleaseWatcher.MAX_REPLY_BYTES, transport.calls().get(0).call().maxResponseBytes());
        assertTrue(ReleaseWatcher.MAX_REPLY_BYTES <= 64 * 1024);
    }

    @Test
    void devBuildsAndPlainHttpNeverCheck() {
        checker("https://api.mlsac.net", "2.0.dev").start();
        scheduler.advance(10_000);
        assertTrue(transport.calls().isEmpty());
        checker("http://api.mlsac.net", "2.0.5").start();
        scheduler.advance(10_000);
        assertTrue(transport.calls().isEmpty());
        assertEquals(1, sink.texts(LogLevel.WARNING).size());
    }
}
