import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Descarga hasta N productos reales de abarrotes en México (nombre, marca, código de barras,
 * categoría e imagen) desde la API abierta de Open Food Facts México.
 *
 * Uso desde la raíz del proyecto PA_POS:
 *   java scripts/DownloadRealProducts.java
 *   java scripts/DownloadRealProducts.java --limit=400 --out=data/productos_reales
 */
public class DownloadRealProducts {
    private static final String USER_AGENT = "BienestarPOS-CatalogDownloader/1.0 (https://github.com/bienestarpos)";
    private static final int PAGE_SIZE = 100;
    private static final int DOWNLOAD_THREADS = 6;

    private static final List<CategoryQuery> CATEGORIES = List.of(
            new CategoryQuery("Abarrotes", "en:groceries"),
            new CategoryQuery("Bebidas", "en:beverages"),
            new CategoryQuery("Refrescos", "en:sodas"),
            new CategoryQuery("Agua", "en:waters"),
            new CategoryQuery("Lácteos", "en:dairies"),
            new CategoryQuery("Carnes frías", "en:meats"),
            new CategoryQuery("Panadería", "en:breads"),
            new CategoryQuery("Botanas", "en:snacks"),
            new CategoryQuery("Dulces", "en:candies"),
            new CategoryQuery("Chocolates", "en:chocolates"),
            new CategoryQuery("Cereales", "en:breakfast-cereals"),
            new CategoryQuery("Enlatados", "en:canned-foods"),
            new CategoryQuery("Galletas", "en:biscuits"),
            new CategoryQuery("Salsas y condimentos", "en:sauces"),
            new CategoryQuery("Pastas y granos", "en:pastas"),
            new CategoryQuery("Café y té", "en:coffees"),
            new CategoryQuery("Jugos y néctares", "en:fruit-juices"),
            new CategoryQuery("Yogures", "en:yogurts"),
            new CategoryQuery("Quesos", "en:cheeses"),
            new CategoryQuery("Aceites", "en:oils")
    );

    record CategoryQuery(String spanishName, String offTag) { }

    record ProductItem(int index, String barcode, String name, String brand, String quantity,
                       String category, String imageUrl, String fileName) { }

    public static void main(String[] args) throws Exception {
        int targetCount = 400;
        Path outDir = Path.of("data", "productos_reales");
        for (String arg : args) {
            if (arg.startsWith("--limit=")) targetCount = Integer.parseInt(arg.substring("--limit=".length()));
            else if (arg.startsWith("--out=")) outDir = Path.of(arg.substring("--out=".length()));
        }

        Path imagesDir = outDir.resolve("images");
        Files.createDirectories(imagesDir);

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        System.out.println("============================================================");
        System.out.println("  BienestarPOS · Descargador de productos reales (MX)");
        System.out.println("  Objetivo: " + targetCount + " productos con imagen");
        System.out.println("  Salida:   " + outDir.toAbsolutePath());
        System.out.println("============================================================");

        List<ProductItem> collected = new ArrayList<>();
        Set<String> seenBarcodes = new HashSet<>();
        Set<String> seenNames = new HashSet<>();
        Path existingCsv = outDir.resolve("productos_reales.csv");
        if (Files.isRegularFile(existingCsv)) {
            for (ProductItem prev : readExistingCsv(existingCsv, imagesDir)) {
                if (collected.size() < targetCount && seenBarcodes.add(prev.barcode())) {
                    seenNames.add(slugify(prev.name()));
                    collected.add(prev);
                }
            }
            if (!collected.isEmpty()) {
                System.out.println("  Reanudando con " + collected.size() + " productos ya descargados.");
            }
        }
        int perCategoryTarget = Math.max(2, (int) Math.ceil((double) targetCount / CATEGORIES.size()));

        for (CategoryQuery cat : CATEGORIES) {
            if (collected.size() >= targetCount) break;
            long alreadyInCat = collected.stream().filter(p -> p.category().equals(cat.spanishName())).count();
            if (alreadyInCat >= perCategoryTarget) continue;
            int catAdded = (int) alreadyInCat;
            for (int page = 1; page <= 3 && catAdded < perCategoryTarget && collected.size() < targetCount; page++) {
                List<Map<String, String>> rawProducts = fetchCategoryPage(client, cat.offTag(), page);
                if (rawProducts.isEmpty()) break;
                for (Map<String, String> raw : rawProducts) {
                    if (catAdded >= perCategoryTarget || collected.size() >= targetCount) break;
                    ProductItem item = toProductItem(raw, cat.spanishName(), collected.size() + 1, seenBarcodes, seenNames);
                    if (item != null) {
                        collected.add(item);
                        catAdded++;
                    }
                }
                Thread.sleep(500);
            }
            System.out.printf("  [%-22s] total %2d productos (acumulado: %d/%d)%n",
                    cat.spanishName(), catAdded, collected.size(), targetCount);
        }

        // Si alguna categoría tuvo menos resultados, completar con productos populares en México
        for (int page = 1; page <= 10 && collected.size() < targetCount; page++) {
            List<Map<String, String>> rawProducts = fetchPopularMexicoPage(client, page);
            if (rawProducts.isEmpty()) break;
            for (Map<String, String> raw : rawProducts) {
                if (collected.size() >= targetCount) break;
                ProductItem item = toProductItem(raw, "Abarrotes", collected.size() + 1, seenBarcodes, seenNames);
                if (item != null) collected.add(item);
            }
            Thread.sleep(250);
        }

        System.out.println("\nCatálogo recopilado: " + collected.size() + " productos.");
        System.out.println("Descargando imágenes en paralelo (" + DOWNLOAD_THREADS + " hilos)...");

        ExecutorService pool = Executors.newFixedThreadPool(DOWNLOAD_THREADS);
        AtomicInteger okCount = new AtomicInteger();
        AtomicInteger failCount = new AtomicInteger();
        List<ProductItem> downloaded = Collections.synchronizedList(new ArrayList<>());

        List<Future<?>> futures = new ArrayList<>();
        for (ProductItem item : collected) {
            futures.add(pool.submit(() -> {
                Path targetFile = imagesDir.resolve(item.fileName());
                boolean alreadyDownloaded = Files.isRegularFile(targetFile) && fileSize(targetFile) > 1024;
                if (alreadyDownloaded || downloadImage(client, item.imageUrl(), targetFile)) {
                    downloaded.add(item);
                    int done = okCount.incrementAndGet();
                    if (done % 25 == 0 || done == collected.size()) {
                        System.out.printf("  Listas: %d/%d (errores: %d)%n", done, collected.size(), failCount.get());
                    }
                } else {
                    failCount.incrementAndGet();
                }
            }));
        }
        for (Future<?> f : futures) f.get();
        pool.shutdown();

        downloaded.sort(Comparator.comparingInt(ProductItem::index));
        writeCsv(outDir.resolve("productos_reales.csv"), downloaded);
        writeJson(outDir.resolve("productos_reales.json"), downloaded);

        System.out.println("\n============================================================");
        System.out.println("  COMPLETADO");
        System.out.println("  Imágenes descargadas: " + downloaded.size() + " (fallidas: " + failCount.get() + ")");
        System.out.println("  Carpeta de imágenes:  " + imagesDir.toAbsolutePath());
        System.out.println("  CSV generado:         " + outDir.resolve("productos_reales.csv").toAbsolutePath());
        System.out.println("  JSON generado:        " + outDir.resolve("productos_reales.json").toAbsolutePath());
        System.out.println("============================================================");
    }

    private static List<Map<String, String>> fetchCategoryPage(HttpClient client, String categoryTag, int page) {
        String url = "https://mx.openfoodfacts.org/api/v2/search?countries_tags_en=mexico"
                + "&categories_tags_en=" + URLEncoder.encode(categoryTag, StandardCharsets.UTF_8)
                + "&fields=code,product_name,product_name_es,brands,quantity,image_front_url,image_front_small_url"
                + "&sort_by=unique_scans_n&page_size=" + PAGE_SIZE + "&page=" + page;
        return fetchProducts(client, url);
    }

    private static List<Map<String, String>> fetchPopularMexicoPage(HttpClient client, int page) {
        String url = "https://mx.openfoodfacts.org/api/v2/search?countries_tags_en=mexico"
                + "&fields=code,product_name,product_name_es,brands,quantity,image_front_url,image_front_small_url"
                + "&sort_by=unique_scans_n&page_size=" + PAGE_SIZE + "&page=" + page;
        return fetchProducts(client, url);
    }

    private static List<Map<String, String>> fetchProducts(HttpClient client, String url) {
        for (int attempt = 1; attempt <= 4; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/json")
                        .timeout(Duration.ofSeconds(25))
                        .GET()
                        .build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (response.statusCode() == 200) {
                    return parseProductsArray(response.body());
                }
                if (response.statusCode() == 429 || response.statusCode() >= 500) {
                    long waitMs = attempt * 1500L;
                    System.out.printf("  Servidor ocupado (HTTP %d), reintentando en %.1fs...%n", response.statusCode(), waitMs / 1000.0);
                    Thread.sleep(waitMs);
                    continue;
                }
                System.err.println("  Aviso HTTP " + response.statusCode() + " en " + url);
                return List.of();
            } catch (Exception e) {
                if (attempt == 4) {
                    System.err.println("  Error consultando API: " + e.getMessage());
                } else {
                    try { Thread.sleep(attempt * 1500L); } catch (InterruptedException ignored) { }
                }
            }
        }
        return List.of();
    }

    private static ProductItem toProductItem(Map<String, String> raw, String category, int index,
                                             Set<String> seenBarcodes, Set<String> seenNames) {
        String barcode = raw.getOrDefault("code", "").trim();
        if (barcode.length() < 6 || !barcode.matches("\\d+") || seenBarcodes.contains(barcode)) return null;

        String name = firstNonBlank(raw.get("product_name_es"), raw.get("product_name")).trim();
        if (name.length() < 3 || name.length() > 90) return null;

        String imageUrl = firstNonBlank(raw.get("image_front_url"), raw.get("image_front_small_url")).trim();
        if (!imageUrl.startsWith("http")) return null;

        String brand = raw.getOrDefault("brands", "").split(",")[0].trim();
        String quantity = raw.getOrDefault("quantity", "").trim();
        String fullName = name;
        if (!brand.isBlank() && !name.toLowerCase(Locale.ROOT).contains(brand.toLowerCase(Locale.ROOT))) {
            fullName = brand + " " + name;
        }
        if (!quantity.isBlank() && !fullName.toLowerCase(Locale.ROOT).contains(quantity.toLowerCase(Locale.ROOT))) {
            fullName = fullName + " " + quantity;
        }
        fullName = fullName.replaceAll("\\s+", " ").trim();
        String normalizedKey = slugify(fullName);
        if (normalizedKey.isBlank() || seenNames.contains(normalizedKey)) return null;

        seenBarcodes.add(barcode);
        seenNames.add(normalizedKey);

        String ext = imageUrl.toLowerCase(Locale.ROOT).contains(".png") ? ".png" : ".jpg";
        String shortSlug = normalizedKey.length() > 50 ? normalizedKey.substring(0, 50) : normalizedKey;
        String fileName = String.format("%03d_%s_%s%s", index, barcode, shortSlug, ext);
        return new ProductItem(index, barcode, fullName, brand, quantity, category, imageUrl, fileName);
    }

    private static long fileSize(Path p) {
        try { return Files.size(p); } catch (IOException e) { return 0; }
    }

    private static List<ProductItem> readExistingCsv(Path csvPath, Path imagesDir) {
        List<ProductItem> items = new ArrayList<>();
        try {
            List<String> lines = Files.readAllLines(csvPath, StandardCharsets.UTF_8);
            for (int i = 1; i < lines.size(); i++) {
                List<String> cols = parseCsvLine(lines.get(i));
                if (cols.size() < 9) continue;
                Path img = imagesDir.resolve(cols.get(6));
                if (!Files.isRegularFile(img) || fileSize(img) <= 1024) continue;
                items.add(new ProductItem(items.size() + 1, cols.get(1), cols.get(2), cols.get(3),
                        cols.get(4), cols.get(5), cols.get(8), cols.get(6)));
            }
        } catch (Exception ignored) { }
        return items;
    }

    private static List<String> parseCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; }
                else if (c == '"') inQuotes = false;
                else cur.append(c);
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString());
        return out;
    }

    private static boolean downloadImage(HttpClient client, String url, Path dest) {
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .header("User-Agent", USER_AGENT)
                        .timeout(Duration.ofSeconds(20))
                        .GET()
                        .build();
                HttpResponse<byte[]> res = client.send(req, HttpResponse.BodyHandlers.ofByteArray());
                if (res.statusCode() == 200 && res.body() != null && res.body().length > 1024) {
                    Files.write(dest, res.body());
                    return true;
                }
            } catch (Exception ignored) { }
        }
        return false;
    }

    private static void writeCsv(Path path, List<ProductItem> items) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // BOM UTF-8 para Excel en Windows
        sb.append("numero,codigo_barras,nombre,marca,cantidad,categoria,archivo_imagen,ruta_relativa,url_imagen\n");
        for (ProductItem p : items) {
            sb.append(p.index()).append(',')
              .append(csv(p.barcode())).append(',')
              .append(csv(p.name())).append(',')
              .append(csv(p.brand())).append(',')
              .append(csv(p.quantity())).append(',')
              .append(csv(p.category())).append(',')
              .append(csv(p.fileName())).append(',')
              .append(csv("images/" + p.fileName())).append(',')
              .append(csv(p.imageUrl())).append('\n');
        }
        Files.writeString(path, sb.toString(), StandardCharsets.UTF_8);
    }

    private static void writeJson(Path path, List<ProductItem> items) throws IOException {
        StringBuilder sb = new StringBuilder("[\n");
        for (int i = 0; i < items.size(); i++) {
            ProductItem p = items.get(i);
            sb.append("  {")
              .append("\"numero\":").append(p.index()).append(',')
              .append("\"codigo_barras\":").append(json(p.barcode())).append(',')
              .append("\"nombre\":").append(json(p.name())).append(',')
              .append("\"marca\":").append(json(p.brand())).append(',')
              .append("\"cantidad\":").append(json(p.quantity())).append(',')
              .append("\"categoria\":").append(json(p.category())).append(',')
              .append("\"archivo_imagen\":").append(json(p.fileName())).append(',')
              .append("\"ruta_relativa\":").append(json("images/" + p.fileName()))
              .append("}").append(i + 1 < items.size() ? ",\n" : "\n");
        }
        sb.append("]\n");
        Files.writeString(path, sb.toString(), StandardCharsets.UTF_8);
    }

    // Parser ligero para el arreglo "products":[{...}, ...] de Open Food Facts
    private static List<Map<String, String>> parseProductsArray(String body) {
        int start = body.indexOf("\"products\"");
        if (start < 0) return List.of();
        int arrStart = body.indexOf('[', start);
        if (arrStart < 0) return List.of();

        List<Map<String, String>> list = new ArrayList<>();
        int depth = 0, objStart = -1;
        boolean inString = false, escaped = false;
        for (int i = arrStart + 1; i < body.length(); i++) {
            char c = body.charAt(i);
            if (inString) {
                if (escaped) escaped = false;
                else if (c == '\\') escaped = true;
                else if (c == '"') inString = false;
                continue;
            }
            if (c == '"') { inString = true; continue; }
            if (c == '{') {
                if (depth == 0) objStart = i;
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0 && objStart >= 0) {
                    list.add(extractFields(body.substring(objStart, i + 1)));
                    objStart = -1;
                }
            } else if (c == ']' && depth == 0) {
                break;
            }
        }
        return list;
    }

    private static final Pattern STRING_FIELD = Pattern.compile("\"([a-zA-Z0-9_]+)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");

    private static Map<String, String> extractFields(String objJson) {
        Map<String, String> map = new HashMap<>();
        Matcher m = STRING_FIELD.matcher(objJson);
        while (m.find()) {
            map.put(m.group(1), unescapeJson(m.group(2)));
        }
        return map;
    }

    private static String unescapeJson(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                switch (n) {
                    case '"', '\\', '/' -> out.append(n);
                    case 'n' -> out.append(' ');
                    case 'r', 't' -> out.append(' ');
                    case 'u' -> {
                        if (i + 4 < s.length()) {
                            out.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                            i += 4;
                        }
                    }
                    default -> out.append(n);
                }
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static String slugify(String input) {
        String norm = Normalizer.normalize(input, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return norm.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) return a;
        return b == null ? "" : b;
    }

    private static String csv(String v) {
        if (v == null) return "\"\"";
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    private static String json(String v) {
        if (v == null) return "\"\"";
        return "\"" + v.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\"";
    }
}
