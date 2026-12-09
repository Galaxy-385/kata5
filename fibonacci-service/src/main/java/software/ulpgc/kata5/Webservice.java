package software.ulpgc.kata5;

import com.google.gson.Gson;
import io.javalin.Javalin;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

public class Webservice {

    private final String id;
    private final String host;
    private final int port;
    private final String consulUrl;
    private final String serviceName;

    public Webservice(String id, String host, int port, String consulUrl, String serviceName) {
        this.id = id;
        this.host = host;
        this.port = port;
        this.consulUrl = consulUrl;
        this.serviceName = serviceName;
    }

    public void start() throws IOException, InterruptedException {
        Javalin app = Javalin.create(config -> {
            config.jetty.host = "0.0.0.0";
            config.jetty.port = port;

            config.routes.get("/health", ctx -> {
                ctx.header("X-Node", id);
                ctx.status(200).result("OK");
            });

            config.routes.get("/", ctx -> {
                ctx.header("X-Node", id);

                String parameter = ctx.queryParam("n");

                if (parameter == null) {
                    ctx.status(400).result("Missing parameter: n");
                    return;
                }

                try {
                    int n = Integer.parseInt(parameter);

                    if (n < 0 || n > 92) {
                        ctx.status(400).result("n must be between 0 and 92");
                        return;
                    }

                    ctx.result(String.valueOf(fibonacci(n)));

                } catch (NumberFormatException e) {
                    ctx.status(400).result("Invalid parameter: n");
                }
            });
        });

        app.start();

        registerInConsul();
    }

    private long fibonacci(int n) {
        long previous = 0;
        long current = 1;

        for (int i = 0; i < n; i++) {
            long next = previous + current;
            previous = current;
            current = next;
        }

        return previous;
    }

    private void registerInConsul() throws IOException, InterruptedException {
        String address = advertisedAddress();

        Map<String, Object> check = Map.of(
                "HTTP", "http://" + address + ":" + port + "/health",
                "Interval", "5s",
                "Timeout", "2s",
                "DeregisterCriticalServiceAfter", "10m"
        );

        Map<String, Object> service = Map.of(
                "ID", id,
                "Name", serviceName,
                "Address", address,
                "Port", port,
                "Check", check
        );

        String json = new Gson().toJson(service);

        String url = consulUrl.replaceAll("/+$", "")
                + "/v1/agent/service/register";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException(
                    "Consul registration failed: " + response.statusCode()
            );
        }
    }

    private String advertisedAddress() {
        if (host.equals("localhost")
                || host.equals("127.0.0.1")
                || host.equals("0.0.0.0")) {
            return "host.docker.internal";
        }

        return host;
    }
}
