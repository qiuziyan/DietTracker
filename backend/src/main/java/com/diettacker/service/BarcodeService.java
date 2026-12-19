package com.diettacker.service;

import com.diettacker.dto.FoodItem;
import com.diettacker.entity.ProductCache;
import com.diettacker.repository.ProductCacheRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 扫码识别商品：
 * 1) 纯数字条码（EAN-13 / UPC 等）→ 查询 OpenFoodFacts 商品库，取每 100 克营养；
 * 2) 二维码链接 / 文本 → 抓取页面文字（或直接用码文本），交给 DeepSeek 提取商品营养；
 * 3) 查到的结果按「码」缓存到本地 H2，下次扫码直接命中；
 * 4) 查不到时前端引导拍营养成分表，照片识别成功后把条码与结果「记住」，同样写入缓存。
 */
@Service
public class BarcodeService {

    private static final Logger log = LoggerFactory.getLogger(BarcodeService.class);
    private static final Pattern BARCODE = Pattern.compile("^\\d{8,14}$");

    private final ProductCacheRepository cacheRepo;
    private final AiFoodService aiFoodService;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public BarcodeService(ProductCacheRepository cacheRepo, AiFoodService aiFoodService) {
        this.cacheRepo = cacheRepo;
        this.aiFoodService = aiFoodService;
    }

    /** 扫码结果查询主入口 */
    public Map<String, Object> lookup(String rawCode) {
        String code = normalize(rawCode);
        if (code.isEmpty()) throw new IllegalArgumentException("没有读到条码内容");
        String type = classify(code);

        // 1. 本地商品缓存
        Optional<ProductCache> cached = cacheRepo.findByCode(code);
        if (cached.isPresent()) {
            ProductCache c = cached.get();
            return found(code, type, c.getSource(), c.getName(), 100.0, "克",
                    c.getCalories(), c.getProtein(), c.getFat(), c.getCarbs(), c.getFiber());
        }

        // 2. 纯数字条码 → OpenFoodFacts
        if ("barcode".equals(type)) {
            ProductInfo p = lookupOpenFoodFacts(code);
            if (p != null) {
                saveCache(code, type, p.name, "OpenFoodFacts", p.calories, p.protein, p.fat, p.carbs, p.fiber);
                return found(code, type, "OpenFoodFacts", p.name, 100.0, "克",
                        p.calories, p.protein, p.fat, p.carbs, p.fiber);
            }
            return notFound(code, type,
                    "这个条码还没收录商品营养信息。可以拍一下包装上的营养成分表，让 AI 识别并记住它，下次扫码就能直接出结果。");
        }

        // 3. 二维码 / 文本
        String text = code;
        if (code.startsWith("http://") || code.startsWith("https://")) {
            text = fetchPageText(code);
        }
        if (text != null && !text.isBlank()) {
            FoodItem item = aiFoodService.extractProductFromText(text);
            log.info("qr text analyze: code={} textLen={} item={}", code.length() > 80 ? code.substring(0, 80) : code,
                    text.length(), item == null ? "null" : item.getName());
            if (item != null) {
                saveCache(code, type, item.getName(), "二维码解析",
                        item.getCalories(), item.getProtein(), item.getFat(), item.getCarbs(), item.getFiber());
                return found(code, type, "二维码解析", item.getName(), 100.0, "克",
                        item.getCalories(), item.getProtein(), item.getFat(), item.getCarbs(), item.getFiber());
            }
        }
        return notFound(code, type,
                "这个二维码里没有找到营养成分信息。可以改拍包装上的营养成分表，让 AI 识别并记住它。");
    }

    /** 拍营养成分表识别成功后：把条码 → 商品营养 记住，下次扫码直接命中 */
    public Map<String, Object> saveLearned(Map<String, Object> body) {
        String code = normalize(str(body.get("code")));
        String name = str(body.get("name")).trim();
        Double calories = toDouble(body.get("calories"));
        if (code.isEmpty() || name.isBlank()) throw new IllegalArgumentException("缺少条码或商品名称");
        if (calories == null || calories <= 0) throw new IllegalArgumentException("缺少有效的热量");
        String type = classify(code);
        saveCache(code, type, name.length() > 60 ? name.substring(0, 60) : name, "营养成分表识别",
                round(calories), round(nvl(toDouble(body.get("protein")))), round(nvl(toDouble(body.get("fat")))),
                round(nvl(toDouble(body.get("carbs")))), round(nvl(toDouble(body.get("fiber")))));
        return Map.of("saved", true, "code", code);
    }

    // ---------------------------------------------------------------------

    private ProductInfo lookupOpenFoodFacts(String code) {
        try {
            String url = "https://world.openfoodfacts.org/api/v2/product/" + code
                    + ".json?fields=product_name,product_name_zh,product_name_en,brands,nutriments";
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .header("User-Agent", "DietTracker/1.1 (personal diet log)")
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(12))
                    .GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return null;
            Map<String, Object> root = mapper.readValue(resp.body(), new TypeReference<>() {});
            Object status = root.get("status");
            boolean ok = (status instanceof Number n && n.intValue() == 1) || "1".equals(String.valueOf(status));
            if (!ok) return null;
            Object po = root.get("product");
            if (!(po instanceof Map)) return null;
            @SuppressWarnings("unchecked")
            Map<String, Object> product = (Map<String, Object>) po;

            String name = firstNonBlank(product.get("product_name_zh"), product.get("product_name"), product.get("product_name_en"));
            if (name.isBlank()) return null;
            String brand = firstBrand(product.get("brands"));
            if (!brand.isBlank() && !name.contains(brand)) name = brand + " " + name;
            if (name.length() > 60) name = name.substring(0, 60);

            Object no = product.get("nutriments");
            if (!(no instanceof Map)) return null;
            @SuppressWarnings("unchecked")
            Map<String, Object> n = (Map<String, Object>) no;

            Double kcal = toDouble(n.get("energy-kcal_100g"));
            if (kcal == null) {
                Double kj = toDouble(n.get("energy-kj_100g"));
                if (kj == null) kj = toDouble(n.get("energy_100g"));
                if (kj != null) kcal = kj / 4.184;
            }
            Double protein = toDouble(n.get("proteins_100g"));
            Double fat = toDouble(n.get("fat_100g"));
            Double carbs = toDouble(n.get("carbohydrates_100g"));
            Double fiber = toDouble(n.get("fiber_100g"));
            if (kcal == null && protein == null && fat == null && carbs == null) return null;

            ProductInfo p = new ProductInfo();
            p.name = name;
            p.calories = round(nvl(kcal));
            p.protein = round(nvl(protein));
            p.fat = round(nvl(fat));
            p.carbs = round(nvl(carbs));
            p.fiber = round(nvl(fiber));
            return p;
        } catch (Exception e) {
            return null;
        }
    }

    private String fetchPageText(String url) {
        try {
            URI uri = URI.create(url);
            if (!isPublicHttp(uri)) return null;
            HttpRequest req = HttpRequest.newBuilder(uri)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36")
                    .header("Accept", "text/html,application/xhtml+xml,text/plain,*/*")
                    .timeout(Duration.ofSeconds(12))
                    .GET().build();
            HttpResponse<byte[]> resp = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (resp.statusCode() < 200 || resp.statusCode() >= 400) return null;
            String ct = resp.headers().firstValue("Content-Type").orElse("");
            String ctLower = ct.toLowerCase();
            if (!(ctLower.contains("html") || ctLower.contains("text/plain") || ctLower.contains("json") || ctLower.isEmpty())) return null;
            byte[] body = resp.body();
            int len = Math.min(body.length, 400_000);
            String html = decodeBody(body, len, ct);
            String picked = pickRelevantText(htmlToText(html));
            log.info("fetchPageText ok: url={} htmlLen={} pickedLen={}", url, html.length(), picked == null ? -1 : picked.length());
            return picked;
        } catch (Exception e) {
            log.warn("fetchPageText failed: url={} err={}", url, e.toString());
            return null;
        }
    }

    /** 长页面只截取「营养成分」关键词附近的窗口，避免营养成分表被截在尾部 */
    private String pickRelevantText(String text) {
        if (text == null) return null;
        if (text.length() <= 12000) return text;
        String lower = text.toLowerCase();
        String[] primary = {"营养成分表", "营养成分", "nutrition facts", "营养标签"};
        int best = -1;
        for (String k : primary) {
            int from = 0;
            while (true) {
                int i = lower.indexOf(k, from);
                if (i < 0) break;
                String window = lower.substring(i, Math.min(lower.length(), i + 7000));
                if (window.contains("kj") || window.contains("kcal") || window.contains("千焦")
                        || window.contains("蛋白质") || window.contains("protein")) {
                    best = i;
                    break;
                }
                from = i + 1;
            }
            if (best >= 0) break;
        }
        if (best < 0) {
            String[] fallback = {"能量", "energy", "每100克", "每 100 克"};
            for (String k : fallback) {
                int i = lower.indexOf(k);
                if (i >= 0) { best = i; break; }
            }
        }
        if (best < 0) return text.substring(0, 12000);
        int start = Math.max(0, best - 1500);
        int end = Math.min(text.length(), best + 9500);
        return text.substring(start, end);
    }

    private String decodeBody(byte[] body, int len, String contentType) {
        String cs = null;
        int idx = contentType.toLowerCase().indexOf("charset=");
        if (idx >= 0) {
            cs = contentType.substring(idx + 8).split("[;\\s]")[0].replace("\"", "").trim();
        }
        if (cs == null) {
            String head = new String(body, 0, Math.min(len, 4096), StandardCharsets.ISO_8859_1).toLowerCase();
            int mi = head.indexOf("charset=");
            if (mi >= 0) {
                cs = head.substring(mi + 8).replace("\"", "").replace("'", "").split("[;\\s>/]")[0].trim();
            }
        }
        Charset charset = StandardCharsets.UTF_8;
        try {
            if (cs != null && !cs.isBlank()) charset = Charset.forName(cs);
        } catch (Exception ignored) { }
        return new String(body, 0, len, charset);
    }

    private String htmlToText(String html) {
        String s = html.replaceAll("(?is)<script[^>]*>.*?</script>", " ")
                .replaceAll("(?is)<style[^>]*>.*?</style>", " ")
                .replaceAll("(?is)<noscript[^>]*>.*?</noscript>", " ")
                .replaceAll("(?s)<!--.*?-->", " ")
                .replaceAll("(?is)<[^>]+>", " ")
                .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
                .replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'");
        s = s.replaceAll("\\s+", " ").trim();
        return s.length() > 150_000 ? s.substring(0, 150_000) : s;
    }

    /** 只允许访问公网 http/https 地址，避免二维码里藏内网地址被服务端请求 */
    private boolean isPublicHttp(URI uri) {
        try {
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
            if (!scheme.equals("http") && !scheme.equals("https")) return false;
            String host = uri.getHost();
            if (host == null || host.isBlank()) return false;
            String h = host.toLowerCase();
            if (h.equals("localhost") || h.endsWith(".local") || h.endsWith(".internal")) return false;
            for (InetAddress addr : InetAddress.getAllByName(host)) {
                if (addr.isAnyLocalAddress() || addr.isLoopbackAddress() || addr.isLinkLocalAddress()
                        || addr.isSiteLocalAddress() || addr.isMulticastAddress()) return false;
                byte[] b = addr.getAddress();
                if (b.length == 16 && (b[0] & 0xfe) == 0xfc) return false; // IPv6 唯一本地地址
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ---------------------------------------------------------------------

    private synchronized void saveCache(String code, String type, String name, String source,
                                        Double calories, Double protein, Double fat, Double carbs, Double fiber) {
        try {
            ProductCache p = cacheRepo.findByCode(code).orElseGet(ProductCache::new);
            p.setCode(code);
            p.setCodeType(type);
            p.setName(name);
            p.setSource(source);
            p.setCalories(calories);
            p.setProtein(protein);
            p.setFat(fat);
            p.setCarbs(carbs);
            p.setFiber(fiber);
            if (p.getCreatedAt() == null) p.setCreatedAt(LocalDateTime.now());
            cacheRepo.save(p);
        } catch (Exception ignored) { }
    }

    private Map<String, Object> found(String code, String type, String source, String name, double amount, String unit,
                                      Double calories, Double protein, Double fat, Double carbs, Double fiber) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("name", name);
        item.put("amount", amount);
        item.put("unit", unit);
        item.put("calories", round(nvl(calories)));
        item.put("protein", round(nvl(protein)));
        item.put("fat", round(nvl(fat)));
        item.put("carbs", round(nvl(carbs)));
        item.put("fiber", round(nvl(fiber)));
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("found", true);
        res.put("code", code);
        res.put("type", type);
        res.put("source", source);
        res.put("name", name);
        res.put("item", item);
        return res;
    }

    private Map<String, Object> notFound(String code, String type, String message) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("found", false);
        res.put("code", code);
        res.put("type", type);
        res.put("message", message);
        return res;
    }

    private String normalize(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.matches("^[\\d\\s-]+$")) s = s.replace(" ", "").replace("-", "");
        return s.length() > 2048 ? s.substring(0, 2048) : s;
    }

    private String classify(String code) {
        if (BARCODE.matcher(code).matches()) return "barcode";
        if (code.startsWith("http://") || code.startsWith("https://")) return "qr";
        return "text";
    }

    private String str(Object o) { return o == null ? "" : String.valueOf(o); }

    private Double toDouble(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.doubleValue();
        try {
            String s = String.valueOf(o).trim();
            if (s.isEmpty()) return null;
            return Double.parseDouble(s);
        } catch (Exception e) {
            return null;
        }
    }

    private double nvl(Double v) { return v == null ? 0 : v; }

    private double round(double v) { return Math.round(v * 10.0) / 10.0; }

    private String firstNonBlank(Object... vals) {
        for (Object v : vals) {
            if (v != null) {
                String s = String.valueOf(v).trim();
                if (!s.isEmpty()) return s;
            }
        }
        return "";
    }

    private String firstBrand(Object brands) {
        if (brands == null) return "";
        String s = String.valueOf(brands).trim();
        if (s.isEmpty()) return "";
        String[] parts = s.split("[,，;；]");
        return parts.length == 0 ? "" : parts[0].trim();
    }

    private static class ProductInfo {
        String name;
        Double calories;
        Double protein;
        Double fat;
        Double carbs;
        Double fiber;
    }
}