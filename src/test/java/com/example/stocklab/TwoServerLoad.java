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

/**
 * 진짜 서버(JVM) 두 대에 요청을 번갈아 보냅니다. 화면의 "서버 두 대" 시나리오는 한 JVM 안의 객체 두 개로 흉내 낸 것이고,
 * 이건 프로세스를 정말 두 개 띄워서 확인합니다. 띄우는 법은 README 6장.
 *
 * <p>인자: 방식. jvm 의 how 값(sync, sync-tx) 또는 "dblock:conditional", "redislock:redisson" 처럼 기능:방식. 기본은 sync.
 */
public class TwoServerLoad {

    static final String[] SERVERS = {"http://localhost:8101", "http://localhost:8102"};
    static final int REQUESTS = 1_000;

    public static void main(String[] args) throws Exception {
        String arg = args.length > 0 ? args[0] : "sync";
        String feature = arg.contains(":") ? arg.substring(0, arg.indexOf(':')) : "jvm";
        String how = arg.contains(":") ? arg.substring(arg.indexOf(':') + 1) : arg;
        HttpClient client = HttpClient.newHttpClient();

        send(client, post(SERVERS[0] + "/api/" + feature + "/reset?stock=100"));

        Map<String, Integer> results = new ConcurrentHashMap<>();
        ExecutorService pool = Executors.newFixedThreadPool(64);
        long begin = System.currentTimeMillis();
        for (int i = 0; i < REQUESTS; i++) {
            String server = SERVERS[i % 2];   // 번갈아
            pool.submit(() -> {
                try {
                    String body = send(client, post(server + "/api/" + feature + "/buy?how=" + how));
                    String result = body.replaceAll("(?s).*\"result\":\"([^\"]*)\".*", "$1");
                    results.merge(result.startsWith("실패") ? "실패" : result, 1, Integer::sum);
                } catch (Exception e) {
                    results.merge("연결 실패", 1, Integer::sum);
                }
            });
        }
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.MINUTES);

        System.out.println(feature + ":" + how + " 걸린 시간 " + (System.currentTimeMillis() - begin) + "ms");
        System.out.println("결과별 건수: " + new TreeMap<>(results));
        System.out.println("상태: " + send(client, HttpRequest.newBuilder(URI.create(SERVERS[0] + "/api/" + feature + "/state")).GET().build())
                .replaceAll("(?s).*\"state\":(\\{[^}]*\\}).*", "$1"));
    }

    static HttpRequest post(String url) {
        return HttpRequest.newBuilder(URI.create(url)).POST(HttpRequest.BodyPublishers.noBody()).build();
    }

    static String send(HttpClient client, HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString()).body();
    }
}
