import networking.WebClient;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.Comparator;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.sql.Timestamp;

public class CryptoDataCollector {
    private static final String LIVE_COIN_WATCH_API = "https://api.livecoinwatch.com/coins/map";

    // CAMBIO 0: Usar una API Key dinamica
    private final int MIN_API_PETICIONES = 100;
    private final List<String> apiKeys;
    private int peticionesRestantes;
    private static final String API_ENDPOINT_CREDITS = "https://api.livecoinwatch.com/credits";
    private String API_KEY = "TU_API_KEY_AQUI";

    // CAMBIO 1: Hardcodear la API key aquí
    // private static final String API_KEY = "dab744af-a6f9-4503-82a2-ca89116c69f9";
    private static final String SINGLE_COIN_API = "https://api.livecoinwatch.com/coins/single";
    // CAMBIO 2: Probar diferentes códigos para Hyperliquid
    private static final String[] TARGET_CRYPTOS = {
            "BTC", "ETH", "XRP", "SOL", "TRX",
            "DOGE", "ADA", "______HYPE", "BCH", "LINK" };

    // Array alternativo para probar si HYPE no funciona
    private static final String[] TARGET_CRYPTOS_ALT = {
            "BTC", "ETH", "XRP", "SOL", "TRX",
            "DOGE", "ADA", "Hyperliquid-______HYPE", "BCH", "LINK" };

    private final WebClient webClient;
    private final Map<String, CryptoData> latestPrices;
    private final Map<String, List<CryptoData>> historicalData;

    // Variable para almacenar la moneda actual
    private String currentCurrency = "USD";

    public CryptoDataCollector() {
        this.webClient = new WebClient();
        this.latestPrices = new ConcurrentHashMap<>();
        this.historicalData = new ConcurrentHashMap<>();
        this.peticionesRestantes = 0;
        this.apiKeys = List.of(
                "dab744af-a6f9-4503-82a2-ca89116c69f9", // LLAVE 1
                "e4ab5a14-88f7-44f4-84bc-992cb8dee1ae", // LLAVE 2
                "dde10dd5-3538-4c54-9b71-f5353e33018c" // LLAVE 3
        );
        System.out.println("Iniciando verificación de API keys...");
        seleccionarApiValida().join();
    }

    // ========== METODOS PARA API DINAMICA ==========

    // Función para seleccionar una API key válida
    public CompletableFuture<Boolean> seleccionarApiValida() {
        CompletableFuture<Boolean> futureResult = new CompletableFuture<>();
        API_KEY = null; // Resetea la llave activa antes de buscar una nueva
        verificarLlaveRecursivamente(0, futureResult);
        return futureResult;
    }

    // Método recursivo para verificar las API keys
    private void verificarLlaveRecursivamente(int keyIndex, CompletableFuture<Boolean> futureResult) {
        if (keyIndex >= apiKeys.size()) {
            System.err.println("CRÍTICO: Ninguna de las API keys tiene créditos suficientes (>100).");
            this.peticionesRestantes = 0;
            futureResult.complete(false); // No se encontró ninguna llave válida
            return;
        }

        API_KEY = apiKeys.get(keyIndex);
        System.out.println("INFO: Verificando créditos para la API key #" + (keyIndex + 1));

        webClient.sendPostRequest(API_ENDPOINT_CREDITS, "", getHeaders())
                .thenAccept(response -> {
                    try {
                        JSONObject json = new JSONObject(response);
                        int credits = json.optInt("dailyCreditsRemaining", 0);

                        if (credits > MIN_API_PETICIONES) {
                            this.peticionesRestantes = credits;
                            System.out.println("ÉXITO: API key #" + (keyIndex + 1)
                                    + " seleccionada. Créditos restantes: " + this.peticionesRestantes);
                            futureResult.complete(true); // Se encontró una llave válida
                        } else {
                            System.out.println("ADVERTENCIA: API key #" + (keyIndex + 1) + " tiene " + credits
                                    + " créditos. Probando la siguiente.");
                            verificarLlaveRecursivamente(keyIndex + 1, futureResult);
                        }
                    } catch (JSONException e) {
                        System.err.println("Error parseando respuesta de créditos para key #" + (keyIndex + 1));
                        verificarLlaveRecursivamente(keyIndex + 1, futureResult);
                    }
                }).exceptionally(ex -> {
                    System.err.println("Error en la petición para key #" + (keyIndex + 1));
                    verificarLlaveRecursivamente(keyIndex + 1, futureResult);
                    return null;
                });
    }

    // Funcion para inicio de cada petición y ver si hay mas de
    // MIN_CREDITOS_DISPONIBLES créditos
    // disponibles con la key activa
    private CompletableFuture<Void> asegurarCreditosSuficientes() {
        if (this.peticionesRestantes < MIN_API_PETICIONES) {
            System.out.println(
                    "ADVERTENCIA: Créditos bajos (" + this.peticionesRestantes + "). Buscando una nueva API key...");
            return seleccionarApiValida().thenAccept(success -> {
                if (!success) {
                    throw new RuntimeException("No se pudo encontrar una API key con créditos suficientes.");
                }
            }).thenApply(v -> null);
        }
        return CompletableFuture.completedFuture(null); // Créditos suficientes, proceder.
    }

    // ========= NUEVOS MÉTODOS PARA SEPARAR FUNCIONALIDADES =========

    /**
     * Método SOLO para mostrar datos en tiempo real - NO guarda en BD
     * Usado por el botón de actualizar manual
     */
    public CompletableFuture<String> collectForDisplayOnly(String requestBody) {
        JSONObject request = new JSONObject(requestBody);
        String currency = request.optString("currency", "USD");
        String sort = request.optString("sort", "code");
        String order = request.optString("order", "asc");
        int limit = request.optInt("limit", 10);
        int offset = request.optInt("offset", 0);

        CompletableFuture<String> future = new CompletableFuture<>();

        if (API_KEY == null || API_KEY.isEmpty() || "TU_API_KEY_AQUI".equals(API_KEY)) {
            System.err.println("API_KEY no configurada. Usando datos de muestra para display.");
            this.currentCurrency = currency;
            generateMockDataForDisplay(currency);
            future.complete(filterJsonForDisplay(sort, order, limit, offset));
            return future;
        }

        if (this.peticionesRestantes < MIN_API_PETICIONES) {
            System.out.println(
                    "ADVERTENCIA: Créditos bajos (" + this.peticionesRestantes + "). Buscando una nueva API key...");
            asegurarCreditosSuficientes().thenAccept(v -> {
                System.out.println("API key válida encontrada. Procediendo con la petición.");
            }).exceptionally(ex -> {
                System.err.println("Error al asegurar créditos suficientes: " + ex.getMessage());
                this.currentCurrency = currency;
                generateMockData();
                future.complete(filterJson(sort, order, limit, offset));
                return null;
            });
        }

        String requestJson = buildLiveCoinWatchRequest(currency, sort, order, offset);
        webClient.sendPostRequest(LIVE_COIN_WATCH_API, requestJson, getHeaders())
                .thenAccept(response -> {
                    try {
                        processApiResponseForDisplay(response, currency);
                        String filtered = filterJsonForDisplay(sort, order, limit, offset);
                        future.complete(filtered);
                        this.peticionesRestantes--; // Reducir créditos restantes después de una petición exitosa
                        System.out.println("Créditos restantes después de la petición: " + this.peticionesRestantes);
                    } catch (JSONException e) {
                        System.err.println("Error procesando JSON para display: " + e.getMessage());
                        this.currentCurrency = currency;
                        generateMockDataForDisplay(currency);
                        future.complete(filterJsonForDisplay(sort, order, limit, offset));
                    }
                })
                .exceptionally(e -> {
                    System.err.println("Error al llamar a API para display: " + e.getMessage());
                    this.currentCurrency = currency;
                    generateMockDataForDisplay(currency);
                    future.complete(filterJsonForDisplay(sort, order, limit, offset));
                    return null;
                });

        return future;
    }

    /**
     * Método para el proceso automático - SÍ guarda en BD, siempre en USD
     * Usado por el scheduler cada minuto
     */
    public void collectAndSaveToDatabase() {
        String currency = "USD"; // SIEMPRE USD para el proceso automático
        String sort = "rank";
        String order = "ascending";
        int offset = 0;

        if (API_KEY == null || API_KEY.isEmpty() || "TU_API_KEY_AQUI".equals(API_KEY)) {
            System.err.println("Warning: LCW_API_KEY no configurada para proceso automático");
            generateMockDataAndSave();
            return;
        }

        String requestBody = buildLiveCoinWatchRequest(currency, sort, order, offset);
        System.out.println("DEBUG: Proceso automático - Request body: " + requestBody);

        CompletableFuture<String> future = webClient.sendPostRequest(LIVE_COIN_WATCH_API, requestBody, getHeaders());

        future.thenAccept(response -> {
            try {
                System.out.println("DEBUG: Proceso automático - API Response recibida");
                processApiResponseAndSave(response, currency);
                System.out.println("Datos guardados en BD desde proceso automático: " + java.time.LocalDateTime.now());
            } catch (Exception e) {
                System.err.println("Error en proceso automático: " + e.getMessage());
                e.printStackTrace();
                generateMockDataAndSave();
            }
        }).exceptionally(throwable -> {
            System.err.println("Error API en proceso automático: " + throwable.getMessage());
            generateMockDataAndSave();
            return null;
        });
    }

    /**
     * Procesa respuesta API SOLO para display - NO guarda en BD
     */
    private void processApiResponseForDisplay(String jsonResponse, String currency) throws org.json.JSONException {
        System.out.println("DEBUG: Processing response FOR DISPLAY ONLY: " +
                jsonResponse.substring(0, Math.min(200, jsonResponse.length())));

        // Crear mapa temporal para datos de display
        Map<String, CryptoData> displayData = new ConcurrentHashMap<>();

        JSONArray jsonArray = new JSONArray(jsonResponse);
        System.out.println("DEBUG: Found " + jsonArray.length() + " coins for display");

        for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject obj = jsonArray.getJSONObject(i);
            String code = obj.getString("code");

            if (!obj.has("rate") || obj.isNull("rate")) {
                if ("HYPE".equals(code)) {
                    String name = "Hyperliquid";
                    double mockPriceUSD = 36.45;
                    double convertedPrice = convertirMonedaParaHype(mockPriceUSD, currency);
                    double mockChange = Math.random() * 0.1 - 0.05;

                    CryptoData data = new CryptoData(code, name, convertedPrice, currency, mockChange);
                    displayData.put(code, data);
                }
                continue;
            }

            double price = obj.optDouble("rate", 0.0);
            double changePercent = 0.0;
            if (obj.has("delta") && !obj.isNull("delta")) {
                JSONObject delta = obj.getJSONObject("delta");
                if (delta.has("day") && !delta.isNull("day")) {
                    changePercent = delta.getDouble("day") - 1.0;
                }
            }

            String name = switch (code) {
                case "BTC" -> "Bitcoin";
                case "ETH" -> "Ethereum";
                case "XRP" -> "XRP";
                case "SOL" -> "Solana";
                case "TRX" -> "TRON";
                case "DOGE" -> "Dogecoin";
                case "ADA" -> "Cardano";
                case "BCH" -> "Bitcoin Cash";
                case "LINK" -> "Chainlink";
                case "______HYPE" -> "Hyperliquid";
                case "Hyperliquid-______HYPE" -> "Hyperliquid";
                default -> code;
            };

            CryptoData data = new CryptoData(code, name, price, currency, changePercent);
            displayData.put(code, data);
        }

        // Actualizar datos de display temporalmente
        this.latestPrices.putAll(displayData);
        System.out.println("DEBUG: Display data updated with " + displayData.size() + " coins");
    }

    /**
     * Procesa respuesta API Y guarda en BD - Para proceso automático
     */
    private void processApiResponseAndSave(String jsonResponse, String currency) throws org.json.JSONException {
        System.out.println("DEBUG: Processing response AND SAVING TO DB: " +
                jsonResponse.substring(0, Math.min(200, jsonResponse.length())));

        JSONArray jsonArray = new JSONArray(jsonResponse);
        System.out.println("DEBUG: Found " + jsonArray.length() + " coins for saving");

        for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject obj = jsonArray.getJSONObject(i);
            String code = obj.getString("code");

            if (!obj.has("rate") || obj.isNull("rate")) {
                if ("HYPE".equals(code)) {
                    String name = "Hyperliquid";
                    double mockPriceUSD = 36.45;
                    double mockChange = Math.random() * 0.1 - 0.05;

                    CryptoData data = new CryptoData(code, name, mockPriceUSD, "USD", mockChange);
                    latestPrices.put(code, data);

                    historicalData.computeIfAbsent(code, k -> new ArrayList<>()).add(data.clone());
                    List<CryptoData> history = historicalData.get(code);
                    if (history.size() > 1440)
                        history.remove(0);

                    insertCryptoDataIntoDB(data);
                }
                continue;
            }

            double price = obj.optDouble("rate", 0.0);
            double changePercent = 0.0;
            if (obj.has("delta") && !obj.isNull("delta")) {
                JSONObject delta = obj.getJSONObject("delta");
                if (delta.has("day") && !delta.isNull("day")) {
                    changePercent = delta.getDouble("day") - 1.0;
                }
            }

            long volume = obj.optLong("volume", 0);
            long cap = obj.optLong("cap", 0);
            long liquidity = obj.optLong("liquidity", 0);

            String name = switch (code) {
                case "BTC" -> "Bitcoin";
                case "ETH" -> "Ethereum";
                case "XRP" -> "XRP";
                case "SOL" -> "Solana";
                case "TRX" -> "TRON";
                case "DOGE" -> "Dogecoin";
                case "ADA" -> "Cardano";
                case "BCH" -> "Bitcoin Cash";
                case "LINK" -> "Chainlink";
                case "______HYPE" -> "Hyperliquid";
                case "Hyperliquid-______HYPE" -> "Hyperliquid";
                default -> code;
            };

            CryptoData data = new CryptoData(code, name, price, currency, changePercent);
            data.volume = volume;
            data.marketCap = cap;
            data.liquidity = liquidity;

            latestPrices.put(code, data);

            historicalData.computeIfAbsent(code, k -> new ArrayList<>()).add(data.clone());
            List<CryptoData> history = historicalData.get(code);
            if (history.size() > 1440)
                history.remove(0);

            insertCryptoDataIntoDB(data);
        }

        System.out.println("DEBUG: Saved " + latestPrices.size() + " coins to database");
    }

    /**
     * Genera datos mock SOLO para display
     */
    private void generateMockDataForDisplay(String currency) {
        double hypePrice = convertirMonedaParaHype(36.45, currency);

        CryptoData[] mockData = {
                new CryptoData("BTC", "Bitcoin", convertCurrency(67890.50, currency), currency, 0.025),
                new CryptoData("ETH", "Ethereum", convertCurrency(3456.78, currency), currency, -0.015),
                new CryptoData("XRP", "XRP", convertCurrency(0.52, currency), currency, 0.045),
                new CryptoData("SOL", "Solana", convertCurrency(198.34, currency), currency, 0.032),
                new CryptoData("TRX", "TRON", convertCurrency(0.089, currency), currency, 0.018),
                new CryptoData("DOGE", "Dogecoin", convertCurrency(0.142, currency), currency, 0.067),
                new CryptoData("ADA", "Cardano", convertCurrency(0.456, currency), currency, -0.008),
                new CryptoData("______HYPE", "Hyperliquid", hypePrice, currency, 0.156),
                new CryptoData("BCH", "Bitcoin Cash", convertCurrency(445.67, currency), currency, -0.023),
                new CryptoData("LINK", "Chainlink", convertCurrency(23.78, currency), currency, 0.041)
        };

        System.out.println("DEBUG: Generating mock data for DISPLAY in currency: " + currency);

        for (CryptoData crypto : mockData) {
            crypto.addRandomVariation();
            latestPrices.put(crypto.code, crypto);
        }
    }

    /**
     * Genera datos mock Y los guarda en BD (para proceso automático)
     */
    private void generateMockDataAndSave() {
        CryptoData[] mockData = {
                new CryptoData("BTC", "Bitcoin", 67890.50, "USD", 0.025),
                new CryptoData("ETH", "Ethereum", 3456.78, "USD", -0.015),
                new CryptoData("XRP", "XRP", 0.52, "USD", 0.045),
                new CryptoData("SOL", "Solana", 198.34, "USD", 0.032),
                new CryptoData("TRX", "TRON", 0.089, "USD", 0.018),
                new CryptoData("DOGE", "Dogecoin", 0.142, "USD", 0.067),
                new CryptoData("ADA", "Cardano", 0.456, "USD", -0.008),
                new CryptoData("______HYPE", "Hyperliquid", 36.45, "USD", 0.156),
                new CryptoData("BCH", "Bitcoin Cash", 445.67, "USD", -0.023),
                new CryptoData("LINK", "Chainlink", 23.78, "USD", 0.041)
        };

        System.out.println("DEBUG: Generating and SAVING mock data to database");

        for (CryptoData crypto : mockData) {
            crypto.addRandomVariation();
            latestPrices.put(crypto.code, crypto);

            historicalData.computeIfAbsent(crypto.code, k -> new ArrayList<>()).add(crypto.clone());
            List<CryptoData> history = historicalData.get(crypto.code);
            if (history.size() > 1440)
                history.remove(0);

            insertCryptoDataIntoDB(crypto);
        }
    }

    /**
     * Filtro para datos de display
     */
    private String filterJsonForDisplay(String sort, String order, int limit, int offset) {
        Comparator<CryptoData> comparator = getComparator(sort);
        if ("descending".equalsIgnoreCase(order)) {
            comparator = comparator.reversed();
        }

        return latestPrices.values().stream()
                .sorted(comparator)
                .skip(offset)
                .limit(limit)
                .map(CryptoData::toJson)
                .reduce((a, b) -> a + "," + b)
                .map(json -> "[" + json + "]")
                .orElse("[]");
    }

    /**
     * Conversión de moneda genérica
     */
    private double convertCurrency(double priceUSD, String currency) {
        if ("USD".equalsIgnoreCase(currency)) {
            return priceUSD;
        }

        switch (currency.toUpperCase()) {
            case "EUR":
                return priceUSD * 0.93;
            case "GBP":
                return priceUSD * 0.79;
            case "MXN":
                return priceUSD * 18.25;
            default:
                return priceUSD;
        }
    }

    // ========= MÉTODOS ORIGINALES (SIN CAMBIOS) =========

    public CompletableFuture<String> collectAndFilterPrices(String requestBody) {
        JSONObject request = new JSONObject(requestBody);
        String currency = request.optString("currency", "USD");
        String sort = request.optString("sort", "code");
        String order = request.optString("order", "asc");
        int limit = request.optInt("limit", 10);
        int offset = request.optInt("offset", 0);

        CompletableFuture<String> future = new CompletableFuture<>();

        if (API_KEY == null || API_KEY.isEmpty() || "TU_API_KEY_AQUI".equals(API_KEY)) {
            System.err.println("API_KEY no configurada. Usando datos de muestra.");
            this.currentCurrency = currency; // Guardar moneda para datos mock
            generateMockData();
            future.complete(filterJson(sort, order, limit, offset));
            return future;
        }

        if (this.peticionesRestantes < MIN_API_PETICIONES) {
            System.out.println(
                    "ADVERTENCIA: Créditos bajos (" + this.peticionesRestantes + "). Buscando una nueva API key...");
            asegurarCreditosSuficientes().thenAccept(v -> {
                System.out.println("API key válida encontrada. Procediendo con la petición.");
            }).exceptionally(ex -> {
                System.err.println("Error al asegurar créditos suficientes: " + ex.getMessage());
                this.currentCurrency = currency;
                generateMockData();
                return null;
            });
        }

        String requestJson = buildLiveCoinWatchRequest(currency, sort, order, offset);
        webClient.sendPostRequest(LIVE_COIN_WATCH_API, requestJson, getHeaders())
                .thenAccept(response -> {
                    try {
                        processApiResponse(response, currency);
                        String filtered = filterJson(sort, order, limit, offset);
                        future.complete(filtered);
                    } catch (JSONException e) {
                        System.err.println("Error procesando JSON: " + e.getMessage());
                        this.currentCurrency = currency;
                        generateMockData();
                        future.complete(filterJson(sort, order, limit, offset));
                    }
                    this.peticionesRestantes--; // Reducir créditos restantes después de una petición exitosa
                    System.out.println("Créditos restantes después de la petición: " + this.peticionesRestantes);

                })
                .exceptionally(e -> {
                    System.err.println("Error al llamar a API: " + e.getMessage());
                    this.currentCurrency = currency;
                    generateMockData();
                    future.complete(filterJson(sort, order, limit, offset));
                    return null;
                });

        return future;
    }

    private String filterJson(String sort, String order, int limit, int offset) {
        Comparator<CryptoData> comparator = getComparator(sort);
        if ("descending".equalsIgnoreCase(order)) {
            comparator = comparator.reversed();
        }

        return latestPrices.values().stream()
                .sorted(comparator)
                .skip(offset)
                .limit(limit)
                .map(CryptoData::toJson)
                .reduce((a, b) -> a + "," + b)
                .map(json -> "[" + json + "]")
                .orElse("[]");
    }

    public void collectLatestPrices(String currency, String sort, String order, int offset) {
        if (API_KEY == null || API_KEY.isEmpty() || "TU_API_KEY_AQUI".equals(API_KEY)) {
            System.err.println("Warning: LCW_API_KEY no configurada, usando datos de muestra");
            this.currentCurrency = currency;
            generateMockData();
            return;
        }

        if (this.peticionesRestantes < MIN_API_PETICIONES) {
            System.out.println(
                    "ADVERTENCIA: Créditos bajos (" + this.peticionesRestantes + "). Buscando una nueva API key...");
            asegurarCreditosSuficientes().thenAccept(v -> {
                System.out.println("API key válida encontrada. Procediendo con la petición.");
            }).exceptionally(ex -> {
                System.err.println("Error al asegurar créditos suficientes: " + ex.getMessage());
                return null;
            });
        }

        String requestBody = buildLiveCoinWatchRequest(currency, sort, order, offset);
        System.out.println("DEBUG: Request body: " + requestBody); // DEBUG

        CompletableFuture<String> future = webClient.sendPostRequest(LIVE_COIN_WATCH_API, requestBody, getHeaders());

        future.thenAccept(response -> {
            try {
                System.out.println("DEBUG: API Response: " + response); // DEBUG
                processApiResponse(response, currency);
                System.out.println("Datos actualizados desde Live Coin Watch");
            } catch (Exception e) {
                System.err.println("Error procesando respuesta: " + e.getMessage());
                e.printStackTrace(); // DEBUG: mostrar stack trace completo
                this.currentCurrency = currency;
                generateMockData();
            }
            this.peticionesRestantes--; // Reducir créditos restantes después de una petición exitosa
            System.out.println("Créditos restantes después de la petición: " + this.peticionesRestantes);
        }).exceptionally(throwable -> {
            System.err.println("Error API Live Coin Watch: " + throwable.getMessage());
            throwable.printStackTrace(); // DEBUG: mostrar stack trace completo
            this.currentCurrency = currency;
            generateMockData();
            return null;
        });
    }

    private String buildLiveCoinWatchRequest(String currency, String sort, String order, int offset) {
        this.currentCurrency = currency; // Guardar la moneda para usar en los datos mock

        StringBuilder json = new StringBuilder();
        json.append("{");
        json.append("\"codes\": [");
        for (int i = 0; i < TARGET_CRYPTOS.length; i++) {
            json.append("\"").append(TARGET_CRYPTOS[i]).append("\"");
            if (i < TARGET_CRYPTOS.length - 1)
                json.append(",");
        }
        json.append("],");
        json.append("\"currency\": \"").append(currency.toUpperCase()).append("\",");
        json.append("\"sort\": \"").append(sort).append("\",");
        json.append("\"order\": \"").append(order).append("\",");
        json.append("\"offset\": ").append(offset).append(",");
        json.append("\"limit\": 10,");
        json.append("\"meta\": false");
        json.append("}");
        return json.toString();
    }

    private Map<String, String> getHeaders() {
        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("x-api-key", API_KEY);
        return headers;
    }

    // Método para convertir moneda solo para HYPE
    private double convertirMonedaParaHype(double precioUSD, String currency) {
        if ("USD".equalsIgnoreCase(currency)) {
            return precioUSD;
        }

        // Tasas de cambio actuales (junio 2025)
        switch (currency.toUpperCase()) {
            case "EUR":
                return precioUSD * 0.93; // 1 USD = 0.93 EUR
            case "GBP":
                return precioUSD * 0.79; // 1 USD = 0.79 GBP
            case "MXN":
                return precioUSD * 18.25; // 1 USD = 18.25 MXN
            default:
                return precioUSD; // Si no reconoce la moneda, devolver USD
        }
    }

    private void processApiResponse(String jsonResponse, String currency) throws org.json.JSONException {
        System.out.println(
                "DEBUG: Processing response: " + jsonResponse.substring(0, Math.min(200, jsonResponse.length()))); // DEBUG

        JSONArray jsonArray = new JSONArray(jsonResponse);
        System.out.println("DEBUG: Found " + jsonArray.length() + " coins in response"); // DEBUG

        for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject obj = jsonArray.getJSONObject(i);
            String code = obj.getString("code");
            System.out.println("DEBUG: Processing coin: " + code); // DEBUG

            if (!obj.has("rate") || obj.isNull("rate")) {
                System.out.println("DEBUG: Skipping " + code + " - no rate data"); // DEBUG
                System.out.println("DEBUG: Available fields for " + code + ": " + obj.keySet()); // DEBUG

                // Para HYPE, usar precio mock con conversión de moneda
                if ("HYPE".equals(code)) {
                    System.out.println("DEBUG: Using mock data for HYPE since no real data available");
                    String name = "Hyperliquid";
                    double mockPriceUSD = 36.45; // Precio base en USD

                    // APLICAR CONVERSIÓN DE MONEDA SOLO PARA HYPE
                    double convertedPrice = convertirMonedaParaHype(mockPriceUSD, this.currentCurrency);
                    double mockChange = Math.random() * 0.1 - 0.05; // Cambio aleatorio ±5%

                    System.out.println("DEBUG: HYPE price converted from " + mockPriceUSD + " USD to " +
                            convertedPrice + " " + this.currentCurrency);

                    CryptoData data = new CryptoData(code, name, convertedPrice, currency, mockChange);
                    latestPrices.put(code, data);
                    historicalData.computeIfAbsent(code, k -> new ArrayList<>()).add(data.clone());
                    List<CryptoData> history = historicalData.get(code);
                    if (history.size() > 1440)
                        history.remove(0);

                    System.out.println("DEBUG: Added mock data for " + code + " - Price: " + convertedPrice + " "
                            + this.currentCurrency);
                }
                continue;
            }
            double price = obj.optDouble("rate", 0.0);

            double changePercent = 0.0;
            if (obj.has("delta") && !obj.isNull("delta")) {
                JSONObject delta = obj.getJSONObject("delta");
                if (delta.has("day") && !delta.isNull("day")) {
                    changePercent = delta.getDouble("day") - 1.0;
                }
            }
            long volume = obj.optLong("volume", 0);
            long cap = obj.optLong("cap", 0);
            long liquidity = obj.optLong("liquidity", 0);

            // CAMBIO 3: Actualizar el switch para manejar "HYPE" correctamente
            String name = switch (code) {
                case "BTC" -> "Bitcoin";
                case "ETH" -> "Ethereum";
                case "XRP" -> "XRP";
                case "SOL" -> "Solana";
                case "TRX" -> "TRON";
                case "DOGE" -> "Dogecoin";
                case "ADA" -> "Cardano";
                case "BCH" -> "Bitcoin Cash";
                case "LINK" -> "Chainlink";
                case "______HYPE" -> "Hyperliquid"; // Cambiar aquí también
                case "Hyperliquid-______HYPE" -> "Hyperliquid"; // Mantener ambos por compatibilidad
                default -> code;
            };

            System.out.println("DEBUG: Added " + code + " (" + name + ") - Price: " + price); // DEBUG

            CryptoData data = new CryptoData(code, name, price, currency, changePercent);
            data.volume = volume;
            data.marketCap = cap;
            data.liquidity = liquidity;

            latestPrices.put(code, data);

            historicalData.computeIfAbsent(code, k -> new ArrayList<>()).add(data.clone());
            List<CryptoData> history = historicalData.get(code);
            if (history.size() > 1440)
                history.remove(0);

            insertCryptoDataIntoDB(data);
        }

        System.out.println("DEBUG: Total coins stored: " + latestPrices.size()); // DEBUG
        System.out.println("DEBUG: Stored coin codes: " + latestPrices.keySet()); // DEBUG
    }

    private void generateMockData() {
        // Preparar precio de HYPE con conversión
        double hypePrice = convertirMonedaParaHype(36.45, this.currentCurrency);

        CryptoData[] mockData = {
                new CryptoData("BTC", "Bitcoin", 67890.50, this.currentCurrency, 0.025),
                new CryptoData("ETH", "Ethereum", 3456.78, this.currentCurrency, -0.015),
                new CryptoData("XRP", "XRP", 0.52, this.currentCurrency, 0.045),
                new CryptoData("SOL", "Solana", 198.34, this.currentCurrency, 0.032),
                new CryptoData("TRX", "TRON", 0.089, this.currentCurrency, 0.018),
                new CryptoData("DOGE", "Dogecoin", 0.142, this.currentCurrency, 0.067),
                new CryptoData("ADA", "Cardano", 0.456, this.currentCurrency, -0.008),
                new CryptoData("______HYPE", "Hyperliquid", hypePrice, this.currentCurrency, 0.156), // Con conversión
                                                                                                     // aplicada
                new CryptoData("BCH", "Bitcoin Cash", 445.67, this.currentCurrency, -0.023),
                new CryptoData("LINK", "Chainlink", 23.78, this.currentCurrency, 0.041)
        };

        System.out.println("DEBUG: Generating mock data for currency: " + this.currentCurrency);
        System.out.println("DEBUG: HYPE mock price: " + hypePrice + " " + this.currentCurrency);

        for (CryptoData crypto : mockData) {
            crypto.addRandomVariation();
            latestPrices.put(crypto.code, crypto);
            historicalData.computeIfAbsent(crypto.code, k -> new ArrayList<>()).add(crypto.clone());
            List<CryptoData> history = historicalData.get(crypto.code);
            if (history.size() > 1440)
                history.remove(0);
        }
    }

    public String getLatestPricesJson() {
        StringBuilder json = new StringBuilder();
        json.append("[");
        int index = 0;
        for (CryptoData crypto : latestPrices.values()) {
            if (index > 0)
                json.append(",");
            json.append(crypto.toJson());
            index++;
        }
        json.append("]");
        return json.toString();
    }

    public String getFilteredPricesJson(String requestBody) {
        JSONObject request = new JSONObject(requestBody);
        String sort = request.optString("sort", "code");
        String order = request.optString("order", "asc");
        int limit = request.optInt("limit", 11);
        int offset = request.optInt("offset", 0);

        return latestPrices.values().stream()
                .sorted("descending".equalsIgnoreCase(order) ? getComparator(sort).reversed() : getComparator(sort))
                .skip(offset)
                .limit(limit)
                .map(CryptoData::toJson)
                .reduce((a, b) -> a + "," + b)
                .map(json -> "[" + json + "]")
                .orElse("[]");
    }

    private Comparator<CryptoData> getComparator(String key) {
        return switch (key) {
            case "price" -> Comparator.comparingDouble(c -> c.price);
            case "rate" -> Comparator.comparingDouble(c -> c.changePercent);
            case "name" -> Comparator.comparing(c -> c.name);
            default -> Comparator.comparing(c -> c.code);
        };
    }

    // Método para obtener datos de una sola moneda con información detallada
    public void getSingleCoinInfo(String coinCode) {
        if (API_KEY == null || API_KEY.isEmpty()) {
            System.err.println("API Key no configurada");
            return;
        }

        if (this.peticionesRestantes < MIN_API_PETICIONES) {
            System.out.println(
                    "ADVERTENCIA: Créditos bajos (" + this.peticionesRestantes + "). Buscando una nueva API key...");
            asegurarCreditosSuficientes().thenAccept(v -> {
                System.out.println("API key válida encontrada. Procediendo con la petición.");
            }).exceptionally(ex -> {
                System.err.println("Error al asegurar créditos suficientes: " + ex.getMessage());
                return null;
            });
        }

        String requestJson = "{\"currency\":\"USD\",\"code\":\"" + coinCode + "\",\"meta\":false}";

        webClient.sendPostRequest(SINGLE_COIN_API, requestJson, getHeaders())
                .thenAccept(response -> {
                    try {
                        JSONObject obj = new JSONObject(response);
                        if (obj.has("error")) {
                            System.err.println("API Error: " + obj.getJSONObject("error").getString("description"));
                            return;
                        }

                        double price = obj.optDouble("rate", 0.0);
                        double changePercent = 0.0;
                        if (obj.has("delta") && !obj.isNull("delta")) {
                            JSONObject delta = obj.getJSONObject("delta");
                            if (delta.has("day") && !delta.isNull("day")) {
                                changePercent = delta.getDouble("day") - 1.0;
                            }
                        }

                        long volume = obj.optLong("volume", 0);
                        long cap = obj.optLong("cap", 0);
                        long liquidity = obj.optLong("liquidity", 0);

                        String name = obj.optString("name", coinCode);
                        CryptoData data = new CryptoData(coinCode, name, price, "USD", changePercent);
                        data.volume = volume;
                        data.marketCap = cap;
                        data.liquidity = liquidity;

                        latestPrices.put(coinCode, data);
                        historicalData.computeIfAbsent(coinCode, k -> new ArrayList<>()).add(data.clone());
                        List<CryptoData> history = historicalData.get(coinCode);
                        if (history.size() > 1440)
                            history.remove(0);

                        insertCryptoDataIntoDB(data);
                    } catch (Exception e) {
                        System.err.println("Error procesando respuesta de /coins/single: " + e.getMessage());
                    }
                    this.peticionesRestantes--; // Reducir créditos restantes después de una petición exitosa
                    System.out.println("Créditos restantes después de la petición: " + this.peticionesRestantes);
                })
                .exceptionally(e -> {
                    System.err.println("Error al obtener info de moneda: " + e.getMessage());
                    return null;
                });
    }

    // Método adicional para probar qué código funciona para Hyperliquid
    public void testHyperliquidCodes() {
        if (API_KEY == null || API_KEY.isEmpty() || "TU_API_KEY_AQUI".equals(API_KEY)) {
            System.err.println("API Key no configurada para test");
            return;
        }

        if (this.peticionesRestantes < MIN_API_PETICIONES) {
            System.out.println(
                    "ADVERTENCIA: Créditos bajos (" + this.peticionesRestantes + "). Buscando una nueva API key...");
            asegurarCreditosSuficientes().thenAccept(v -> {
                System.out.println("API key válida encontrada. Procediendo con la petición.");
            }).exceptionally(ex -> {
                System.err.println("Error al asegurar créditos suficientes: " + ex.getMessage());
                return null;
            });
        }

        // Probar diferentes códigos para Hyperliquid
        String[] testCodes = { "HYPE", "Hyperliquid-______HYPE", "HYPERLIQUID", "HyperliquidHYPE" };

        for (String testCode : testCodes) {
            System.out.println("\n=== PROBANDO CÓDIGO: " + testCode + " ===");
            String requestJson = "{\"codes\":[\"" + testCode
                    + "\"],\"currency\":\"USD\",\"sort\":\"rank\",\"order\":\"ascending\",\"offset\":0,\"limit\":1,\"meta\":false}";
            System.out.println("Request: " + requestJson);

            webClient.sendPostRequest(LIVE_COIN_WATCH_API, requestJson, getHeaders())
                    .thenAccept(response -> {
                        System.out.println("Response para " + testCode + ": " + response);
                        this.peticionesRestantes--; // Reducir créditos restantes después de una petición exitosa
                        System.out.println("Créditos restantes después de la petición: " + this.peticionesRestantes);
                    })
                    .exceptionally(e -> {
                        System.err.println("Error con " + testCode + ": " + e.getMessage());
                        return null;
                    });
        }
    }

    private void insertCryptoDataIntoDB(CryptoData data) {
        String sql = "INSERT INTO historial_precios (cripto_codigo, fecha_hora, tasa_cambio, moneda, volumen, capitalizacion_mercado, liquidez, porcentaje_cambio_24h) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = MySQLConnector.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            if (conn == null) {
                System.err.println("No se pudo obtener la conexión a la BD.");
                return;
            }

            pstmt.setString(1, data.code);
            pstmt.setTimestamp(2, Timestamp.valueOf(data.timestamp));
            pstmt.setBigDecimal(3, BigDecimal.valueOf(data.price));
            pstmt.setString(4, data.currency);
            pstmt.setLong(5, data.volume);
            pstmt.setLong(6, data.marketCap);
            pstmt.setLong(7, data.liquidity);
            pstmt.setBigDecimal(8, BigDecimal.valueOf(data.changePercent));

            pstmt.executeUpdate();

        } catch (Exception e) {
            System.err.println("Error al insertar registro para " + data.code + ": " + e.getMessage());
            e.printStackTrace();
        }
    }

    public String getLatestPricesFromDB() {
        String sql = "SELECT hp.* FROM historial_precios hp INNER JOIN (SELECT cripto_codigo, MAX(fecha_hora) AS max_fecha FROM historial_precios GROUP BY cripto_codigo) latest ON hp.cripto_codigo = latest.cripto_codigo AND hp.fecha_hora = latest.max_fecha";

        List<CryptoData> latest = new ArrayList<>();

        try (Connection conn = MySQLConnector.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql);
                ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                CryptoData data = new CryptoData(
                        rs.getString("cripto_codigo"),
                        rs.getString("cripto_codigo"), // o pon un mapa de códigos a nombres si quieres
                        rs.getBigDecimal("tasa_cambio").doubleValue(),
                        rs.getString("moneda"),
                        rs.getBigDecimal("porcentaje_cambio_24h") != null
                                ? rs.getBigDecimal("porcentaje_cambio_24h").doubleValue()
                                : 0.0);

                data.timestamp = rs.getTimestamp("fecha_hora").toLocalDateTime();
                data.volume = rs.getLong("volumen");
                data.marketCap = rs.getLong("capitalizacion_mercado");
                data.liquidity = rs.getLong("liquidez");

                latest.add(data);
            }

        } catch (Exception e) {
            System.err.println("Error al leer precios desde base de datos: " + e.getMessage());
            e.printStackTrace();
        }

        return latest.stream()
                .map(CryptoData::toJson)
                .reduce((a, b) -> a + "," + b)
                .map(json -> "[" + json + "]")
                .orElse("[]");
    }

    public List<CryptoData> getHistoricalData(String cryptoCode, int hours) {
        List<CryptoData> fullHistory = historicalData.get(cryptoCode);
        if (fullHistory == null)
            return new ArrayList<>();
        int pointsNeeded = hours * 60;
        int startIndex = Math.max(0, fullHistory.size() - pointsNeeded);
        return fullHistory.subList(startIndex, fullHistory.size());
    }

    public static class CryptoData implements Cloneable {
        public String code;
        public String name;
        public double price;
        public double changePercent;
        public LocalDateTime timestamp;
        public String currency; // <-- CAMPO AÑADIDO
        public long volume;
        public long marketCap;
        public long liquidity;

        public CryptoData(String code, String name, double price, String currency, double changePercent) {
            this.code = code;
            this.name = name;
            this.price = price;
            this.currency = currency;
            this.changePercent = changePercent;
            ZonedDateTime nowMexico = ZonedDateTime.now(ZoneId.of("America/Mexico_City"));
            this.timestamp = nowMexico.toLocalDateTime();
            this.volume = 0;
            this.marketCap = 0;
            this.liquidity = 0;
        }

        public void addRandomVariation() {
            double variation = (Math.random() - 0.5) * 0.01;
            this.price *= (1 + variation);
            this.changePercent = variation;
            this.timestamp = LocalDateTime.now();
        }

        public String toJson() {
            return String.format(
                    "{\"code\":\"%s\",\"name\":\"%s\",\"price\":%.2f,\"currency\":\"%s\",\"rate\":%.4f,\"timestamp\":\"%s\"}",
                    code, name, price, currency, changePercent, timestamp.toString());
        }

        @Override
        public CryptoData clone() {
            CryptoData clone = new CryptoData(code, name, price, currency, changePercent);
            clone.timestamp = this.timestamp;
            clone.volume = this.volume;
            clone.marketCap = this.marketCap;
            clone.liquidity = this.liquidity;
            return clone;
        }
    }
}