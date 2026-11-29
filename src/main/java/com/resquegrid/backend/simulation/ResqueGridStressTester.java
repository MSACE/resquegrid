package com.resquegrid.backend.simulation;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Standalone load-simulation utility for benchmarking ResqueGrid under high concurrency.
 * Uses Java 21 Virtual Threads to dispatch configurable concurrent distress requests
 * and reports throughput (RPS) alongside P50/P90/P95/P99 latency percentiles.
 *
 * <p>Usage: pass optional target URL and request count as CLI args, e.g.:
 * {@code java ... ResqueGridStressTester http://localhost:8081/api/v1/emergency/raise 1000}</p>
 */
public class ResqueGridStressTester {

    private static final String DEFAULT_TARGET_URL = "http://localhost:8081/api/v1/emergency/raise";
    private static final int DEFAULT_TOTAL_REQUESTS = 1000;
    private static final double BASE_LAT = 12.9716;
    private static final double BASE_LON = 77.5946;
    private static final Random RANDOM = new Random();

    public static void main(String[] args) {
        String targetUrl = args.length > 0 ? args[0] : DEFAULT_TARGET_URL;
        int totalRequests = args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_TOTAL_REQUESTS;

        System.out.println("================================================================");
        System.out.println("   RESQUEGRID JAVA 21 VIRTUAL THREADS HIGH-CONCURRENCY TESTER   ");
        System.out.println("================================================================");
        System.out.println("Target API URL : " + targetUrl);
        System.out.println("Simulating     : " + totalRequests + " concurrent emergency broadcasts...");

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        ConcurrentLinkedQueue<Long> latencies = new ConcurrentLinkedQueue<>();
        AtomicInteger successCounter = new AtomicInteger(0);
        AtomicInteger failureCounter = new AtomicInteger(0);

        Instant startTotal = Instant.now();

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < totalRequests; i++) {
                final int reqId = i;
                executor.submit(() -> {
                    double lat = BASE_LAT + (RANDOM.nextDouble() - 0.5) * 0.1;
                    double lon = BASE_LON + (RANDOM.nextDouble() - 0.5) * 0.1;

                    String jsonBody = String.format(
                            "{\"name\":\"Simulated Citizen #%d\",\"phone\":\"+91-99955-%05d\",\"description\":\"High-concurrency load simulation incident.\",\"urgency\":\"HIGH\",\"latitude\":%.6f,\"longitude\":%.6f}",
                            reqId, reqId, lat, lon
                    );

                    HttpRequest request = HttpRequest.newBuilder()
                            .uri(URI.create(targetUrl))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                            .build();

                    Instant startRequest = Instant.now();
                    try {
                        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                        long latency = Duration.between(startRequest, Instant.now()).toMillis();
                        latencies.add(latency);

                        if (response.statusCode() == 201) {
                            successCounter.incrementAndGet();
                        } else {
                            failureCounter.incrementAndGet();
                        }
                    } catch (Exception e) {
                        failureCounter.incrementAndGet();
                    }
                });
            }
        }

        long totalDurationMs = Duration.between(startTotal, Instant.now()).toMillis();
        printReport(totalDurationMs, successCounter.get(), failureCounter.get(), latencies);
    }

    private static void printReport(long totalDurationMs, int success, int failures, ConcurrentLinkedQueue<Long> latenciesQueue) {
        List<Long> latencies = new ArrayList<>(latenciesQueue);
        Collections.sort(latencies);

        int total = success + failures;
        double durationSeconds = Math.max(totalDurationMs / 1000.0, 0.001);
        double rps = total / durationSeconds;

        double avg = latencies.stream().mapToLong(Long::longValue).average().orElse(0.0);
        long p50 = percentile(latencies, 0.50);
        long p90 = percentile(latencies, 0.90);
        long p95 = percentile(latencies, 0.95);
        long p99 = percentile(latencies, 0.99);

        System.out.println("\n================================================================");
        System.out.println("                RESQUEGRID PERFORMANCE SIMULATION REPORT        ");
        System.out.println("================================================================");
        System.out.printf("Total Requests Processed  : %d%n", total);
        System.out.printf("Successful Dispatches     : %d (%.2f%%)%n", success, total > 0 ? (double) success / total * 100 : 0.0);
        System.out.printf("Failed Registrations      : %d (%.2f%%)%n", failures, total > 0 ? (double) failures / total * 100 : 0.0);
        System.out.printf("Total Simulation Time     : %.3f seconds%n", durationSeconds);
        System.out.printf("Grid Throughput (RPS)     : %.2f req/sec%n", rps);
        System.out.println("----------------------------------------------------------------");
        System.out.println("LATENCY STATISTICS (ms):");
        System.out.printf("  Average Latency         : %.2f ms%n", avg);
        System.out.printf("  P50 (Median) Latency    : %d ms%n", p50);
        System.out.printf("  P90 Latency             : %d ms%n", p90);
        System.out.printf("  P95 Latency             : %d ms%n", p95);
        System.out.printf("  P99 (Max Burst) Latency : %d ms%n", p99);
        System.out.println("================================================================\n");
    }

    private static long percentile(List<Long> sorted, double p) {
        if (sorted.isEmpty()) return 0;
        int idx = Math.min((int) (sorted.size() * p), sorted.size() - 1);
        return sorted.get(idx);
    }
}
