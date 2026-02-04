import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import java.util.Arrays;

public class CryptoChartGenerator {
    private static final int CHART_WIDTH = 800;
    private static final int CHART_HEIGHT = 600;
    private static final Color[] CRYPTO_COLORS = {
        Color.ORANGE, Color.BLUE, Color.GREEN, Color.RED, Color.YELLOW,
        Color.CYAN, Color.MAGENTA, Color.PINK, Color.YELLOW, Color.DARK_GRAY
    };

    // Funcionalidad 2: Gráfico individual de una criptomoneda
    public static byte[] generateHistoricalChart(String cryptoCode, int hours) throws Exception {
        BufferedImage image = new BufferedImage(CHART_WIDTH, CHART_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = image.createGraphics();
        
        // Configurar antialiasing
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        // Fondo blanco
        g2d.setColor(Color.WHITE);
        g2d.fillRect(0, 0, CHART_WIDTH, CHART_HEIGHT);
        
        // Título
        g2d.setColor(Color.BLACK);
        g2d.setFont(new Font("Arial", Font.BOLD, 20));
        String title = cryptoCode + " - Últimas " + hours + " horas";
        FontMetrics fm = g2d.getFontMetrics();
        int titleX = (CHART_WIDTH - fm.stringWidth(title)) / 2;
        g2d.drawString(title, titleX, 30);
        
        // Simular datos históricos (en producción usar datos reales)
        double[] prices = generateMockPriceData(hours * 6); // 6 puntos por hora
        
        // Dibujar gráfico
        drawLineChart(g2d, prices, CRYPTO_COLORS[0], 50, 50, CHART_WIDTH - 100, CHART_HEIGHT - 100);
        
        // Agregar ejes y etiquetas
        drawAxes(g2d, cryptoCode, 50, 50, CHART_WIDTH - 100, CHART_HEIGHT - 100);
        
        g2d.dispose();
        
        // Convertir a bytes
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "PNG", baos);
        return baos.toByteArray();
    }

    // Funcionalidad 3: Gráfico múltiple de las 10 criptomonedas
    public static byte[] generateMultipleChart(int hours) throws Exception {
        BufferedImage image = new BufferedImage(CHART_WIDTH, CHART_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = image.createGraphics();
        
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setColor(Color.WHITE);
        g2d.fillRect(0, 0, CHART_WIDTH, CHART_HEIGHT);
        
        // Título
        g2d.setColor(Color.BLACK);
        g2d.setFont(new Font("Arial", Font.BOLD, 18));
        String title = "Las 10 Criptomonedas - Últimas " + hours + " horas";
        FontMetrics fm = g2d.getFontMetrics();
        int titleX = (CHART_WIDTH - fm.stringWidth(title)) / 2;
        g2d.drawString(title, titleX, 25);
        
        // Criptomonedas objetivo
        String[] cryptos = {"BTC", "ETH", "XRP", "SOL", "TRX", "DOGE", "ADA", "\"Hyperliquid-______HYPE\"", "BCH", "LINK"};
        
        // Dibujar línea para cada criptomoneda
        int chartX = 50, chartY = 40, chartW = CHART_WIDTH - 150, chartH = CHART_HEIGHT - 120;
        
        for (int i = 0; i < cryptos.length; i++) {
            double[] prices = generateMockPriceData(hours * 6);
            // Normalizar precios para visualización
            normalizeToPercent(prices);
            drawLineChart(g2d, prices, CRYPTO_COLORS[i % CRYPTO_COLORS.length], chartX, chartY, chartW, chartH);
        }
        
        // Leyenda
        drawLegend(g2d, cryptos, CHART_WIDTH - 130, 60);
        
        // Ejes
        drawAxes(g2d, "Tiempo", chartX, chartY, chartW, chartH);
        
        g2d.dispose();
        
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "PNG", baos);
        return baos.toByteArray();
    }

    // Funcionalidad 4: Superposición de gráficos personalizados
    public static byte[] generateOverlayChart(String cryptosParam, String startTime, String endTime) throws Exception {
        String[] selectedCryptos = cryptosParam.split(",");
        
        BufferedImage image = new BufferedImage(CHART_WIDTH, CHART_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = image.createGraphics();
        
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setColor(Color.WHITE);
        g2d.fillRect(0, 0, CHART_WIDTH, CHART_HEIGHT);
        
        // Título
        g2d.setColor(Color.BLACK);
        g2d.setFont(new Font("Arial", Font.BOLD, 18));
        String title = "Superposición " + cryptosParam + " (" + startTime + " - " + endTime + ")";
        FontMetrics fm = g2d.getFontMetrics();
        int titleX = (CHART_WIDTH - fm.stringWidth(title)) / 2;
        g2d.drawString(title, titleX, 25);
        
        int chartX = 50, chartY = 40, chartW = CHART_WIDTH - 150, chartH = CHART_HEIGHT - 120;
        
        // Dibujar cada criptomoneda seleccionada
        for (int i = 0; i < selectedCryptos.length; i++) {
            double[] prices = generateMockPriceDataForTimeRange(startTime, endTime);
            normalizeToPercent(prices);
            drawLineChart(g2d, prices, CRYPTO_COLORS[i % CRYPTO_COLORS.length], chartX, chartY, chartW, chartH);
        }
        
        // Leyenda
        drawLegend(g2d, selectedCryptos, CHART_WIDTH - 130, 60);
        
        // Nota sobre intervalo de tiempo
        g2d.setFont(new Font("Arial", Font.PLAIN, 12));
        g2d.drawString("Intervalo: " + startTime + " - " + endTime, chartX, CHART_HEIGHT - 20);
        
        drawAxes(g2d, "Tiempo (horas)", chartX, chartY, chartW, chartH);
        
        g2d.dispose();
        
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "PNG", baos);
        return baos.toByteArray();
    }

    // Funcionalidad 5: Regresión lineal
    public static byte[] generateRegressionChart(String cryptoCode, String startTime, String endTime) throws Exception {
        BufferedImage image = new BufferedImage(CHART_WIDTH, CHART_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = image.createGraphics();
        
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setColor(Color.WHITE);
        g2d.fillRect(0, 0, CHART_WIDTH, CHART_HEIGHT);
        
        // Título
        g2d.setColor(Color.BLACK);
        g2d.setFont(new Font("Arial", Font.BOLD, 18));
        String title = cryptoCode + " - Regresión Lineal (" + startTime + " - " + endTime + ")";
        FontMetrics fm = g2d.getFontMetrics();
        int titleX = (CHART_WIDTH - fm.stringWidth(title)) / 2;
        g2d.drawString(title, titleX, 25);
        
        // Generar datos
        double[] prices = generateMockPriceDataForTimeRange(startTime, endTime);
        LinearRegression regression = calculateLinearRegression(prices);
        
        int chartX = 50, chartY = 50, chartW = CHART_WIDTH - 100, chartH = CHART_HEIGHT - 150;
        
        // Dibujar puntos de datos
        drawScatterPlot(g2d, prices, Color.BLUE, chartX, chartY, chartW, chartH);
        
        // Dibujar línea de regresión
        drawRegressionLine(g2d, regression, prices.length, Color.RED, chartX, chartY, chartW, chartH);
        
        // Mostrar ecuación
        g2d.setFont(new Font("Arial", Font.BOLD, 16));
        String equation = String.format("y = %.2fx + %.2f", regression.slope, regression.intercept);
        g2d.setColor(Color.RED);
        g2d.drawString("Ecuación: " + equation, chartX + 20, CHART_HEIGHT - 80);
        
        // R-cuadrado
        g2d.setFont(new Font("Arial", Font.PLAIN, 14));
        g2d.drawString(String.format("R² = %.4f", regression.rSquared), chartX + 20, CHART_HEIGHT - 60);
        
        drawAxes(g2d, cryptoCode + " Precio (USD)", chartX, chartY, chartW, chartH);
        
        g2d.dispose();
        
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "PNG", baos);
        return baos.toByteArray();
    }

    // MÉTODOS AUXILIARES
    
    private static void drawLineChart(Graphics2D g2d, double[] data, Color color, int x, int y, int width, int height) {
        if (data.length < 2) return;
        
        g2d.setColor(color);
        g2d.setStroke(new BasicStroke(2.0f));
        
        double min = Arrays.stream(data).min().orElse(0);
        double max = Arrays.stream(data).max().orElse(1);
        double range = max - min;
        if (range == 0) range = 1;
        
        int prevX = x;
        int prevY = y + height - (int)((data[0] - min) / range * height);
        
        for (int i = 1; i < data.length; i++) {
            int currentX = x + (i * width / (data.length - 1));
            int currentY = y + height - (int)((data[i] - min) / range * height);
            
            g2d.drawLine(prevX, prevY, currentX, currentY);
            
            prevX = currentX;
            prevY = currentY;
        }
    }
    
    private static void drawScatterPlot(Graphics2D g2d, double[] data, Color color, int x, int y, int width, int height) {
        g2d.setColor(color);
        
        double min = Arrays.stream(data).min().orElse(0);
        double max = Arrays.stream(data).max().orElse(1);
        double range = max - min;
        if (range == 0) range = 1;
        
        for (int i = 0; i < data.length; i++) {
            int pointX = x + (i * width / (data.length - 1));
            int pointY = y + height - (int)((data[i] - min) / range * height);
            
            g2d.fillOval(pointX - 2, pointY - 2, 4, 4);
        }
    }
    
    private static void drawRegressionLine(Graphics2D g2d, LinearRegression reg, int dataLength, Color color, int x, int y, int width, int height) {
        g2d.setColor(color);
        g2d.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0, new float[]{5}, 0));
        
        int startX = x;
        int endX = x + width;
        int startY = y + height - (int)((reg.intercept - reg.getMinValue()) / reg.getRange() * height);
        int endY = y + height - (int)(((reg.slope * (dataLength-1) + reg.intercept) - reg.getMinValue()) / reg.getRange() * height);
        
        g2d.drawLine(startX, startY, endX, endY);
    }
    
    private static void drawAxes(Graphics2D g2d, String yLabel, int x, int y, int width, int height) {
        g2d.setColor(Color.BLACK);
        g2d.setStroke(new BasicStroke(1.0f));
        
        // Eje Y
        g2d.drawLine(x, y, x, y + height);
        // Eje X  
        g2d.drawLine(x, y + height, x + width, y + height);
        
        // Etiquetas
        g2d.setFont(new Font("Arial", Font.PLAIN, 12));
        g2d.drawString("Tiempo", x + width - 50, y + height + 15);
        
        // Etiqueta Y (rotada)
        Graphics2D g2dRotated = (Graphics2D) g2d.create();
        g2dRotated.rotate(-Math.PI/2, x - 30, y + height/2);
        g2dRotated.drawString(yLabel, x - 30, y + height/2);
        g2dRotated.dispose();
    }
    
    private static void drawLegend(Graphics2D g2d, String[] cryptos, int x, int y) {
        g2d.setFont(new Font("Arial", Font.PLAIN, 11));
        
        for (int i = 0; i < cryptos.length; i++) {
            g2d.setColor(CRYPTO_COLORS[i % CRYPTO_COLORS.length]);
            g2d.fillRect(x, y + i * 15, 10, 10);
            g2d.setColor(Color.BLACK);
            g2d.drawString(cryptos[i], x + 15, y + i * 15 + 8);
        }
    }
    
    private static double[] generateMockPriceData(int points) {
        double[] data = new double[points];
        double basePrice = 45000 + Math.random() * 20000; // Precio base aleatorio
        
        for (int i = 0; i < points; i++) {
            // Simulación de movimiento de precio con tendencia y ruido
            double trend = 0.0001 * i; // Tendencia ligera
            double noise = (Math.random() - 0.5) * 0.02; // Ruido +/- 2%
            data[i] = basePrice * (1 + trend + noise);
            basePrice = data[i]; // Usar precio anterior como base
        }
        
        return data;
    }
    
    private static double[] generateMockPriceDataForTimeRange(String startTime, String endTime) {
        // Generar datos para un rango específico de tiempo
        // Simplificado: generar 60 puntos para cualquier rango
        return generateMockPriceData(60);
    }
    
    private static void normalizeToPercent(double[] data) {
        if (data.length == 0) return;
        
        double first = data[0];
        for (int i = 0; i < data.length; i++) {
            data[i] = ((data[i] - first) / first) * 100; // Convertir a % de cambio
        }
    }
    
    private static LinearRegression calculateLinearRegression(double[] data) {
        if (data.length < 2) return new LinearRegression(0, data.length > 0 ? data[0] : 0, 0, 0, 1);
        
        int n = data.length;
        double sumX = 0, sumY = 0, sumXY = 0, sumXX = 0;
        
        for (int i = 0; i < n; i++) {
            double x = i;
            double y = data[i];
            
            sumX += x;
            sumY += y;
            sumXY += x * y;
            sumXX += x * x;
        }
        
        double slope = (n * sumXY - sumX * sumY) / (n * sumXX - sumX * sumX);
        double intercept = (sumY - slope * sumX) / n;
        
        // Calcular R-cuadrado
        double meanY = sumY / n;
        double ssTotal = 0, ssRes = 0;
        
        for (int i = 0; i < n; i++) {
            double predicted = slope * i + intercept;
            ssTotal += Math.pow(data[i] - meanY, 2);
            ssRes += Math.pow(data[i] - predicted, 2);
        }
        
        double rSquared = 1 - (ssRes / ssTotal);
        
        double min = Arrays.stream(data).min().orElse(0);
        double max = Arrays.stream(data).max().orElse(1);
        
        return new LinearRegression(slope, intercept, rSquared, min, max);
    }
    
    // Clase para regresión lineal
    private static class LinearRegression {
        double slope, intercept, rSquared, minValue, maxValue;
        
        LinearRegression(double slope, double intercept, double rSquared, double minValue, double maxValue) {
            this.slope = slope;
            this.intercept = intercept;
            this.rSquared = rSquared;
            this.minValue = minValue;
            this.maxValue = maxValue;
        }
        
        double getRange() {
            return maxValue - minValue == 0 ? 1 : maxValue - minValue;
        }
        
        double getMinValue() {
            return minValue;
        }
    }
}