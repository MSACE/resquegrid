//package com.resquegrid.backend.simulation;
//
//import java.net.URI;
//import java.net.http.HttpClient;
//import java.net.http.HttpRequest;
//import java.net.http.HttpResponse;
//import java.time.Duration;
//import java.time.Instant;
//import java.util.ArrayList;
//import java.util.Collections;
//import java.util.List;
//import java.util.Random;
//import java.util.concurrent.ConcurrentLinkedQueue;
//import java.util.concurrent.ExecutorService;
//import java.util.concurrent.Executors;
//import java.util.concurrent.atomic.AtomicInteger;
//
///**
// * Technical load simulation and performance testing tool.
// * Spawns 5,000 concurrent Virtual Threads to flood the coordinates registry and dispatches,
// * measuring system latencies, percentiles, and throughput.
// */
//public class ResqueGridStressTester {
//
//    private static final String TARGET_URL = "http://localhost:8080/api/v1/emergency/raise";
//    private static final int TOTAL_REQUESTS = 5000;
//    private static final double BASE_LAT = 12.9716;
//    private static final double BASE_LON = 77.5946;
//    private static final Random RANDOM = new Random();
//
//    public static void main(String[] args) throws InterruptedException {
//        System.out.println("================================================================");
//        System.out.println("   RESQUEGRID JAVA 21 VIRTUAL THREADS HIGH-CONCURRENCY TESTER   ");
//        System.out.println("================================================================");
//        System.out.println("Target API URL: " + TARGET_URL);
//        System.out.println("Simulating    : " + TOTAL_REQUESTS + " concurrent emergency broadcasts...");
//        System.out.println("Spinning up Virtual Thread Task Scheduler...");
//
//        // Build highly optimized HTTP Client for virtual thread reuse
//        HttpClient httpClient = HttpClient.newBuilder()
//                .connectTimeout(Duration.ofSeconds(10))
//                .build();
//
//        ConcurrentLinkedQueue<Long> latencies = new ConcurrentLinkedQueue<>();
//        AtomicInteger successCounter = new AtomicInteger(0);
//        AtomicInteger failureCounter = new AtomicInteger(0);
//
//        Instant startTotal = Instant.now();
//
//        // Spawn a thread-per-task executor explicitly backing Java 21 Virtual Threads
//        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
//            for (int i = 0; i < TOTAL_REQUESTS; i++) {
//                final int reqId = i;
//                executor.submit(() -> {
//                    // Random coordinates within a localized high-density sector
//                    double latOffset = (RANDOM.nextDouble() - 0.5) * 0.1;
//                    double lonOffset = (RANDOM.nextDouble() - 0.5) * 0.1;
//                    double lat = BASE_LAT + latOffset;
//                    double lon = BASE_LON + lonOffset;
//
//                    String jsonBody = String.format(
//                            "{\"name\":\"Simulated Citizen #%d\",\"phone\":\"999-555-%04d\",\"description\":\"High-concurrency virtual thread simulation load test distress node.\",\"urgency\":\"HIGH\",\"latitude\":%.6f,\"longitude\":%.6f}",
//                            reqId, reqId, lat, lon
//                    );
//
//                    HttpRequest request = HttpRequest.newBuilder()
//                            .uri(URI.create(TARGET_URL))
//                            .header("Content-Type", "application/json")
//                            .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
//                            .build();
//
//                    Instant startRequest = Instant.now();
//                    try {
//                        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
//                        Instant endRequest = Instant.now();
//                        long latency = Duration.between(startRequest, endRequest).toMillis();
//                        latencies.add(latency);
//
//                        if (response.statusCode() == 201) {
//                            successCounter.incrementAndGet();
//                        } else {
//                            failureCounter.incrementAndGet();
//                        }
//                    } catch (Exception e) {
//                        failureCounter.incrementAndGet();
//                    }
//                });
//            }
//        } // Wait for all virtual thread executions to shut down
//
//        Instant endTotal = Instant.now();
//        long totalDurationMs = Duration.between(startTotal, endTotal).toMillis();
//
//        printReport(totalDurationMs, successCounter.get(), failureCounter.get(), latencies);
//    }
//
//    private static void printReport(long totalDurationMs, int success, int failures, ConcurrentLinkedQueue<Long> latenciesQueue) {
//        List<Long> latencies = new ArrayList<>(latenciesQueue);
//        Collections.sort(latencies);
//
//        int total = success + failures;
//        double durationSeconds = totalDurationMs / 1000.0;
//        double rps = total / durationSeconds;
//
//        long sum = 0;
//        for (long l : latencies) {
//            sum += l;
//        }
//        double avg = latencies.isEmpty() ? 0 : (double) sum / latencies.size();
//
//        long p50 = 0, p90 = 0, p95 = 0, p99 = 0;
//        if (!latencies.isEmpty()) {
//            p50 = latencies.get((int) (latencies.size() * 0.50));
//            p90 = latencies.get((int) (latencies.size() * 0.90));
//            p95 = latencies.get((int) (latencies.size() * 0.95));
//            p99 = latencies.get((int) (latencies.size() * 0.99));
//        }
//
//        System.out.println("\n================================================================");
//        System.out.println("                RESQUEGRID PERFORMANCE SIMULATION REPORT        ");
//        System.out.println("================================================================");
//        System.out.printf("Total Requests Processed : %d\n", total);
//        System.out.printf("Successful Dispatches     : %d (%.2f%%)\n", success, (double) success / total * 100);
//        System.out.printf("Failed Registrations      : %d (%.2f%%)\n", failures, (double) failures / total * 100);
//        System.out.printf("Total Simulation Time     : %.3f seconds\n", durationSeconds);
//        System.out.printf("Grid Throughput (RPS)     : %.2f req/sec\n", rps);
//        System.out.println("----------------------------------------------------------------");
//        System.out.println("LATENCY STATISTICS (in Milliseconds):");
//        System.out.printf("  Average Latency         : %.2f ms\n", avg);
//        System.out.printf("  P50 (Median) Latency    : %d ms\n", p50);
//        System.out.printf("  P90 Latency             : %d ms\n", p90);
//        System.out.printf("  P95 Latency             : %d ms\n", p95);
//        System.out.printf("  P99 (Max Burst) Latency : %d ms\n", p99);
//        System.out.println("================================================================\n");
//    }
//}
