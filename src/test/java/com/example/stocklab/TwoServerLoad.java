package com.example.stocklab;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class TwoServerLoad {

    static final String[] SERVERS = {"http://localhost:8101", "http://localhost:8102"};
    static final int REQUESTS = 1_000;

    public static void main(String[] args) throws Exception {
        String path = args.length > 0 ? args[0] : "sync";
        HttpClient client = HttpClient.newHttpClient();

        // 상품 하나 만들기(CRUD API)
        String created = send(client, HttpRequest.newBuilder(URI.create(SERVERS[0] + "/products"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"limited\",\"stock\":100}")).build());
        String id = created.replaceAll(".*\"id\":(\\d+).*", "$1");

        Map<Integer, Integer> statuses = new ConcurrentHashMap<>();
        ExecutorService pool = Executors.newFixedThreadPool(64);
        for (int i = 0; i < REQUESTS; i++) {
            String server = SERVERS[i % 2];   // 번갈아
            pool.submit(() -> {
                HttpRequest request = HttpRequest.newBuilder(URI.create(server + "/products/" + id + "/decrease/" + path))
                        .POST(HttpRequest.BodyPublishers.noBody()).build();
                try {
                    int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                    statuses.merge(status, 1, Integer::sum);
                } catch (Exception e) {
                    statuses.merge(-1, 1, Integer::sum);
                }
            });
        }
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.MINUTES);

        System.out.println("응답 코드별 건수: " + new TreeMap<>(statuses));   // 200 성공, 409 품절
        System.out.println("상품: " + send(client, HttpRequest.newBuilder(URI.create(SERVERS[0] + "/products/" + id)).GET().build()));
    }

    static String send(HttpClient client, HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString()).body();
    }

}
