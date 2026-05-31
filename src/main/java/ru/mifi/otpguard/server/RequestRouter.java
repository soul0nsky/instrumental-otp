package ru.mifi.otpguard.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public class RequestRouter implements HttpHandler {

    private static final Logger log = LoggerFactory.getLogger(RequestRouter.class);

    private final Map<String, AbstractEndpoint> routes = new LinkedHashMap<>();

    public void route(String pathPrefix, AbstractEndpoint endpoint) {
        routes.put(pathPrefix, endpoint);
        log.debug("Route registered: {}", pathPrefix);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        AbstractEndpoint matched = resolve(path);

        if (matched != null) {
            matched.handle(exchange);
        } else {
            log.warn("No route for: {} {}", exchange.getRequestMethod(), path);
            byte[] body = "{\"error\":\"Not found\",\"status\":404}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(404, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        }
    }

    AbstractEndpoint resolve(String path) {
        for (Map.Entry<String, AbstractEndpoint> entry : routes.entrySet()) {
            String prefix = entry.getKey();
            if (path.equals(prefix) || path.startsWith(prefix + "/") || path.startsWith(prefix + "?")) {
                return entry.getValue();
            }
        }
        return null;
    }
}
