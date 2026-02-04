import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.*;
import java.util.List;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.HashMap;
import java.util.HashSet;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.Font;
import java.awt.BasicStroke;
import java.net.URL;
import java.time.*;
import java.util.ArrayList;
import javax.net.ssl.HttpsURLConnection;
import java.sql.*;

public class GraficasServer {

    private static final int PORT = 8081;
    private static final String OUTPUT_FOLDER = "graficas/";

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/graficas/regresion", new RegresionHandler());
        server.createContext("/graficas/comparacion", new ComparacionHandler());
        server.setExecutor(null);
        System.out.println("Servidor de gráficas iniciado en http://localhost:" + PORT);
        server.start();
    }

    // Colores para diferentes criptomonedas
    private static final Color[] CRYPTO_COLORS = {
            new Color(255, 193, 7), // Bitcoin - Dorado
            new Color(98, 126, 234), // Ethereum - Azul
            new Color(35, 209, 96), // XRP - Verde
            new Color(220, 53, 69), // Solana - Rojo
            new Color(255, 0, 128), // TRON - Magenta
            new Color(255, 165, 0), // Dogecoin - Naranja
            new Color(13, 110, 253), // Cardano - Azul oscuro
            new Color(138, 43, 226), // Hyperliquid - Violeta
            new Color(34, 139, 34), // Bitcoin Cash - Verde oscuro
            new Color(0, 150, 136) // Chainlink - Azul claro
    };

    // Método auxiliar para convertir hora 24h a formato am/pm
    private static String formatHourAmPm(int hour) {
        if (hour == 0) return "12am";
        if (hour < 12) return hour + "am";
        if (hour == 12) return "12pm";
        return (hour - 12) + "pm";
    }

    // Método auxiliar para generar todas las horas en el rango solicitado
    private static List<Integer> generateFullHourRange(int startHour, int endHour) {
        List<Integer> fullRange = new ArrayList<>();
        
        if (endHour < startHour) {
            // Cruce de medianoche (ej: 22:00 a 6:00)
            for (int h = startHour; h < 24; h++) {
                fullRange.add(h);
            }
            for (int h = 0; h <= endHour; h++) {
                fullRange.add(h);
            }
        } else {
            // Rango normal (ej: 8:00 a 18:00)
            for (int h = startHour; h <= endHour; h++) {
                fullRange.add(h);
            }
        }
        
        return fullRange;
    }

    static class ComparacionHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            String query = exchange.getRequestURI().getQuery();
            if (query == null || !query.contains("coins=")) {
                sendError(exchange, 400, "Falta el parámetro 'coins'");
                return;
            }

            // Parsear query params
            String[] parts = query.split("&");
            String[] coins = null;
            int hours = 24;

            for (String p : parts) {
                if (p.startsWith("coins=")) {
                    coins = p.substring("coins=".length()).split(",");
                } else if (p.startsWith("hours=")) {
                    try {
                        hours = Integer.parseInt(p.substring("hours=".length()));
                    } catch (NumberFormatException ignored) {}
                }
            }

            if (coins == null || coins.length == 0) {
                sendError(exchange, 400, "Debe proporcionar al menos una criptomoneda");
                return;
            }

            // Limpiar nombres de coins
            for (int i = 0; i < coins.length; i++) {
                coins[i] = coins[i].trim().toUpperCase();
            }

            ZoneId zone = ZoneId.of("America/Mexico_City");
            ZonedDateTime now = ZonedDateTime.now(zone);
            ZonedDateTime startDT = now.minusHours(hours);

            // Crear la carpeta si no existe
            File folder = new File(OUTPUT_FOLDER);
            if (!folder.exists()) {
                folder.mkdirs();
            }

            String filename = "comparacion_" + String.join("_", coins) + "_" + hours + "h.png";
            File output = new File(OUTPUT_FOLDER + filename);
            if (output.exists()) {
                output.delete();
                System.out.println("Archivo anterior eliminado: " + filename);
            }

            Map<String, List<PrecioConTiempo>> datosMonedas = new HashMap<>();
            // Obtener datos para todas las monedas
            try (Connection conn = MySQLConnector.getConnection()) {
                for (String coin : coins) {
                    List<PrecioConTiempo> precios = new ArrayList<>();
                    String sql = "SELECT tasa_cambio, fecha_hora FROM historial_precios WHERE cripto_codigo = ? AND fecha_hora >= ? ORDER BY fecha_hora";
                    PreparedStatement stmt = conn.prepareStatement(sql);
                    stmt.setString(1, coin);
                    stmt.setTimestamp(2, Timestamp.valueOf(startDT.toLocalDateTime()));
                    ResultSet rs = stmt.executeQuery();
                    while (rs.next()) {
                        Timestamp ts = rs.getTimestamp("fecha_hora");
                        double precio = rs.getBigDecimal("tasa_cambio").doubleValue();
                        precios.add(new PrecioConTiempo(ts.getTime(), precio));
                    }
                    if (!precios.isEmpty()) {
                        datosMonedas.put(coin, precios);
                    }
                }
            } catch (SQLException e) {
                sendError(exchange, 500, "Error en la base de datos: " + e.getMessage());
                return;
            }

            if (datosMonedas.isEmpty()) {
                sendError(exchange, 400, "No hay datos disponibles para las criptomonedas seleccionadas");
                return;
            }

            BufferedImage image = generarGraficaComparacion(datosMonedas, hours);
            ImageIO.write(image, "png", output);
            System.out.println("Gráfica de comparación guardada: " + output.getAbsolutePath());

            byte[] bytes = Files.readAllBytes(output.toPath());
            exchange.getResponseHeaders().set("Content-Type", "image/png");
            exchange.sendResponseHeaders(200, bytes.length);
            OutputStream os = exchange.getResponseBody();
            os.write(bytes);
            os.close();
        }

        private void sendError(HttpExchange exchange, int code, String message) throws IOException {
            String json = "{\"error\":\"" + message + "\"}";
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(code, json.length());
            OutputStream os = exchange.getResponseBody();
            os.write(json.getBytes());
            os.close();
        }

        private BufferedImage generarGraficaComparacion(Map<String, List<PrecioConTiempo>> datosMonedas, int hours) {
            // Gráfico más grande para mejor visualización
            int width = 1200;
            int height = 700;
            BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();

            // Anti-aliasing para líneas suaves
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_ANTIALIAS_ON);

            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);

            // Título
            g.setColor(Color.BLACK);
            g.setFont(new Font("Arial", Font.BOLD, 18));
            String titulo = "Comparación de Precios - Últimas " + hours + " horas (" + datosMonedas.size()
                    + " criptomonedas)";
            g.drawString(titulo, 20, 30);

            // Leyenda de colores - adaptativa según número de monedas
            g.setFont(new Font("Arial", Font.PLAIN, 11));
            int legendY = 50;
            int colorIndex = 0;
            int coinsPerRow = Math.min(6, datosMonedas.size()); // Máximo 6 por fila
            int currentRow = 0;
            int coinInRow = 0;

            for (String coin : datosMonedas.keySet()) {
                Color coinColor = CRYPTO_COLORS[colorIndex % CRYPTO_COLORS.length];
                g.setColor(coinColor);

                int xPos = 20 + (coinInRow * 100);
                int yPos = legendY + (currentRow * 18);

                g.fillRect(xPos, yPos, 12, 12);
                g.setColor(Color.BLACK);
                g.drawString(coin, xPos + 18, yPos + 10);

                coinInRow++;
                if (coinInRow >= coinsPerRow) {
                    coinInRow = 0;
                    currentRow++;
                }
                colorIndex++;
            }

            // Ajustar márgenes según número de filas de leyenda
            int legendRows = (int) Math.ceil((double) datosMonedas.size() / 6);
            int topMargin = 90 + (legendRows > 1 ? (legendRows - 1) * 18 : 0);
            int leftMargin = 150, rightMargin = 50, bottomMargin = 120;

            // ========== MEJORA 1: RANGO TEMPORAL DINÁMICO BASADO EN DATOS REALES ==========
            ZoneId zone = ZoneId.of("America/Mexico_City");
            
            // Encontrar el rango temporal real de los datos (no solo las últimas X horas)
            long tiempoMasAntiguo = Long.MAX_VALUE;
            long tiempoMasReciente = Long.MIN_VALUE;
            
            for (List<PrecioConTiempo> precios : datosMonedas.values()) {
                for (PrecioConTiempo precio : precios) {
                    tiempoMasAntiguo = Math.min(tiempoMasAntiguo, precio.timestamp);
                    tiempoMasReciente = Math.max(tiempoMasReciente, precio.timestamp);
                }
            }
            
            // Si no hay datos suficientes, usar el rango solicitado como fallback
            if (tiempoMasAntiguo == Long.MAX_VALUE) {
                ZonedDateTime ahora = ZonedDateTime.now(zone);
                ZonedDateTime inicioRango = ahora.minusHours(hours);
                tiempoMasAntiguo = inicioRango.toInstant().toEpochMilli();
                tiempoMasReciente = ahora.toInstant().toEpochMilli();
            }
            
            // Añadir un pequeño margen temporal (2% del rango) para mejor visualización
            long rangoTemporal = tiempoMasReciente - tiempoMasAntiguo;
            long margenTemporal = Math.max(300000, rangoTemporal / 50); // Mínimo 5 minutos o 2% del rango
            
            long tiempoInicio = tiempoMasAntiguo - margenTemporal;
            long tiempoFin = tiempoMasReciente + margenTemporal;
            long rangoTotalOptimizado = tiempoFin - tiempoInicio;

            System.out.println("DEBUG Comparación: Rango temporal OPTIMIZADO:");
            System.out.println("  Datos más antiguos: " + new java.util.Date(tiempoMasAntiguo));
            System.out.println("  Datos más recientes: " + new java.util.Date(tiempoMasReciente));
            System.out.println("  Rango optimizado: " + new java.util.Date(tiempoInicio) + " a " + new java.util.Date(tiempoFin));
            System.out.println("  Duración real datos: " + (rangoTemporal / 3600000.0) + " horas");
            System.out.println("  Margen añadido: " + (margenTemporal / 60000.0) + " minutos");

            // NORMALIZACIÓN: Convertir todos los precios a porcentajes de cambio
            Map<String, List<PorcentajeCambio>> datosNormalizados = new HashMap<>();

            for (Map.Entry<String, List<PrecioConTiempo>> entry : datosMonedas.entrySet()) {
                String coin = entry.getKey();
                List<PrecioConTiempo> precios = entry.getValue();

                if (precios.size() < 2)
                    continue;

                // Ordenar por timestamp
                precios.sort((a, b) -> Long.compare(a.timestamp, b.timestamp));

                double precioInicial = precios.get(0).precio;
                List<PorcentajeCambio> porcentajes = new ArrayList<>();

                for (PrecioConTiempo precio : precios) {
                    double cambio = ((precio.precio - precioInicial) / precioInicial) * 100;
                    porcentajes.add(new PorcentajeCambio(precio.timestamp, cambio));
                }

                datosNormalizados.put(coin, porcentajes);
            }

            // ========== MEJORA 2: RANGO DINÁMICO MEJORADO PARA EJE Y (PORCENTAJES) ==========
            double minPorcentaje = Double.MAX_VALUE;
            double maxPorcentaje = Double.MIN_VALUE;

            // Encontrar el rango real de todos los datos
            for (List<PorcentajeCambio> porcentajes : datosNormalizados.values()) {
                for (PorcentajeCambio p : porcentajes) {
                    minPorcentaje = Math.min(minPorcentaje, p.porcentaje);
                    maxPorcentaje = Math.max(maxPorcentaje, p.porcentaje);
                }
            }
            
            // Asegurar que tenemos valores válidos
            if (minPorcentaje == Double.MAX_VALUE) {
                minPorcentaje = -1.0;
                maxPorcentaje = 1.0;
            }

            // Lógica de rango dinámico inteligente mejorada
            double rangoPorcentaje = maxPorcentaje - minPorcentaje;
            double centroRango = (maxPorcentaje + minPorcentaje) / 2;
            
            System.out.println("DEBUG Y-Axis: Rango original: " + String.format("%.3f%% a %.3f%% (rango: %.3f%%)", 
                             minPorcentaje, maxPorcentaje, rangoPorcentaje));
            
            if (rangoPorcentaje < 0.1) {
                // Datos muy estables - crear rango mínimo de 0.2% alrededor del centro
                minPorcentaje = centroRango - 0.1;
                maxPorcentaje = centroRango + 0.1;
                rangoPorcentaje = 0.2;
                System.out.println("DEBUG Y-Axis: Aplicado rango mínimo (0.2%) para datos muy estables");
            } else if (rangoPorcentaje < 1.0) {
                // Datos poco volátiles - margen del 25%
                double margen = rangoPorcentaje * 0.25;
                minPorcentaje -= margen;
                maxPorcentaje += margen;
                rangoPorcentaje = maxPorcentaje - minPorcentaje;
                System.out.println("DEBUG Y-Axis: Baja volatilidad - Margen 25%");
            } else if (rangoPorcentaje < 5.0) {
                // Volatilidad moderada - margen del 15%
                double margen = rangoPorcentaje * 0.15;
                minPorcentaje -= margen;
                maxPorcentaje += margen;
                rangoPorcentaje = maxPorcentaje - minPorcentaje;
                System.out.println("DEBUG Y-Axis: Volatilidad moderada - Margen 15%");
            } else {
                // Alta volatilidad - margen del 10%
                double margen = rangoPorcentaje * 0.10;
                minPorcentaje -= margen;
                maxPorcentaje += margen;
                rangoPorcentaje = maxPorcentaje - minPorcentaje;
                System.out.println("DEBUG Y-Axis: Alta volatilidad - Margen 10%");
            }
            
            // Asegurar que el rango siempre incluya el 0% si está cerca
            if (minPorcentaje > -0.5 && minPorcentaje < 0) {
                minPorcentaje = -0.5;
                System.out.println("DEBUG Y-Axis: Ajustado para incluir zona negativa cercana a 0");
            }
            if (maxPorcentaje < 0.5 && maxPorcentaje > 0) {
                maxPorcentaje = 0.5;
                System.out.println("DEBUG Y-Axis: Ajustado para incluir zona positiva cercana a 0");
            }
            
            // Recalcular rango final
            rangoPorcentaje = maxPorcentaje - minPorcentaje;
            
            System.out.println("DEBUG Y-Axis: Rango optimizado: " + String.format("%.3f%% a %.3f%% (rango: %.3f%%)", 
                             minPorcentaje, maxPorcentaje, rangoPorcentaje));

            // ========== ESCALAS OPTIMIZADAS ==========
            double scaleY = (height - topMargin - bottomMargin) / rangoPorcentaje;
            double scaleX = (width - leftMargin - rightMargin) / (double) rangoTotalOptimizado;
            
            System.out.println("DEBUG Scales: ScaleX=" + scaleX + " (px/ms), ScaleY=" + scaleY + " (px/%)");

            // Ejes
            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(2));
            g.drawLine(leftMargin, height - bottomMargin, width - rightMargin, height - bottomMargin); // eje x
            g.drawLine(leftMargin, topMargin, leftMargin, height - bottomMargin); // eje y

            // ========== MEJORA 3: ETIQUETAS EJE Y MEJORADAS (PORCENTAJES) ==========
            g.setFont(new Font("Arial", Font.PLAIN, 11));
            g.setColor(Color.BLACK);
            
            // Calcular número óptimo de etiquetas según el rango
            int numEtiquetasY;
            if (rangoPorcentaje < 1) {
                numEtiquetasY = 8;   // Más etiquetas para rangos pequeños
            } else if (rangoPorcentaje < 10) {
                numEtiquetasY = 10;  // Etiquetas moderadas
            } else {
                numEtiquetasY = 12;  // Más etiquetas para rangos grandes
            }
            
            for (int i = 0; i <= numEtiquetasY; i++) {
                double val = minPorcentaje + i * (rangoPorcentaje / numEtiquetasY);
                int yPos = (int) (height - bottomMargin - (val - minPorcentaje) * scaleY);
                
                // Línea de marcación
                g.setColor(Color.BLACK);
                g.drawLine(leftMargin - 8, yPos, leftMargin, yPos);
                
                // Etiqueta con precisión dinámica
                String label;
                if (rangoPorcentaje < 1) {
                    label = String.format("%+.2f%%", val);  // 2 decimales para rangos pequeños
                } else if (rangoPorcentaje < 10) {
                    label = String.format("%+.1f%%", val);  // 1 decimal para rangos moderados
                } else {
                    label = String.format("%+.0f%%", val);  // Sin decimales para rangos grandes
                }
                
                int textWidth = g.getFontMetrics().stringWidth(label);
                g.drawString(label, leftMargin - textWidth - 12, yPos + 4);
                
                // Línea de cuadrícula suave para referencia
                if (i > 0 && i < numEtiquetasY) {
                    g.setColor(new Color(240, 240, 240));
                    g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, new float[] { 2.0f }, 0.0f));
                    g.drawLine(leftMargin + 1, yPos, width - rightMargin - 1, yPos);
                }
            }

            // Línea de referencia mejorada en 0%
            g.setColor(new Color(150, 150, 150));
            g.setStroke(new BasicStroke(2, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, new float[] { 8.0f, 4.0f }, 0.0f));
            int zeroY = (int) (height - bottomMargin - (0 - minPorcentaje) * scaleY);
            if (zeroY >= topMargin && zeroY <= height - bottomMargin) {
                g.drawLine(leftMargin, zeroY, width - rightMargin, zeroY);
            }

            // ========== MEJORA 4: ETIQUETAS EJE X OPTIMIZADAS ==========
            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(1));
            g.setFont(new Font("Arial", Font.PLAIN, 10));
            
            // Calcular número óptimo de etiquetas temporales
            long duracionHoras = rangoTotalOptimizado / 3600000; // Convertir ms a horas
            int numEtiquetasX;
            
            if (duracionHoras <= 6) {
                numEtiquetasX = (int) duracionHoras + 1;     // Una por hora para rangos cortos
            } else if (duracionHoras <= 24) {
                numEtiquetasX = Math.max(6, (int) duracionHoras / 2); // Cada 2 horas aprox
            } else {
                numEtiquetasX = Math.max(8, (int) duracionHoras / 4); // Cada 4 horas aprox
            }
            
            numEtiquetasX = Math.min(numEtiquetasX, 15); // Máximo 15 etiquetas
            
            for (int i = 0; i <= numEtiquetasX; i++) {
                long timestamp = tiempoInicio + (i * rangoTotalOptimizado / numEtiquetasX);
                int xPos = (int) (leftMargin + (timestamp - tiempoInicio) * scaleX);
                
                g.setColor(Color.BLACK);
                g.drawLine(xPos, height - bottomMargin, xPos, height - bottomMargin + 8);

                // Formato de tiempo inteligente
                ZonedDateTime tiempo = Instant.ofEpochMilli(timestamp).atZone(zone);
                String timeLabel;
                
                if (duracionHoras <= 12) {
                    // Para rangos cortos, mostrar hora:minuto
                    timeLabel = String.format("%02d:%02d", tiempo.getHour(), tiempo.getMinute());
                } else {
                    // Para rangos largos, mostrar formato am/pm
                    timeLabel = formatHourAmPm(tiempo.getHour());
                }
                
                int textWidth = g.getFontMetrics().stringWidth(timeLabel);
                g.drawString(timeLabel, xPos - textWidth / 2, height - bottomMargin + 25);
                
                // Líneas de cuadrícula verticales suaves
                if (i > 0 && i < numEtiquetasX) {
                    g.setColor(new Color(240, 240, 240));
                    g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, new float[] { 2.0f }, 0.0f));
                    g.drawLine(xPos, topMargin + 1, xPos, height - bottomMargin - 1);
                }
                
                System.out.println("DEBUG X-Label: Etiqueta " + i + " -> " + timeLabel + " en X=" + xPos);
            }

            // ========== MEJORA 5: DIBUJAR LÍNEAS DE DATOS CON MEJOR VISIBILIDAD ==========
            g.setStroke(new BasicStroke(2.5f)); // Líneas ligeramente más gruesas
            colorIndex = 0;

            for (Map.Entry<String, List<PorcentajeCambio>> entry : datosNormalizados.entrySet()) {
                Color coinColor = CRYPTO_COLORS[colorIndex % CRYPTO_COLORS.length];
                g.setColor(coinColor);

                List<PorcentajeCambio> porcentajes = entry.getValue();
                if (porcentajes.size() < 2) {
                    colorIndex++;
                    continue;
                }

                String coinName = entry.getKey();
                System.out.println("DEBUG Dibujando línea para " + coinName + " con " + porcentajes.size() + " puntos");

                // Usar timestamp exacto para posicionamiento preciso en el rango optimizado
                for (int i = 0; i < porcentajes.size() - 1; i++) {
                    PorcentajeCambio p1 = porcentajes.get(i);
                    PorcentajeCambio p2 = porcentajes.get(i + 1);

                    int x1 = (int) (leftMargin + (p1.timestamp - tiempoInicio) * scaleX);
                    int y1 = (int) (height - bottomMargin - (p1.porcentaje - minPorcentaje) * scaleY);
                    int x2 = (int) (leftMargin + (p2.timestamp - tiempoInicio) * scaleX);
                    int y2 = (int) (height - bottomMargin - (p2.porcentaje - minPorcentaje) * scaleY);

                    g.drawLine(x1, y1, x2, y2);
                }

                colorIndex++;
            }

            // ========== INFORMACIÓN MEJORADA EN LA GRÁFICA ==========
            g.setColor(Color.BLACK);
            g.setFont(new Font("Arial", Font.ITALIC, 10));
            
            // Información del rango temporal
            ZonedDateTime inicioDisplay = Instant.ofEpochMilli(tiempoInicio).atZone(zone);
            ZonedDateTime finDisplay = Instant.ofEpochMilli(tiempoFin).atZone(zone);
            String rangoTexto = String.format("%02d:%02d - %02d:%02d", 
                                inicioDisplay.getHour(), inicioDisplay.getMinute(),
                                finDisplay.getHour(), finDisplay.getMinute());
            
            g.drawString("Rango optimizado: " + rangoTexto + " | Ejes dinámicos para máxima visibilidad", 20, height - 20);
            
            // Información del rango de porcentajes
            g.drawString(String.format("Rango Y: %.2f%% a %.2f%% | Datos de %d monedas", 
                        minPorcentaje, maxPorcentaje, datosNormalizados.size()), 20, height - 5);

            g.dispose();
            return img;
        }
    }

    // Clase auxiliar para almacenar precio con timestamp
    static class PrecioConTiempo {
        long timestamp;
        double precio;

        PrecioConTiempo(long timestamp, double precio) {
            this.timestamp = timestamp;
            this.precio = precio;
        }
    }

    // Clase auxiliar para porcentajes de cambio
    static class PorcentajeCambio {
        long timestamp;
        double porcentaje;

        PorcentajeCambio(long timestamp, double porcentaje) {
            this.timestamp = timestamp;
            this.porcentaje = porcentaje;
        }
    }

    static class RegresionHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1); // Method Not Allowed
                return;
            }

            String query = exchange.getRequestURI().getQuery();
            if (query == null || !query.contains("coin=")) {
                sendError(exchange, 400, "Falta el parámetro 'coin'");
                return;
            }

            Map<String, String> params = new HashMap<>();
            for (String param : query.split("&")) {
                String[] parts = param.split("=");
                if (parts.length == 2) {
                    params.put(parts[0], parts[1]);
                }
            }

            // Parsear query params
            String coin = null;
            String startStr = null;
            String endStr = null;
            for (String param : query.split("&")) {
                if (param.startsWith("coin=")) {
                    coin = param.substring("coin=".length()).toUpperCase();
                } else if (param.startsWith("start=")) {
                    startStr = param.substring("start=".length());
                } else if (param.startsWith("end=")) {
                    endStr = param.substring("end=".length());
                }
            }
            if (coin == null || coin.isEmpty()) {
                sendError(exchange, 400, "Parámetro 'coin' inválido");
                return;
            }

            int startHour = Integer.parseInt(params.getOrDefault("start", "7"));
            int endHour = Integer.parseInt(params.getOrDefault("end", "19"));

            try {
                if (startStr != null && !startStr.isEmpty()) {
                    startHour = Integer.parseInt(startStr);
                }
                if (endStr != null && !endStr.isEmpty()) {
                    endHour = Integer.parseInt(endStr);
                }
            } catch (Exception e) {
                sendError(exchange, 400, "Parámetros 'start' o 'end' inválidos");
                return;
            }

            System.out.println("Buscando datos desde " + startHour + ":00 hasta " + endHour + ":00");

            // BORRAR TODAS las gráficas de regresión anteriores
            File folder = new File(OUTPUT_FOLDER);
            if (folder.exists()) {
                File[] regressionFiles = folder.listFiles((dir, name) -> name.startsWith("regresion_") && name.endsWith(".png"));
                if (regressionFiles != null) {
                    for (File file : regressionFiles) {
                        if (file.delete()) {
                            System.out.println("Archivo de regresión eliminado: " + file.getName());
                        }
                    }
                }
            } else {
                folder.mkdirs();
                System.out.println("Carpeta creada: " + OUTPUT_FOLDER);
            }

            File output = new File(OUTPUT_FOLDER + "regresion_" + coin + "_" + startHour + "to" + endHour + ".png");

            List<Double> prices = new ArrayList<>();
            List<Integer> hours = new ArrayList<>(); // NUEVO: Almacenar la hora de cada registro

            try (Connection conn = MySQLConnector.getConnection()) {
                // Buscar por HORAS sin importar el día - incluye datos de días anteriores
                String sql;
                PreparedStatement stmt;
                
                // Verificar si el rango cruza medianoche (ej: 22:00 a 6:00 o 7:00 a 5:00)
                if (endHour < startHour) {
                    // Rango que cruza medianoche: HORA >= start OR HORA <= end
                    sql = "SELECT tasa_cambio, fecha_hora FROM historial_precios WHERE cripto_codigo = ? AND (HOUR(fecha_hora) >= ? OR HOUR(fecha_hora) <= ?) ORDER BY HOUR(fecha_hora), fecha_hora";
                    stmt = conn.prepareStatement(sql);
                    stmt.setString(1, coin);
                    stmt.setInt(2, startHour);
                    stmt.setInt(3, endHour);
                    System.out.println("DEBUG: Rango cruza medianoche - buscando horas " + startHour + " hasta 23 Y 0 hasta " + endHour);
                } else {
                    // Rango normal del mismo día: HORA BETWEEN start AND end
                    sql = "SELECT tasa_cambio, fecha_hora FROM historial_precios WHERE cripto_codigo = ? AND HOUR(fecha_hora) BETWEEN ? AND ? ORDER BY HOUR(fecha_hora), fecha_hora";
                    stmt = conn.prepareStatement(sql);
                    stmt.setString(1, coin);
                    stmt.setInt(2, startHour);
                    stmt.setInt(3, endHour);
                    System.out.println("DEBUG: Rango normal - buscando horas " + startHour + " hasta " + endHour);
                }
                
                System.out.println("DEBUG: Ejecutando consulta SQL (sin importar día):");
                System.out.println("  Cripto: " + coin);
                System.out.println("  Start Hour: " + startHour);
                System.out.println("  End Hour: " + endHour);
                System.out.println("  SQL: " + sql);
                
                ResultSet rs = stmt.executeQuery();
                
                while (rs.next()) {
                    double precio = rs.getBigDecimal("tasa_cambio").doubleValue();
                    Timestamp fecha = rs.getTimestamp("fecha_hora");
                    int hora = fecha.toLocalDateTime().getHour();
                    
                    prices.add(precio);
                    hours.add(hora); // NUEVO: Guardar la hora real
                    
                    // LOG detallado mostrando día y hora
                    LocalDateTime ldt = fecha.toLocalDateTime();
                    System.out.println("  Registro: " + fecha + " | Día: " + ldt.toLocalDate() + " | Hora: " + ldt.getHour() + " | Precio: " + precio);
                }
                
                System.out.println("Datos encontrados: " + prices.size() + " registros de diferentes días");
            } catch (SQLException e) {
                sendError(exchange, 500, "Error en la base de datos: " + e.getMessage());
                return;
            }

            if (prices.size() < 2) {
                String errorMsg = "No hay suficientes datos para " + coin + " entre " + startHour + ":00 y " + endHour + ":00. Encontrados: " + prices.size() + " registros.";
                System.out.println("ERROR: " + errorMsg);
                sendError(exchange, 400, errorMsg);
                return;
            }

            BufferedImage image = generarGraficaRegresion(coin, prices, hours, startHour, endHour);

            ImageIO.write(image, "png", output);
            System.out.println("Gráfica guardada: " + output.getAbsolutePath());

            byte[] bytes = Files.readAllBytes(output.toPath());
            exchange.getResponseHeaders().set("Content-Type", "image/png");
            exchange.sendResponseHeaders(200, bytes.length);
            OutputStream os = exchange.getResponseBody();
            os.write(bytes);
            os.close();
        }

        private void sendError(HttpExchange exchange, int code, String message) throws IOException {
            String json = "{\"error\":\"" + message + "\"}";
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(code, json.length());
            OutputStream os = exchange.getResponseBody();
            os.write(json.getBytes());
            os.close();
        }

        private BufferedImage generarGraficaRegresion(String coin, List<Double> precios, List<Integer> hours, int startHour, int endHour) {
            int width = 900;  // Más ancho para acomodar etiquetas am/pm
            int height = 500; // Más alto para mejor visualización
            BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();

            // Anti-aliasing para mejor calidad
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_ANTIALIAS_ON);

            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
            g.setColor(Color.BLACK);

            // Título mejorado con formato am/pm
            g.setFont(new Font("Arial", Font.BOLD, 16));
            String rangoTitulo = formatHourAmPm(startHour) + " - " + formatHourAmPm(endHour);
            g.drawString("Regresión Lineal: " + coin + " (" + rangoTitulo + ")", 20, 25);

            int leftMargin = 90, rightMargin = 30, topMargin = 80, bottomMargin = 100;

            // ========== PASO 1: GENERAR RANGO COMPLETO SOLICITADO ==========
            List<Integer> rangoCompleto = generateFullHourRange(startHour, endHour);
            int totalHours = rangoCompleto.size();
            
            System.out.println("DEBUG: Rango completo solicitado tiene " + totalHours + " horas");
            for (int i = 0; i < rangoCompleto.size(); i++) {
                System.out.println("  Posición " + i + " -> Hora " + rangoCompleto.get(i) + " (" + formatHourAmPm(rangoCompleto.get(i)) + ")");
            }

            // ========== PASO 2: CALCULAR ESCALAS BASADAS EN EL RANGO COMPLETO ==========
            double scaleX = (width - leftMargin - rightMargin) / (double) Math.max(1, totalHours);

            // Calcular rango de precios
            double minY = precios.stream().min(Double::compare).orElse(0.0);
            double maxY = precios.stream().max(Double::compare).orElse(1.0);
            double rangeY = maxY - minY;
            if (rangeY == 0) rangeY = 1;
            
            // ========== RANGO DINÁMICO INTELIGENTE ==========
            // Calcular variación relativa para ajustar márgenes automáticamente
            double valorPromedio = (maxY + minY) / 2;
            double variacionPorcentual = valorPromedio != 0 ? (rangeY / Math.abs(valorPromedio)) * 100 : 0;
            
            double marginY;
            if (variacionPorcentual < 1) {
                marginY = rangeY * 0.05;  // 5% para variación mínima (datos muy estables)
                System.out.println("DEBUG: Variación mínima (" + String.format("%.2f", variacionPorcentual) + "%) - Margen: 5%");
            } else if (variacionPorcentual < 5) {
                marginY = rangeY * 0.10;  // 10% para variación moderada
                System.out.println("DEBUG: Variación moderada (" + String.format("%.2f", variacionPorcentual) + "%) - Margen: 10%");
            } else {
                marginY = rangeY * 0.15;  // 15% para variación alta
                System.out.println("DEBUG: Variación alta (" + String.format("%.2f", variacionPorcentual) + "%) - Margen: 15%");
            }
            
            minY -= marginY;
            maxY += marginY;
            rangeY = maxY - minY;
            
            double scaleY = (height - topMargin - bottomMargin) / rangeY;

            // Ejes
            g.setStroke(new BasicStroke(2));
            g.drawLine(leftMargin, height - bottomMargin, width - rightMargin, height - bottomMargin); // eje x
            g.drawLine(leftMargin, topMargin, leftMargin, height - bottomMargin); // eje y

            // ========== PASO 3: ETIQUETAS EJE Y (PRECIOS) ==========
            g.setFont(new Font("Arial", Font.PLAIN, 10));
            g.setColor(Color.BLACK);
            for (int i = 0; i <= 6; i++) {
                double val = minY + i * (rangeY / 6);
                int yPos = (int) (height - bottomMargin - (val - minY) * scaleY);
                g.drawLine(leftMargin - 5, yPos, leftMargin, yPos);
                g.drawString(String.format("%.3f", val), 10, yPos + 4);
            }

            // ========== PASO 4: ETIQUETAS EJE X - RANGO COMPLETO CON FORMATO AM/PM ==========
            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(1));
            
            // Determinar paso para etiquetas (evitar solapamiento)
            int labelStep = Math.max(1, totalHours / 12); // Máximo 12 etiquetas
            
            for (int i = 0; i < totalHours; i += labelStep) {
                int xPos = (int) (leftMargin + i * scaleX);
                g.drawLine(xPos, height - bottomMargin, xPos, height - bottomMargin + 8);
                
                int horaActual = rangoCompleto.get(i);
                String etiqueta = formatHourAmPm(horaActual);
                
                int textWidth = g.getFontMetrics().stringWidth(etiqueta);
                g.drawString(etiqueta, xPos - textWidth / 2, height - bottomMargin + 25);
                
                System.out.println("DEBUG: Etiqueta en posición " + i + " -> " + etiqueta + " en X=" + xPos);
            }

            // ========== PASO 5: CALCULAR REGRESIÓN LINEAL ==========
            int n = precios.size();
            double[] x = new double[n], y = new double[n];
            
            // NUEVO: Usar la distribución temporal real de los datos
            for (int i = 0; i < n; i++) {
                int horaReal = hours.get(i);
                
                // Encontrar la posición base de esta hora en el rango
                int posicionBase = rangoCompleto.indexOf(horaReal);
                
                if (posicionBase != -1) {
                    // Distribuir los puntos de la misma hora a lo largo del intervalo
                    // Contar cuántos datos hay para esta hora específica
                    int conteoEstaHora = 0;
                    int posicionEnHora = 0;
                    
                    for (int j = 0; j < n; j++) {
                        if (hours.get(j) == horaReal) {
                            conteoEstaHora++;
                            if (j <= i) posicionEnHora++;
                        }
                    }
                    
                    // Distribuir uniformemente dentro del intervalo de 1 hora
                    double offsetDentroHora = (conteoEstaHora > 1) ? 
                        (posicionEnHora - 1) / (double)(conteoEstaHora - 1) : 0.5;
                    
                    x[i] = posicionBase + offsetDentroHora;
                } else {
                    x[i] = i; // Fallback
                }
                
                y[i] = precios.get(i);
                
                System.out.println("DEBUG Regresión: Punto " + i + " - Hora " + horaReal + 
                                 " -> X=" + x[i] + ", Y=" + y[i]);
            }

            double sumX = 0, sumY = 0, sumXY = 0, sumXX = 0;
            for (int i = 0; i < n; i++) {
                sumX += x[i];
                sumY += y[i];
                sumXY += x[i] * y[i];
                sumXX += x[i] * x[i];
            }

            double slope = (n * sumXY - sumX * sumY) / (n * sumXX - sumX * sumX);
            double intercept = (sumY - slope * sumX) / n;

            // Mostrar ecuación y estadísticas
            g.setColor(Color.BLACK);
            g.setFont(new Font("Arial", Font.PLAIN, 12));
            String equation = String.format("y = %.4fx + %.3f", slope, intercept);
            g.drawString("Ecuación: " + equation, 20, 50);
            g.drawString("Datos: " + n + " puntos", 20, 65);

            // ========== PASO 6: DIBUJAR PUNTOS DE DATOS ==========
            g.setColor(Color.BLUE);
            for (int i = 0; i < n; i++) {
                // Usar la posición X calculada para la regresión
                int px = (int) (leftMargin + x[i] * scaleX);
                int py = (int) (height - bottomMargin - ((precios.get(i) - minY) * scaleY));
                g.fillOval(px - 2, py - 2, 4, 4);
                
                System.out.println("DEBUG: Punto " + i + " - Hora " + hours.get(i) + " (" + formatHourAmPm(hours.get(i)) + 
                                 ") -> X=" + px + ", Y=" + py + " (posX=" + x[i] + ")");
            }

            // ========== PASO 7: DIBUJAR LÍNEA DE REGRESIÓN ==========
            g.setColor(Color.RED);
            g.setStroke(new BasicStroke(2.0f));
            
            // Dibujar línea de regresión conectando todos los puntos en orden temporal
            for (int i = 0; i < n - 1; i++) {
                int x1 = (int) (leftMargin + x[i] * scaleX);
                int y1 = (int) (height - bottomMargin - ((slope * x[i] + intercept - minY) * scaleY));
                int x2 = (int) (leftMargin + x[i + 1] * scaleX);
                int y2 = (int) (height - bottomMargin - ((slope * x[i + 1] + intercept - minY) * scaleY));
                
                g.drawLine(x1, y1, x2, y2);
            }

            // Texto informativo
            g.setColor(Color.BLACK);
            g.setFont(new Font("Arial", Font.ITALIC, 10));
            g.drawString("Nota: Los puntos se distribuyen temporalmente dentro de cada hora para evitar superposición.", 20, height - 15);

            g.dispose();
            return img;
        }
    }
}