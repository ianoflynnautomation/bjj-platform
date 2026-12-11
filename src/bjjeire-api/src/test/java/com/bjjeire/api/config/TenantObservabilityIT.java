package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.OutputStreamAppender;
import ch.qos.logback.core.encoder.Encoder;
import ch.qos.logback.core.read.ListAppender;
import ch.qos.logback.core.spi.AppenderAttachable;
import com.bjjeire.api.config.MetricsPortConfig.MetricsConnector;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.resources.Resource;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.logback.StructuredLogEncoder;
import org.springframework.security.web.FilterChainProxy;

/** A request's log line, the metrics scrape and the trace resource all name this organisation (#9152). */
@Tag("#9152")
class TenantObservabilityIT extends MongoIntegrationTest {
    private static final String TENANT = "bjjeire";

    @Autowired
    private OpenTelemetry openTelemetry;

    @Autowired
    private MetricsConnector metricsConnector;

    @Test
    void shouldCarryTheTenantOnTheRequestLogTheMetricsScrapeAndTheTraceResource() throws Exception {
        String logLine = requestLogLine();
        assertThat(logLine).contains("\"tenant\":\"" + TENANT + "\"");

        restTemplate.getForEntity("/health", String.class);
        HttpResponse<String> scrape = HttpClient.newHttpClient()
                .send(
                        HttpRequest.newBuilder()
                                .uri(URI.create("http://127.0.0.1:" + metricsConnector.localPort() + "/metrics"))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertThat(scrape.statusCode()).isEqualTo(200);
        assertThat(scrape.body()).contains("tenant=\"" + TENANT + "\"");
        assertThat(scrape.body()).contains("http_server_requests");

        assertThat(openTelemetry).isInstanceOf(OpenTelemetrySdk.class);
        assertThat(traceResource((OpenTelemetrySdk) openTelemetry)
                        .getAttribute(AttributeKey.stringKey("bjj_platform.tenant")))
                .isEqualTo(TENANT);
    }

    /**
     * With the trace exporter set to {@code none} a started span is not recorded, so the tenant is read from the tracer
     * resource a recorded span would carry.
     */
    private static Resource traceResource(OpenTelemetrySdk sdk) throws Exception {
        Field sharedState = sdk.getSdkTracerProvider().getClass().getDeclaredField("sharedState");
        sharedState.setAccessible(true);
        Object state = sharedState.get(sdk.getSdkTracerProvider());
        Method getResource = state.getClass().getDeclaredMethod("getResource");
        getResource.setAccessible(true);
        return (Resource) getResource.invoke(state);
    }

    private String requestLogLine() {
        Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        Encoder<ILoggingEvent> encoder = consoleEncoder(root);
        assertThat(encoder).as("structured console encoder").isNotNull();
        Logger security = (Logger) LoggerFactory.getLogger(FilterChainProxy.class);
        Level previous = security.getLevel();
        ListAppender<ILoggingEvent> captured = new ListAppender<>();
        captured.start();
        security.addAppender(captured);
        security.setLevel(Level.DEBUG);
        try {
            restTemplate.getForEntity("/health", String.class);
            assertThat(captured.list).as("a request log line").isNotEmpty();
            return new String(encoder.encode(captured.list.getFirst()), StandardCharsets.UTF_8);
        } finally {
            security.detachAppender(captured);
            security.setLevel(previous);
        }
    }

    /** The console encoder, including one nested under the OpenTelemetry appender that wraps it once the SDK is on. */
    private static Encoder<ILoggingEvent> consoleEncoder(Logger root) {
        List<String> seen = new ArrayList<>();
        Encoder<ILoggingEvent> encoder = structuredEncoder(root, seen);
        if (encoder == null) {
            throw new AssertionError("no structured console encoder among " + seen);
        }
        return encoder;
    }

    private static Encoder<ILoggingEvent> structuredEncoder(Logger root, List<String> seen) {
        LoggerContext context = root.getLoggerContext();
        for (Logger logger : context.getLoggerList()) {
            Iterator<Appender<ILoggingEvent>> appenders = logger.iteratorForAppenders();
            while (appenders.hasNext()) {
                Encoder<ILoggingEvent> encoder = structuredEncoder(appenders.next(), seen);
                if (encoder != null) {
                    return encoder;
                }
            }
        }
        return null;
    }

    private static Encoder<ILoggingEvent> structuredEncoder(Appender<ILoggingEvent> appender, List<String> seen) {
        seen.add(appender.getName() + " " + appender.getClass().getName());
        Encoder<ILoggingEvent> encoder = encoderOf(appender);
        if (encoder instanceof StructuredLogEncoder) {
            return encoder;
        }
        if (appender instanceof AppenderAttachable<?> attachable) {
            Iterator<? extends Appender<?>> nested = attachable.iteratorForAppenders();
            while (nested.hasNext()) {
                Appender<?> child = nested.next();
                if (child instanceof Appender) {
                    @SuppressWarnings("unchecked")
                    Encoder<ILoggingEvent> nestedEncoder = structuredEncoder((Appender<ILoggingEvent>) child, seen);
                    if (nestedEncoder != null) {
                        return nestedEncoder;
                    }
                }
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Encoder<ILoggingEvent> encoderOf(Appender<?> appender) {
        if (appender instanceof OutputStreamAppender<?> console) {
            return (Encoder<ILoggingEvent>) console.getEncoder();
        }
        return null;
    }
}
