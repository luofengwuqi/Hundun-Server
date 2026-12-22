package com.hundun.server.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Service
public class HostMonitorService {

    private static final String NETDATA_API = "http://127.0.0.1:19999/api/v1/data";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration CACHE_DURATION = Duration.ofSeconds(5);
    private static final ProxySelector DIRECT = new ProxySelector() {
        @Override
        public List<Proxy> select(URI uri) {
            return List.of(Proxy.NO_PROXY);
        }

        @Override
        public void connectFailed(URI uri, SocketAddress socket, IOException error) {
        }
    };
    private static final Map<String, Chart> CHARTS = Map.of(
            "cpu", new Chart("system.cpu", "guest_nice", "guest", "steal", "softirq", "irq", "user", "system", "nice", "iowait"),
            "ram", new Chart("system.ram", "free", "used", "cached", "buffers"),
            "available", new Chart("mem.available", "avail"),
            "rootDisk", new Chart("disk_space./", "avail", "used", "reserved for root"),
            "diskIo", new Chart("system.io", "reads", "writes"),
            "network", new Chart("system.net", "received", "sent"),
            "load", new Chart("system.load", "load1", "load5", "load15"),
            "uptime", new Chart("system.uptime", "uptime"),
            "swap", new Chart("mem.swap", "free", "used"));

    private final HttpClient client = HttpClient.newBuilder()
            .proxy(DIRECT)
            .connectTimeout(REQUEST_TIMEOUT)
            .build();
    private final ObjectMapper mapper;
    private Instant expiresAt = Instant.EPOCH;
    private Map<String, Sample> cached = Map.of();

    public HostMonitorService(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public synchronized Map<String, Sample> read() {
        if (!Instant.now().isBefore(expiresAt)) {
            Map<String, CompletableFuture<Sample>> requests = new HashMap<>();
            CHARTS.forEach((key, chart) -> requests.put(key, fetch(chart)));
            Map<String, Sample> samples = new HashMap<>();
            requests.forEach((key, request) -> {
                Sample sample = request.join();
                if (sample != null) samples.put(key, sample);
            });
            cached = Map.copyOf(samples);
            expiresAt = Instant.now().plus(CACHE_DURATION);
        }
        if (cached.isEmpty()) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, "暂时取不到 Netdata 的主机指标");
        }
        return cached;
    }

    private CompletableFuture<Sample> fetch(Chart chart) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(
                        NETDATA_API + "?chart=" + chart.id() + "&after=-12&points=2&format=json"))
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> response.statusCode() == 200 ? parse(chart, response.body()) : null)
                .completeOnTimeout(null, REQUEST_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)
                .exceptionally(error -> null);
    }

    private Sample parse(Chart chart, String body) {
        try {
            JsonNode response = mapper.readTree(body);
            JsonNode labels = response.path("labels");
            JsonNode rows = response.path("data");
            if (!labels.isArray() || !rows.isArray() || !"time".equals(labels.path(0).asText())) {
                return null;
            }
            Sample latest = null;
            for (JsonNode row : rows) {
                JsonNode timestamp = row.path(0);
                if (!timestamp.isIntegralNumber() || timestamp.asLong() <= 0
                        || (latest != null && timestamp.asLong() <= latest.timestamp())) {
                    continue;
                }
                Map<String, Double> values = new HashMap<>();
                for (int index = 1; index < labels.size(); index++) {
                    String label = labels.path(index).asText();
                    JsonNode value = row.path(index);
                    if (chart.dimensions().contains(label) && value.isNumber() && Double.isFinite(value.asDouble())) {
                        values.put(label, value.asDouble());
                    }
                }
                if (!values.isEmpty()) latest = new Sample(timestamp.asLong(), values);
            }
            return latest;
        } catch (IOException error) {
            return null;
        }
    }

    private record Chart(String id, List<String> dimensions) {
        Chart(String id, String... dimensions) {
            this(id, List.of(dimensions));
        }
    }

    public record Sample(long timestamp, Map<String, Double> values) {
    }
}
