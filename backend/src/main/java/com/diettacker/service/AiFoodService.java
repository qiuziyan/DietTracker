package com.diettacker.service;

import com.diettacker.dto.FoodItem;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * AI 食物识别与文字解析。
 * 照片识别与文字解析均走 DeepSeek（deepseek-flash，支持图片+文字输入，OpenAI 兼容接口）。
 * 无 API Key 时照片识别不可用，文字解析降级为内置食物库规则匹配。
 */
@Service
public class AiFoodService {

    private static final Logger log = LoggerFactory.getLogger(AiFoodService.class);

    @Value("${ai.api-key:}")
    private String apiKey;

    @Value("${ai.base-url:https://api.deepseek.com}")
    private String baseUrl;

    @Value("${ai.model:deepseek-flash}")
    private String model;

    public String getModel() { return model; }
    public String getProvider() { return "DeepSeek"; }

    private final FoodLibrary foodLibrary;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    public AiFoodService(FoodLibrary foodLibrary) {
        this.foodLibrary = foodLibrary;
    }

    /** 是否已配置 AI 密钥 */
    public boolean aiEnabled() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** 照片识别食物 */
    public List<FoodItem> recognizeImage(String base64Image) {
        if (!aiEnabled()) {
            throw new IllegalStateException("未配置 DeepSeek API Key，照片识别不可用");
        }
        String prompt = "你是营养师。识别图片中的所有食物，估算每种食物的份量（克/毫升/个/份），"
                + "并给出每项的营养估算。只返回 JSON 数组，不要多余文字。"
                + "格式：[{\"name\":\"食物名\",\"amount\":份量数值,\"unit\":\"克\","
                + "\"calories\":热量,\"protein\":蛋白质克,\"fat\":脂肪克,\"carbs\":碳水克,\"fiber\":纤维克}]";
        String content = callVision(prompt, base64Image);
        return parseFoodJson(content);
    }

    /** 营养标签（营养成分表）识别：读取每 100 克 / 毫升的热量与营养素 */
    public List<FoodItem> recognizeLabel(String base64Image) {
        if (!aiEnabled()) {
            throw new IllegalStateException("未配置 DeepSeek API Key，照片识别不可用");
        }
        String prompt = "这是一张食品包装上的「营养成分表」照片。请读取表中的信息，输出这款商品每 100 克（或每 100 毫升）的营养数值："
                + "商品名称（优先用包装上能看到的品牌+品名，看不到就写「包装食品」）；热量（如果表里写的是千焦 kJ，请除以 4.184 换算成千卡 kcal，并在名称中保留原商品名）；"
                + "蛋白质、脂肪、碳水化合物、膳食纤维，单位均为克。份量固定填 100，单位填「克」。只返回 JSON 数组，不要多余文字。"
                + "格式：[{\"name\":\"商品名\",\"amount\":100,\"unit\":\"克\",\"calories\":热量,\"protein\":蛋白质,\"fat\":脂肪,\"carbs\":碳水,\"fiber\":纤维}]";
        String content = callVision(prompt, base64Image);
        return parseFoodJson(content);
    }

    /** 文字/语音转写内容解析为结构化食物列表 */
    public List<FoodItem> parseText(String text) {
        if (text == null || text.isBlank()) return new ArrayList<>();
        // 优先内置规则
        List<FoodItem> byRule = parseByRule(text);
        if (!byRule.isEmpty() && !aiEnabled()) {
            return byRule;
        }
        if (aiEnabled()) {
            try {
                String prompt = "你是营养师。把下面的饮食描述解析成食物列表，估算每种食物的份量，"
                        + "并给出营养估算。只返回 JSON 数组，不要多余文字。格式同："
                        + "[{\"name\":\"食物名\",\"amount\":份量数值,\"unit\":\"克\","
                        + "\"calories\":热量,\"protein\":蛋白质克,\"fat\":脂肪克,\"carbs\":碳水克,\"fiber\":纤维克}]"
                        + "\n饮食描述：" + text;
                String content = callText(prompt);
                List<FoodItem> parsed = parseFoodJson(content);
                if (!parsed.isEmpty()) return parsed;
            } catch (Exception ignored) {
                // 降级到规则匹配
            }
        }
        return byRule;
    }

    /** 针对单项食物：结合用户补充描述，由 AI 重新估算这一项的份量与营养 */
    public FoodItem recalcItem(Map<String, Object> body) {
        if (!aiEnabled()) {
            throw new IllegalStateException("未配置 DeepSeek API Key，无法问 AI 重算");
        }
        String name = String.valueOf(body.getOrDefault("name", ""));
        double amount = num(body.get("amount"), 100);
        String unit = String.valueOf(body.getOrDefault("unit", "克"));
        String hint = body.get("hint") == null ? "" : String.valueOf(body.get("hint")).trim();
        String prompt = "你是营养师。下面是一项已经估算过营养的食物，用户补充说明了它的做法、份量或配料，"
                + "请结合补充说明重新合理估算这一项的份量和营养："
                + "如果用户说明了实际吃了多少，按用户说的调整份量；如果只是补充做法或配料（如油炸、加了油/糖/酱），保持份量并相应调整营养。"
                + "只返回 JSON 数组，且只包含这一项，不要多余文字。格式：[{\"name\":\"食物名\",\"amount\":份量数值,\"unit\":\"克\","
                + "\"calories\":热量,\"protein\":蛋白质克,\"fat\":脂肪克,\"carbs\":碳水克,\"fiber\":纤维克}]"
                + "\n食物：" + name
                + "\n原估算份量：" + amount + " " + unit
                + "\n原估算营养：热量 " + num(body.get("calories"), 0) + " kcal，蛋白质 " + num(body.get("protein"), 0)
                + " g，脂肪 " + num(body.get("fat"), 0) + " g，碳水 " + num(body.get("carbs"), 0)
                + " g，纤维 " + num(body.get("fiber"), 0) + " g"
                + "\n用户补充说明：" + (hint.isEmpty() ? "（无补充，请按常识复核原估算是否合理）" : hint);
        String content = callText(prompt);
        List<FoodItem> items = parseFoodJson(content);
        if (items.isEmpty()) {
            throw new IllegalStateException("AI 未能给出结果，请补充更具体的描述后重试");
        }
        return items.get(0);
    }

    /** 从二维码页面文字或二维码文本里提取商品营养信息（每 100 克）；提取不到返回 null */
    public FoodItem extractProductFromText(String text) {
        if (!aiEnabled() || text == null || text.isBlank()) return null;
        String clipped = text.length() > 14000 ? text.substring(0, 14000) : text;
        String prompt = "下面是从商品二维码里得到的文字（可能是商品详情网页的文字，也可能只是条码内容或一段文本）。"
                + "请判断其中是否包含某款食品/饮料的商品信息与营养成分；如果有，提取商品名称和每 100 克（或每 100 毫升）的热量、蛋白质、脂肪、碳水、膳食纤维。"
                + "如果给出了营养成分表但单位不是每 100 克，请换算为每 100 克；如果只有每份的信息且没有份量，按原值给出。"
                + "如果文字里没有明确的商品营养信息，不要猜测，直接返回 {\"found\":false}。"
                + "只返回一个 JSON 对象，不要多余文字，格式："
                + "{\"found\":true,\"name\":\"商品名（品牌+品名）\",\"calories\":每100克热量kcal,\"protein\":蛋白质克,\"fat\":脂肪克,\"carbs\":碳水克,\"fiber\":纤维克}";
        try {
            String content = callText(prompt + "\n文字内容：\n" + clipped);
            log.info("extractProductFromText reply: {}", content == null ? "null" : content.substring(0, Math.min(300, content.length())));
            Map<String, Object> m = parseJsonObject(content);
            if (m == null) return null;
            Object found = m.get("found");
            if (found != null && !Boolean.TRUE.equals(found) && !"true".equalsIgnoreCase(String.valueOf(found))) return null;
            String name = m.get("name") == null ? "" : String.valueOf(m.get("name")).trim();
            Double calories = toDouble(m.get("calories"));
            if (name.isBlank() || calories == null || calories <= 0) return null;
            return new FoodItem(name, 100.0, "克", round(calories),
                    round(nvl(toDouble(m.get("protein")))), round(nvl(toDouble(m.get("fat")))),
                    round(nvl(toDouble(m.get("carbs")))), round(nvl(toDouble(m.get("fiber")))));
        } catch (Exception e) {
            log.warn("extractProductFromText failed: {}", e.toString());
            return null;
        }
    }

    private Map<String, Object> parseJsonObject(String content) {
        try {
            int s = content.indexOf('{');
            int e = content.lastIndexOf('}');
            if (s < 0 || e <= s) return null;
            return mapper.readValue(content.substring(s, e + 1), new TypeReference<>() {});
        } catch (Exception e) {
            return null;
        }
    }

    private double nvl(Double v) { return v == null ? 0 : v; }

    private double num(Object o, double def) {
        Double d = toDouble(o);
        return d == null ? def : d;
    }

    /** 内置规则：食物库关键词 + 简单数量解析 */
    private List<FoodItem> parseByRule(String text) {
        List<FoodItem> items = new ArrayList<>();
        for (Map.Entry<String, double[]> e : foodLibrary.FOODS.entrySet()) {
            if (text.contains(e.getKey())) {
                double amount = extractAmount(text, e.getKey());
                double[] per100 = e.getValue();
                items.add(toItem(e.getKey(), amount, "克", per100));
            }
        }
        return items;
    }

    /** 提取食物名前的数量（默认 100 克） */
    private double extractAmount(String text, String food) {
        int idx = text.indexOf(food);
        if (idx <= 0) return 100;
        String before = text.substring(0, idx);
        // 匹配末尾的数字（含小数、中文数字）
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("([0-9]+(?:\\.[0-9]+)?|半|一|两|二|三|四|五|六|七|八|九|十)\\s*([克gG]|毫升|ml|个|只|片|份|碗|杯|根|串)?\\s*$")
                .matcher(before.trim());
        if (m.find()) {
            String num = m.group(1);
            String unit = m.group(2);
            double n = chineseToNum(num);
            if (unit == null) return n; // 无单位默认按"个/份"
            if (unit.matches("克|g|G|毫升|ml")) return n;
            if (unit.matches("个|只|片|根|串")) {
                // 常见单份重量估算
                return singleWeight(food) * n;
            }
            if (unit.matches("碗|杯|份")) return singleWeight(food) * n;
        }
        return 100;
    }

    private double chineseToNum(String s) {
        return switch (s) {
            case "半" -> 0.5;
            case "一" -> 1;
            case "两", "二" -> 2;
            case "三" -> 3;
            case "四" -> 4;
            case "五" -> 5;
            case "六" -> 6;
            case "七" -> 7;
            case "八" -> 8;
            case "九" -> 9;
            case "十" -> 10;
            default -> Double.parseDouble(s);
        };
    }

    /** 常见单份重量估算（克） */
    private double singleWeight(String food) {
        return switch (food) {
            case "鸡蛋" -> 60;
            case "馒头" -> 100;
            case "包子", "饺子" -> 80;
            case "米饭" -> 200; // 一碗
            case "苹果", "橙子" -> 200;
            case "香蕉" -> 120;
            default -> 100;
        };
    }

    private FoodItem toItem(String name, double amount, String unit, double[] per100) {
        double factor = amount / 100.0;
        return new FoodItem(name, round(amount), unit,
                round(per100[0] * factor), round(per100[1] * factor),
                round(per100[2] * factor), round(per100[3] * factor),
                round(per100[4] * factor));
    }

    /** 调用视觉模型 */
    private String callVision(String prompt, String base64Image) {
        return callLlm(model, prompt, base64Image);
    }

    /** 调用文本模型（同一模型 deepseek-flash） */
    private String callText(String prompt) {
        return callLlm(model, prompt, null);
    }

    private String callLlm(String modelName, String prompt, String base64Image) {
        try {
            String body;
            if (base64Image != null) {
                body = "{\"model\":\"" + modelName + "\",\"messages\":[{\"role\":\"user\",\"content\":["
                        + "{\"type\":\"text\",\"text\":" + json(prompt) + "},"
                        + "{\"type\":\"image_url\",\"image_url\":{\"url\":\"data:image/jpeg;base64," + base64Image + "\"}}"
                        + "]}]}";
            } else {
                body = "{\"model\":\"" + modelName + "\",\"messages\":[{\"role\":\"user\",\"content\":"
                        + json(prompt) + "}]}";
            }
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .timeout(Duration.ofSeconds(90))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                String snippet = resp.body() == null ? "" : resp.body().substring(0, Math.min(200, resp.body().length()));
                throw new IllegalStateException("DeepSeek 调用失败: HTTP " + resp.statusCode() + " " + snippet);
            }
            Map<String, Object> root = mapper.readValue(resp.body(), new TypeReference<>() {});
            List<Map<String, Object>> choices = (List<Map<String, Object>>) root.get("choices");
            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
            String content = String.valueOf(message.get("content"));
            // 去掉 <think>...</think> 推理段（如模型返回）
            content = content.replaceAll("(?s)<think>.*?</think>", "");
            return content;
        } catch (Exception e) {
            throw new IllegalStateException("AI 识别失败: " + e.getMessage(), e);
        }
    }

    private List<FoodItem> parseFoodJson(String content) {
        try {
            String json = extractJsonArray(content);
            List<Map<String, Object>> list = mapper.readValue(json, new TypeReference<>() {});
            List<FoodItem> items = new ArrayList<>();
            for (Map<String, Object> m : list) {
                FoodItem item = new FoodItem();
                item.setName(String.valueOf(m.getOrDefault("name", "")));
                item.setAmount(toDouble(m.get("amount")));
                item.setUnit(String.valueOf(m.getOrDefault("unit", "克")));
                item.setCalories(toDouble(m.get("calories")));
                item.setProtein(toDouble(m.get("protein")));
                item.setFat(toDouble(m.get("fat")));
                item.setCarbs(toDouble(m.get("carbs")));
                item.setFiber(toDouble(m.get("fiber")));
                if (!item.getName().isBlank() && item.getCalories() != null) {
                    items.add(item);
                }
            }
            return items;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private String extractJsonArray(String content) {
        int s = content.indexOf('[');
        int e = content.lastIndexOf(']');
        if (s >= 0 && e > s) return content.substring(s, e + 1);
        return "[]";
    }

    private Double toDouble(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.doubleValue();
        try {
            return Double.parseDouble(String.valueOf(o));
        } catch (Exception e) {
            return null;
        }
    }

    private String json(String s) {
        try {
            return mapper.writeValueAsString(s);
        } catch (Exception e) {
            return "\"" + s + "\"";
        }
    }

    private double round(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
