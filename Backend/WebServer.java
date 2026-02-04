import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;

public class WebServer {

    private static final String TASK_ENDPOINT = "/task";
    private static final String STATUS_ENDPOINT = "/status";

    private static final String PRICES_ENDPOINT = "/api/prices/latest";
    private static final String HISTORICAL_GRAPH_ENDPOINT = "/api/graph/historical";
    private static final String MULTIPLE_GRAPH_ENDPOINT = "/api/graph/multiple";
    private static final String OVERLAY_GRAPH_ENDPOINT = "/api/graph/overlay";
    private static final String REGRESSION_GRAPH_ENDPOINT = "/api/graph/regression";
    private static final String STATIC_FILES_ENDPOINT = "/";

    private final int port;
    private HttpServer server;
    private CryptoDataCollector cryptoCollector;
    private ScheduledExecutorService scheduler;

    public static void main(String[] args) {
        int serverPort = 8080;
        if (args.length == 1) {
            serverPort = Integer.parseInt(args[0]);
        }

        WebServer webServer = new WebServer(serverPort);
        webServer.startServer();

        System.out.println("CryptoTracker servidor iniciado en puerto " + serverPort);
        System.out.println("Frontend: http://localhost:" + serverPort);
    }

    public WebServer(int port) {
        this.port = port;
        this.cryptoCollector = new CryptoDataCollector();
        this.scheduler = Executors.newScheduledThreadPool(2);
    }

    public void startServer() {
        try {
            this.server = HttpServer.create(new InetSocketAddress(port), 0);
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }

        server.createContext(STATUS_ENDPOINT, this::handleStatusCheckRequest);
        server.createContext(TASK_ENDPOINT, this::handleTaskRequest);
        server.createContext(PRICES_ENDPOINT, this::handleLatestPricesRequest);
        server.createContext(HISTORICAL_GRAPH_ENDPOINT, this::handleHistoricalGraphRequest);
        server.createContext(MULTIPLE_GRAPH_ENDPOINT, this::handleMultipleGraphRequest);
        server.createContext(OVERLAY_GRAPH_ENDPOINT, this::handleOverlayGraphRequest);
        server.createContext(REGRESSION_GRAPH_ENDPOINT, this::handleRegressionGraphRequest);
        server.createContext(STATIC_FILES_ENDPOINT, this::handleStaticFileRequest);

        server.setExecutor(Executors.newFixedThreadPool(20));
        server.start();

        startCryptoDataCollection();
    }

    // ========= MÉTODO MODIFICADO: PROCESO AUTOMÁTICO =========
    /**
     * MODIFICADO: Proceso automático - SÍ guarda en BD, siempre USD
     */
    private void startCryptoDataCollection() {
        scheduler.scheduleAtFixedRate(() -> {
            try {
                // CAMBIO: Usar el nuevo método que siempre guarda en USD
                cryptoCollector.collectAndSaveToDatabase();
                System.out.println("Datos automáticos guardados en BD (USD): " + java.time.LocalDateTime.now());
            } catch (Exception e) {
                System.err.println("Error en proceso automático: " + e.getMessage());
                e.printStackTrace();
            }
        }, 0, 1, TimeUnit.MINUTES);
    }

    // ========= HANDLERS CRYPTOTRACKER =========

    // ========= MÉTODO MODIFICADO: BOTÓN MANUAL =========
    /**
     * MODIFICADO: Botón manual - NO guarda en BD, usa divisa seleccionada
     */
    private void handleLatestPricesRequest(HttpExchange exchange) throws IOException {
        try {
            String method = exchange.getRequestMethod();

            if ("POST".equalsIgnoreCase(method)) {
                byte[] bodyBytes = exchange.getRequestBody().readAllBytes();
                String requestBody = new String(bodyBytes);

                System.out.println("DEBUG: Botón manual - Request: " + requestBody);

                // CAMBIO: Usar el nuevo método que NO guarda en BD
                this.cryptoCollector.collectForDisplayOnly(requestBody)
                    .thenAccept(filteredJson -> {
                        try {
                            System.out.println("DEBUG: Botón manual - Datos obtenidos para display únicamente");
                            this.sendJsonResponse(filteredJson, exchange);
                        } catch (IOException e) {
                            System.err.println("Error enviando respuesta: " + e.getMessage());
                        }
                    })
                    .exceptionally(throwable -> {
                        try {
                            System.err.println("Error en botón manual: " + throwable.getMessage());
                            this.sendErrorResponse("Error obteniendo datos para display: " + throwable.getMessage(), exchange);
                        } catch (IOException e) {
                            System.err.println("Error enviando error: " + e.getMessage());
                        }
                        return null;
                    });

            } else if ("GET".equalsIgnoreCase(method)) {
                // GET sigue igual - lee desde BD
                String json = this.cryptoCollector.getLatestPricesFromDB();
                this.sendJsonResponse(json, exchange);
                
            } else {
                exchange.sendResponseHeaders(405, -1); // Method Not Allowed
            }
        } catch (Exception e) {
            e.printStackTrace();
            this.sendErrorResponse("Error procesando precios: " + e.getMessage(), exchange);
        }
    }

    // ========= RESTO DE MÉTODOS SIN CAMBIOS =========

    private void handleHistoricalGraphRequest(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            exchange.close();
            return;
        }

        try {
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getQuery());
            String coin = params.getOrDefault("coin", "BTC");
            int hours = Integer.parseInt(params.getOrDefault("hours", "24"));

            byte[] imageBytes = CryptoChartGenerator.generateHistoricalChart(coin, hours);
            sendImageResponse(imageBytes, exchange);
        } catch (Exception e) {
            sendErrorResponse("Error generando gráfico: " + e.getMessage(), exchange);
        }
    }

    private void handleMultipleGraphRequest(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            exchange.close();
            return;
        }

        try {
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getQuery());
            int hours = Integer.parseInt(params.getOrDefault("hours", "24"));

            byte[] imageBytes = CryptoChartGenerator.generateMultipleChart(hours);
            sendImageResponse(imageBytes, exchange);
        } catch (Exception e) {
            sendErrorResponse("Error generando gráfico múltiple: " + e.getMessage(), exchange);
        }
    }

    private void handleOverlayGraphRequest(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            exchange.close();
            return;
        }

        try {
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getQuery());
            String cryptos = params.getOrDefault("cryptos", "BTC,ETH");
            String start = params.getOrDefault("start", "00:00");
            String end = params.getOrDefault("end", "23:59");

            byte[] imageBytes = CryptoChartGenerator.generateOverlayChart(cryptos, start, end);
            sendImageResponse(imageBytes, exchange);
        } catch (Exception e) {
            sendErrorResponse("Error generando superposición: " + e.getMessage(), exchange);
        }
    }

    private void handleRegressionGraphRequest(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            exchange.close();
            return;
        }

        try {
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getQuery());
            String coin = params.getOrDefault("coin", "BTC");
            String start = params.getOrDefault("start", "00:00");
            String end = params.getOrDefault("end", "23:59");

            byte[] imageBytes = CryptoChartGenerator.generateRegressionChart(coin, start, end);
            sendImageResponse(imageBytes, exchange);
        } catch (Exception e) {
            sendErrorResponse("Error generando regresión: " + e.getMessage(), exchange);
        }
    }

    private void handleStaticFileRequest(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (path.equals("/"))
            path = "/index.html";

        try {
            String filePath = "../Frontend" + path;
            byte[] content = Files.readAllBytes(Paths.get(filePath));
            String contentType = getContentType(path);

            Headers headers = exchange.getResponseHeaders();
            headers.set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, content.length);

            OutputStream os = exchange.getResponseBody();
            os.write(content);
            os.flush();
            os.close();
        } catch (IOException e) {
            String notFound = "<h1>404 - Archivo no encontrado</h1>";
            exchange.sendResponseHeaders(404, notFound.getBytes().length);
            OutputStream os = exchange.getResponseBody();
            os.write(notFound.getBytes());
            os.flush();
            os.close();
        }
    }

    // ========= HANDLERS ORIGINALES =========

    private void handleTaskRequest(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            exchange.close();
            return;
        }

        Headers headers = exchange.getRequestHeaders();
        if (headers.containsKey("X-Test") && headers.get("X-Test").get(0).equalsIgnoreCase("true")) {
            sendResponse("123\n".getBytes(), exchange);
            return;
        }

        boolean debug = headers.containsKey("X-Debug") && headers.get("X-Debug").get(0).equalsIgnoreCase("true");

        long start = System.nanoTime();
        byte[] requestBytes = exchange.getRequestBody().readAllBytes();
        byte[] responseBytes = calculateResponse(requestBytes);
        long finish = System.nanoTime();

        if (debug) {
            String debugInfo = String.format("Tiempo: %d ns", (finish - start));
            exchange.getResponseHeaders().put("X-Debug-Info", Arrays.asList(debugInfo));
        }

        sendResponse(responseBytes, exchange);
    }

    private void handleStatusCheckRequest(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            exchange.close();
            return;
        }
        sendResponse("CryptoTracker servidor está funcionando\n".getBytes(), exchange);
    }

    // ========= UTILITARIOS =========

    private void sendJsonResponse(String json, HttpExchange exchange) throws IOException {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json");
        headers.set("Access-Control-Allow-Origin", "*");

        exchange.sendResponseHeaders(200, json.getBytes().length);
        OutputStream os = exchange.getResponseBody();
        os.write(json.getBytes());
        os.flush();
        os.close();
    }

    private void sendImageResponse(byte[] img, HttpExchange exchange) throws IOException {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "image/png");

        exchange.sendResponseHeaders(200, img.length);
        OutputStream os = exchange.getResponseBody();
        os.write(img);
        os.flush();
        os.close();
    }

    private void sendErrorResponse(String msg, HttpExchange exchange) throws IOException {
        sendJsonResponse("{\"error\": \"" + msg + "\"}", exchange);
    }

    private byte[] calculateResponse(byte[] requestBytes) {
        String body = new String(requestBytes);
        String[] nums = body.split(",");
        java.math.BigInteger result = java.math.BigInteger.ONE;

        for (String n : nums) {
            result = result.multiply(new java.math.BigInteger(n));
        }

        return String.format("El resultado de la multiplicación es %s\n", result).getBytes();
    }

    private void sendResponse(byte[] responseBytes, HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(200, responseBytes.length);
        OutputStream os = exchange.getResponseBody();
        os.write(responseBytes);
        os.flush();
        os.close();
    }

    private Map<String, String> parseQueryParams(String query) {
        Map<String, String> params = new HashMap<>();
        if (query != null) {
            String[] pairs = query.split("&");
            for (String pair : pairs) {
                String[] kv = pair.split("=");
                if (kv.length == 2) {
                    try {
                        params.put(URLDecoder.decode(kv[0], "UTF-8"), URLDecoder.decode(kv[1], "UTF-8"));
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        return params;
    }

    private String getContentType(String path) {
        if (path.endsWith(".html"))
            return "text/html";
        if (path.endsWith(".css"))
            return "text/css";
        if (path.endsWith(".js"))
            return "application/javascript";
        if (path.endsWith(".png"))
            return "image/png";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg"))
            return "image/jpeg";
        if (path.endsWith(".svg"))
            return "image/svg+xml";
        return "text/plain";
    }
}