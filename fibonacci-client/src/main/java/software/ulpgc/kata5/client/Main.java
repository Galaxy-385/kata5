package software.ulpgc.kata5.client;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

public class Main {

    private static final String ADDRESS = "http://localhost:8080";

    public static void main(String[] args) throws InterruptedException, IOException {
        try (HttpClient client = client()) {
            while (true) {
                try {
                    int terms = ThreadLocalRandom.current().nextInt(1, 48);

                    request(client, "/api/v1/fibonacci/", terms);
                    request(client, "/api/v2/fibonacci/", terms);

                    Thread.sleep(100);

                } catch (ConnectException e) {
                    System.out.println("NGINX no está disponible. Reintentando en 2 segundos...");
                    Thread.sleep(2000);
                }
            }
        }
    }

    private static void request(HttpClient client, String route, int terms)
            throws InterruptedException, IOException {
        HttpRequest request = request(route, terms);
        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        showResponse(route, response);
    }

    private static void showResponse(String route, HttpResponse<String> response) {
        if (response.statusCode() / 100 != 2) {
            System.out.println("NGINX response " + response.statusCode());
        } else {
            String node = response.headers()
                    .firstValue("X-Node")
                    .orElse("unknown");

            System.out.println(
                    "Route: " + route + " | Node: " + node + " | Body: " + response.body()
            );
        }
    }

    private static HttpRequest request(String route, int terms) {
        return HttpRequest.newBuilder(
                        URI.create(ADDRESS).resolve(route + "?n=" + terms)
                )
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();
    }

    private static HttpClient client() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }
}
