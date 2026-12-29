package com.jxrisk.app.acl.batch;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.jxdatamid.spi.model.TaskState;
import com.jxrisk.app.acl.config.AclProperties;
import com.jxrisk.app.acl.fin.FinHttpClient;
import com.jxrisk.app.acl.log.SensitiveLogSanitizer;
import com.jxrisk.app.platform.PlatformException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FxjxBatchAdapterTest {

    private static WireMockServer server;
    private FxjxBatchAdapter adapter;

    @BeforeAll
    static void startServer() {
        server = new WireMockServer(options().dynamicPort());
        server.start();
    }

    @AfterAll
    static void stopServer() {
        server.stop();
    }

    @BeforeEach
    void setUp() {
        server.resetAll();
        AclProperties properties = new AclProperties();
        properties.getBatch().setBaseUrl("http://localhost:" + server.port());
        properties.getBatch().setTimeout(Duration.ofSeconds(5));
        properties.getBatch().setUnknownStatusThreshold(3);
        adapter = new FxjxBatchAdapter(properties, new FinHttpClient(), new SensitiveLogSanitizer());
    }

    @AfterEach
    void tearDown() {
        server.resetAll();
    }

    @Test
    void submitsPollsListsAndChecksHealthOverLegacyEndpoints() {
        server.stubFor(post(urlEqualTo("/sysBatchApi/exeJixuAdapterAsync/50"))
                .willReturn(json("{\"instanceid\":\"inst-1\",\"jobStatus\":\"RUN\",\"jobMsg\":\"执行中\"}")));
        FxjxBatchAdapter.BatchSubmitResult submit = adapter.submit("50",
                Map.of("exeDate", "2026-12-29", "portnums", java.util.List.of("P1", "P2")));
        assertThat(submit.state()).isEqualTo(TaskState.RUNNING);
        assertThat(submit.instanceId()).isEqualTo("inst-1");

        server.stubFor(post(urlEqualTo("/sysBatchApi/fetchJobStatus/inst-1"))
                .willReturn(json("{\"instanceid\":\"inst-1\",\"jobStatus\":\"RUN\",\"jobMsg\":\"执行中\"}")));
        FxjxBatchAdapter.BatchStatusResult running = adapter.fetchJobStatus("inst-1");
        assertThat(running.state()).isEqualTo(TaskState.RUNNING);
        assertThat(running.timedOut()).isFalse();

        server.stubFor(post(urlEqualTo("/sysBatchApi/fetchJobStatus/inst-1"))
                .willReturn(json("{\"instanceid\":\"inst-1\",\"jobStatus\":\"END\",\"jobMsg\":\"completed\"}")));
        FxjxBatchAdapter.BatchStatusResult done = adapter.fetchJobStatus("inst-1");
        assertThat(done.state()).isEqualTo(TaskState.SUCCEEDED);
        assertThat(done.errorCode()).isNull();

        server.stubFor(post(urlEqualTo("/sysBatchApi/getJobList"))
                .willReturn(json("{\"50\":\"日终任务\",\"51\":\"试算任务\"}")));
        Map<String, Object> jobs = adapter.getJobList();
        assertThat(jobs).containsEntry("50", "日终任务").containsEntry("51", "试算任务");

        server.stubFor(get(urlEqualTo("/sysBatchApi/health"))
                .willReturn(json("{\"status\":\"UP\"}")));
        assertThat(adapter.health()).isTrue();
    }

    @Test
    void missingRecordRunEventuallyTimesOutInsteadOfLoopingForever() {
        server.stubFor(post(urlEqualTo("/sysBatchApi/fetchJobStatus/ghost"))
                .willReturn(json("{\"jobStatus\":\"RUN\",\"jobMsg\":\"执行中\"}")));
        FxjxBatchAdapter.BatchStatusResult first = adapter.fetchJobStatus("ghost");
        FxjxBatchAdapter.BatchStatusResult second = adapter.fetchJobStatus("ghost");
        FxjxBatchAdapter.BatchStatusResult third = adapter.fetchJobStatus("ghost");
        assertThat(first.state()).isEqualTo(TaskState.RUNNING);
        assertThat(second.state()).isEqualTo(TaskState.RUNNING);
        assertThat(third.state()).isEqualTo(TaskState.TIMEOUT);
        assertThat(third.timedOut()).isTrue();
        assertThat(third.errorCode()).isEqualTo("50002");
    }

    @Test
    void submitRejectsBrokenOrIncompleteRequests() {
        server.stubFor(post(urlEqualTo("/sysBatchApi/exeJixuAdapterAsync/50"))
                .willReturn(json("{\"jobStatus\":\"BRK\",\"jobMsg\":\"中断\"}")));
        assertThatThrownBy(() -> adapter.submit("50", Map.of("exeDate", "2026-12-29")))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode().code()).isEqualTo("50001"));

        assertThatThrownBy(() -> adapter.submit("50", Map.of("portnums", java.util.List.of("P1"))))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode().code()).isEqualTo("10001"));
    }

    private static com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder json(String body) {
        return aResponse().withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(body);
    }
}
