package com.diettacker.service;

import com.diettacker.dto.FoodItem;
import com.diettacker.dto.RecognizeResult;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 食物识别与文字解析。
 * 照片识别走独立视觉模型（默认通义千问 qwen3.8-max，OpenAI 兼容接口，阿里云百炼）；
 * 文字解析走 DeepSeek（deepseek-flash）。
 * 视觉模型（qwen3.8-max）负责认菜、估份量，并直接给出整份热量与营养素（区分生/熟、带皮/去皮、肥/瘦、做法用油）；
 * 标准食物成分表作为 AI 字段缺失时的兜底和状态参考，不再强制覆盖 AI 的营养结果。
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

    @Value("${ai.vision.api-key:}")
    private String visionApiKey;

    @Value("${ai.vision.base-url:https://dashscope.aliyuncs.com/compatible-mode/v1}")
    private String visionBaseUrl;

    @Value("${ai.vision.model:qwen3.8-max}")
    private String visionModel;

    public String getModel() { return model; }
    public String getProvider() { return "DeepSeek"; }
    public String getVisionModel() { return visionModel; }
    public String getVisionProvider() { return "通义千问"; }
    public boolean isVisionEnabled() { return visionApiKey != null && !visionApiKey.isBlank(); }

    private final FoodLibrary foodLibrary;
    private final FoodCompositionTable foodTable;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    public AiFoodService(FoodLibrary foodLibrary, FoodCompositionTable foodTable) {
        this.foodLibrary = foodLibrary;
        this.foodTable = foodTable;
    }

    /** 是否已配置文本 AI 密钥 */
    public boolean aiEnabled() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** 是否具备视觉识别能力（独立视觉模型，或降级用 DeepSeek 视觉） */
    public boolean visionAvailable() {
        return isVisionEnabled() || aiEnabled();
    }

    /** 单个食物条目的字段说明（数组格式与对象格式共用） */
    private static final String ITEM_FIELDS = "{\"name\":\"常见中文名（必须体现生/熟、带皮/去皮、肥/瘦等状态与做法，如 去皮熟鸡腿肉、生瘦牛肉）\","
            + "\"food\":\"最接近的标准食材名（明确状态，如 米饭/生去皮鸡腿肉/熟去皮鸡胸肉/瘦猪肉/五花肉/油麦菜/番茄炒蛋）\","
            + "\"grams\":实际可食部分估算重量克数,"
            + "\"cooking\":\"做法：蒸/煮/炖/卤/烤/凉拌/清炒/红烧/油炸/煎/汤/其他\","
            + "\"oilGrams\":额外吃进去的烹调油克数,"
            + "\"confidence\":\"high/medium/low\","
            + "\"calories\":整份热量kcal,\"protein\":整份蛋白质克,\"fat\":整份脂肪克,\"carbs\":整份碳水克,\"fiber\":整份膳食纤维克}";

    /** 识别提示词中的统一输出格式说明（仅返回 JSON 数组） */
    private static final String ITEM_FORMAT = "只返回 JSON 数组，不要任何多余文字。每项字段：" + ITEM_FIELDS;

    /** 常见食物状态参考值（每100g可食部，kcal/蛋白/脂肪/碳水），用于给模型校准量级，模型可按实际菜品调整 */
    private static final String STATE_GUIDE = "常见食物状态参考（每100g可食部，热量/蛋白/脂肪/碳水）：\n"
            + "- 鸡肉：生鸡肉带皮均值约167kcal/19.3/9.4；生带皮鸡腿约181/16/13；生去皮鸡腿肉约121/19.7/4.5；生去皮鸡胸肉约120/22.5/2.6；熟带皮鸡肉约223/23.3/13.4；熟去皮鸡肉（蒸煮/烤）约167/25/7.4；熟去皮鸡胸肉约165/31/3.6；熟去皮鸡腿肉约179/24.8/8.2；\n"
            + "- 猪肉/牛羊肉：生瘦猪肉约143/20.3/6.2；生五花肉约395/13.6/37；生瘦牛肉约125/20.2/4.2；生瘦羊肉约203/19/14.1；\n"
            + "- 主食：生大米约346/7.4/0.8/77.9；熟米饭约116/2.6/0.3/25.9；干面条约348/10.1/0.7/76；煮面条约110/3.9/0.4/22.8；\n"
            + "- 蛋奶豆：生鸡蛋约144/13.3/8.8/2.8；水煮蛋约143/12.6/9.5/1；全脂牛奶约66/3.3/3.6/4.9；脱脂牛奶约35/3.4/0.3/5.0；低脂牛奶约45/3.5/1.5/5.0；北豆腐约98/12.2/4.8/1.5；内酯豆腐约50/5.0/1.9/3.3。\n"
            + "必须区分生/熟、带皮/去皮、肥/瘦、全脂/脱脂、干/湿（煮熟）状态；油炸、煎、炒、红烧等做法要把额外烹调油计入整份热量和脂肪，蒸煮不额外加油。";

    private static final String IMAGE_PROMPT = "你是严谨的营养识别助手。看图识别食物、估算可食部重量，并直接给出整份热量和营养素。要求：\n"
            + "1. 列出画面中所有食物；混合菜拆成主要组成（盖浇饭拆成米饭+浇头；麻辣烫拆成各食材），明显会喝掉的汤汁也算；\n"
            + "2. name 写常见中文名，尽量具体，必须体现生/熟、带皮/去皮、肥/瘦等状态与做法（如图中明显去了皮的鸡腿写成「去皮鸡腿肉」或「熟去皮鸡腿肉」，不能只写「鸡腿」）；food 写最接近的标准食材名；\n"
            + "3. grams 是实际可食部分重量（克），结合餐盘、碗、筷子、一次性餐盒等参照物估算，不确定时给合理中等值；\n"
            + "4. cooking 写做法；\n"
            + "5. oilGrams 只估算额外加入并吃进去的烹调油：蒸/煮/炖/卤/烤/凉拌/汤=0，清炒=5~10，红烧/干煸=10~15，油炸/干锅=15~25；\n"
            + "6. confidence 按识别把握程度填 high/medium/low；\n"
            + "7. calories/protein/fat/carbs/fiber 必须填整份的估算值，热量应与蛋白质×4 + 碳水×4 + 脂肪×9 大致一致，并按做法计入烹调油。\n"
            + STATE_GUIDE + "\n"
            + "输出：只返回一个 JSON 对象，不要任何多余文字，格式："
            + "{\"analysis\":\"用 1~3 句中文向用户说明本次分析：识别到哪些食物、份量/做法/用油是怎么判断的、是否采纳了用户备注（无备注时说明主要依据），以及哪些地方建议核对\","
            + "\"items\":[每项字段：" + ITEM_FIELDS + "]}\n"
            + "示例：{\"analysis\":\"识别到米饭约 180 克（按普通饭碗估算，蒸制未额外加油）、卤鸡腿 1 只（带皮）。若实际去皮或份量不同，可修改备注后重新分析。\","
            + "\"items\":[{\"name\":\"米饭\",\"food\":\"米饭\",\"grams\":180,\"cooking\":\"蒸\",\"oilGrams\":0,\"confidence\":\"high\",\"calories\":209,\"protein\":4.7,\"fat\":0.5,\"carbs\":46.6,\"fiber\":0.5}]}";

    private static final String TEXT_PROMPT = "你是严谨的营养识别助手。把下面的饮食描述解析成食物列表、估算可食部重量，并直接给出整份热量和营养素。要求：\n"
            + "1. 描述里的每种食物单独列出；混合菜（盖浇饭、麻辣烫等）拆成主要组成；\n"
            + "2. 常见份量换算：一碗米饭约 200g，一碗粥约 300g，一个鸡蛋约 50g，一个普通包子约 80g，一个苹果约 200g，一杯牛奶约 250ml；用户明确说克数/个数时按用户说的估算；\n"
            + "3. name 写常见中文名，必须体现用户说的状态与做法（生/熟、带皮/去皮、肥/瘦等）；用户说「去皮鸡腿」必须写「去皮鸡腿肉」或「熟去皮鸡腿肉」，不能写「鸡腿」；food 写最接近的标准食材名；\n"
            + "4. cooking 写做法（未说明按最常见做法）；\n"
            + "5. oilGrams 只估算额外烹调油：蒸/煮/炖/卤/烤/凉拌/汤=0，清炒=5~10，红烧/干煸=10~15，油炸/干锅=15~25；\n"
            + "6. confidence 按描述明确程度填 high/medium/low；\n"
            + "7. calories/protein/fat/carbs/fiber 必须填整份的估算值，热量应与三大营养素大致一致，并按做法计入烹调油。\n"
            + STATE_GUIDE + "\n" + ITEM_FORMAT + "\n饮食描述：";

    /**
     * 照片识别食物：视觉模型看图识别，并结合用户备注（做法、份量、吃了多少等）估算。
     * 返回食物列表 + AI 的文字分析说明；同一张照片可修改备注后反复调用重新分析。
     */
    public RecognizeResult recognizeImage(String base64Image, String mimeType, String note) {
        if (!visionAvailable()) {
            throw new IllegalStateException("未配置视觉模型 API Key，照片识别不可用");
        }
        String cleanNote = note == null ? "" : note.trim();
        if (cleanNote.length() > 300) cleanNote = cleanNote.substring(0, 300);
        StringBuilder prompt = new StringBuilder(IMAGE_PROMPT);
        if (!cleanNote.isEmpty()) {
            prompt.append("\n\n用户补充备注（必须结合备注修正识别结果；备注与画面有出入时以备注为准，例如「只吃了一半」就把 grams 和营养按实际吃掉的量计算，"
                    + "备注提到油炸/水煮/去皮/加酱等要相应调整做法、油量和营养）：").append(cleanNote);
        } else {
            prompt.append("\n\n用户补充备注：（无，请按画面本身合理估算）");
        }
        String content = callVision(prompt.toString(), base64Image, mimeType);
        return parseRecognizeResult(content, cleanNote);
    }

    /** 解析视觉模型返回的 { analysis, items } 对象；兼容模型只返回数组或带前后说明文字的情况 */
    private RecognizeResult parseRecognizeResult(String content, String note) {
        Map<String, Object> obj = parseJsonObject(content);
        String analysis = "";
        List<Map<String, Object>> raw;
        if (obj != null && (obj.get("items") instanceof List || obj.containsKey("analysis"))) {
            raw = new ArrayList<>();
            Object itemsObj = obj.get("items");
            if (itemsObj instanceof List<?> list) {
                for (Object o : list) {
                    if (o instanceof Map<?, ?> mm) {
                        Map<String, Object> m = new LinkedHashMap<>();
                        for (Map.Entry<?, ?> e : mm.entrySet()) m.put(String.valueOf(e.getKey()), e.getValue());
                        raw.add(m);
                    }
                }
            }
            analysis = str(obj.get("analysis"));
        } else {
            raw = parseJsonArrayMaps(content);
        }
        applySkinlessHint(raw, note);
        List<FoodItem> items = groundItems(raw);
        if (analysis.isBlank() && !items.isEmpty()) {
            double total = items.stream().mapToDouble(i -> nvl(i.getCalories())).sum();
            analysis = "识别到 " + items.size() + " 项食物，共约 " + Math.round(total) + " kcal。如份量或做法有出入，可修改备注后重新分析。";
        }
        return new RecognizeResult(items, analysis);
    }

    /** 营养标签（营养成分表）识别：读取每 100 克 / 毫升的热量与营养素（按标签原值，不走成分表） */
    public List<FoodItem> recognizeLabel(String base64Image, String mimeType) {
        if (!visionAvailable()) {
            throw new IllegalStateException("未配置视觉模型 API Key，照片识别不可用");
        }
        String prompt = "这是一张食品包装上的「营养成分表」照片。请仔细读取表中的信息，输出这款商品每 100 克（或每 100 毫升）的营养数值："
                + "商品名称（优先用包装上能看到的品牌+品名，看不到就写「包装食品」）；热量（如果表里写的是千焦 kJ，请除以 4.184 换算成千卡 kcal，并在名称中保留原商品名）；"
                + "蛋白质、脂肪、碳水化合物、膳食纤维，单位均为克。份量固定填 100，单位填「克」。只返回 JSON 数组，不要多余文字。"
                + "格式：[{\"name\":\"商品名\",\"amount\":100,\"unit\":\"克\",\"calories\":热量,\"protein\":蛋白质,\"fat\":脂肪,\"carbs\":碳水,\"fiber\":纤维}]";
        String content = callVision(prompt, base64Image, mimeType);
        List<FoodItem> items = parseFoodJson(content);
        for (FoodItem it : items) it.setSource("label");
        return items;
    }

    /** 文字/语音转写内容解析：先按标准食物成分表逐项匹配，全部命中直接返回；有未命中项才调用 AI */
    public List<FoodItem> parseText(String text) {
        if (text == null || text.isBlank()) return new ArrayList<>();
        List<FoodItem> byTable = parseTextByTable(text);
        if (byTable != null && !byTable.isEmpty()) return byTable;
        if (aiEnabled()) {
            try {
                String content = callText(TEXT_PROMPT + text);
                List<Map<String, Object>> raw = parseJsonArrayMaps(content);
                applySkinlessHint(raw, text);
                List<FoodItem> parsed = groundItems(raw);
                if (!parsed.isEmpty()) return parsed;
            } catch (Exception e) {
                log.warn("parseText AI 解析失败，降级规则匹配: {}", e.toString());
            }
        }
        return parseByRule(text);
    }

    /**
     * 文字按标准食物成分表逐段匹配：按标点切成若干食物片段，每段都命中成分表才返回结果（全部走表、不调 AI）；
     * 只要有片段未命中就返回 null，由调用方整体交给 AI 解析。
     */
    private List<FoodItem> parseTextByTable(String text) {
        String[] parts = text.split("[，,、；;。+＋\\n]|(?:还有|以及|加上|另外|配着|再吃|和|与|跟)");
        List<FoodItem> items = new ArrayList<>();
        boolean any = false;
        for (String rawPart : parts) {
            String part = rawPart == null ? "" : rawPart.trim();
            if (part.isEmpty()) continue;
            any = true;
            FoodCompositionTable.Match match = foodTable.match(part);
            if (match == null || match.entry == null) return null; // 有未命中项，整句交给 AI
            FoodCompositionTable.Entry e = match.entry;
            double grams = extractSegmentAmount(part, e.name);
            grams = clamp(grams, 1, 3000);
            String cooking = detectCooking(part);
            double oilGrams = effectiveOil(cooking, 0);
            double factor = grams / 100.0;
            double protein = e.protein * factor;
            double fat = e.fat * factor;
            double carbs = e.carbs * factor;
            double fiber = e.fiber * factor;
            if (!e.dish && oilGrams > 0) fat += oilGrams * 0.999;
            double kcal = protein * 4 + carbs * 4 + fat * 9;

            FoodItem it = new FoodItem();
            it.setName(displayName(part, e.name));
            it.setAmount(round(grams));
            it.setUnit("克");
            it.setCalories(round(kcal));
            it.setProtein(round(protein));
            it.setFat(round(fat));
            it.setCarbs(round(carbs));
            it.setFiber(round(fiber));
            it.setSource("table");
            it.setMatchedName(e.name);
            it.setConfidence("high");
            items.add(it);
        }
        return any ? items : null;
    }

    /** 提取数量后去掉前缀，生成简洁展示名（已改为直接使用标准条目名，此方法保留作扩展） */
    private String displayName(String part, String fallback) {
        // 去掉数量与连接词，保留用户描述里的食物/做法部分作为展示名
        String s = part.replaceAll("^\\s*(?:[0-9]+(?:\\.[0-9]+)?|半|一|两|二|三|四|五|六|七|八|九|十)\\s*(?:克|g|G|千克|kg|毫升|ml|个|只|片|份|碗|杯|根|串|包|袋|瓶|罐)?\\s*", "").trim();
        s = s.replaceAll("^(的|吃了|吃了点|吃|还有|另外|再来|来点|来)+", "").trim();
        return s.isEmpty() ? fallback : s;
    }

    /** 从单个食物片段里提取数量并换算成克数；支持 200克/200g、半碗、两个、一包 等 */
    private double extractSegmentAmount(String part, String foodName) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("([0-9]+(?:\\.[0-9]+)?)\\s*(千克|kg|克|g|G|毫升|ml|个|只|片|份|碗|杯|根|串|包|袋|瓶|罐)?|([半一两二三四五六七八九十]+)\\s*(千克|kg|克|g|G|毫升|ml|个|只|片|份|碗|杯|根|串|包|袋|瓶|罐)")
                .matcher(part);
        String num = null, unit = null;
        while (m.find()) {
            if (m.group(1) != null) {
                num = m.group(1);
                unit = m.group(2);
            } else {
                num = m.group(3);
                unit = m.group(4);
            }
            break; // 取片段中第一个明确数量词（如「200克水煮的去皮鸡腿肉」的 200克、「一碗米饭」的一碗）
        }
        if (num == null) return 100;
        double n = chineseToNum(num);
        if (unit == null) return num.matches("[0-9.]+") ? n : n * singleWeight(foodName); // 纯数字按克
        if (unit.matches("千克|kg")) return n * 1000;
        if (unit.matches("克|g|G|毫升|ml")) return n;
        return singleWeight(foodName) * n;
    }

    private String detectCooking(String s) {
        String[] keys = {"油炸", "炸", "煎", "清炒", "炒", "红烧", "干煸", "干锅", "蒸", "煮", "炖", "卤", "烤", "凉拌", "白灼", "焯", "汤"};
        for (String k : keys) if (s.contains(k)) return k;
        return "其他";
    }

    /** 针对单项食物：结合用户补充描述，由 AI 重新估算这一项的份量、做法与营养 */
    public FoodItem recalcItem(Map<String, Object> body) {
        if (!aiEnabled()) {
            throw new IllegalStateException("未配置 AI API Key，无法问 AI 重算");
        }
        String name = String.valueOf(body.getOrDefault("name", ""));
        double amount = num(body.get("amount"), 100);
        String unit = String.valueOf(body.getOrDefault("unit", "克"));
        String hint = body.get("hint") == null ? "" : String.valueOf(body.get("hint")).trim();
        String prompt = "你是严谨的营养识别助手。下面是一项已经估算过营养的食物，用户补充说明了它的做法、份量、生熟或配料，"
                + "请结合补充说明重新合理估算这一项的份量和做法，并直接给出重算后的整份热量和营养素："
                + "如果用户说明了实际吃了多少，按用户说的调整 grams；如果补充了做法或配料（如油炸、水煮、去皮、加了油/糖/酱），相应调整 cooking、oilGrams 以及营养数值。\n"
                + "若用户补充了「去皮/不吃皮」或「带皮」或「煮熟/生的」，name 与 food 必须相应体现（如 熟去皮鸡腿肉、生去皮鸡腿肉、带皮鸡腿），不能沿用原菜名。\n"
                + "营养必须按整份给出，热量与蛋白质×4 + 碳水×4 + 脂肪×9 大致一致。\n"
                + STATE_GUIDE
                + "\n" + ITEM_FORMAT
                + "\n食物：" + name
                + "\n原估算份量：" + amount + " " + unit
                + "\n原估算营养：热量 " + num(body.get("calories"), 0) + " kcal，蛋白质 " + num(body.get("protein"), 0)
                + " g，脂肪 " + num(body.get("fat"), 0) + " g，碳水 " + num(body.get("carbs"), 0)
                + " g，纤维 " + num(body.get("fiber"), 0) + " g"
                + "\n用户补充说明：" + (hint.isEmpty() ? "（无补充，请按常识复核原估算是否合理）" : hint);
        String content = callText(prompt);
        List<Map<String, Object>> raw = parseJsonArrayMaps(content);
        applySkinlessHint(raw, hint);
        List<FoodItem> items = groundItems(raw);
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
            FoodItem it = new FoodItem(name, 100.0, "克", round(calories),
                    round(nvl(toDouble(m.get("protein")))), round(nvl(toDouble(m.get("fat")))),
                    round(nvl(toDouble(m.get("carbs")))), round(nvl(toDouble(m.get("fiber")))));
            it.setSource("ai");
            return it;
        } catch (Exception e) {
            log.warn("extractProductFromText failed: {}", e.toString());
            return null;
        }
    }

    // ------------------------------------------------------------------
    // 标准食物成分表换算
    // ------------------------------------------------------------------

    /**
     * 把模型输出的「菜名 + 克数 + 做法 + 烹调油」换算为带营养的食物项。
     * 命中成分表：营养完全由成分表计算（蛋白×4 + 碳水×4 + 脂肪×9），并加上烹调油；否则采用模型兜底估算。
     */
    private List<FoodItem> groundItems(List<Map<String, Object>> raw) {
        List<FoodItem> items = new ArrayList<>();
        for (Map<String, Object> m : raw) {
            String name = str(m.get("name"));
            String food = str(m.get("food"));
            if (name.isBlank()) name = food;
            if (name.isBlank()) continue;

            double grams = num(m.get("grams"), -1);
            if (grams <= 0) grams = num(m.get("amount"), 100);
            grams = clamp(grams, 1, 3000);
            String cooking = str(m.get("cooking"));
            String confidence = normalizeConfidence(str(m.get("confidence")));
            double oilGrams = effectiveOil(cooking, num(m.get("oilGrams"), 0));

            // 营养由 AI 直接判断：AI 给出了完整营养时保留其数值；只有字段缺失/无效时才用成分表兜底
            double aiKcal = num(m.get("calories"), -1);
            double aiProtein = num(m.get("protein"), -1);
            double aiFat = num(m.get("fat"), -1);
            double aiCarbs = num(m.get("carbs"), -1);
            double aiFiber = Math.max(0, num(m.get("fiber"), 0));
            boolean aiComplete = aiKcal > 0 && aiProtein >= 0 && aiFat >= 0 && aiCarbs >= 0
                    && (aiProtein + aiFat + aiCarbs > 0 || aiKcal > 0);

            FoodItem item = new FoodItem();
            item.setName(name);
            item.setAmount(round(grams));
            item.setUnit("克");
            item.setConfidence(confidence);

            if (aiComplete) {
                item.setCalories(round(aiKcal));
                item.setProtein(round(aiProtein));
                item.setFat(round(aiFat));
                item.setCarbs(round(aiCarbs));
                item.setFiber(round(aiFiber));
                item.setSource("ai");
            } else {
                // AI 字段缺失时兜底：按标准成分表换算（明确区分生熟/带皮/肥瘦状态）
                String lookup = (food + " " + name).trim();
                FoodCompositionTable.Match match = foodTable.match(lookup);
                if (match != null && match.entry != null) {
                    FoodCompositionTable.Entry e = match.entry;
                    double factor = grams / 100.0;
                    double protein = e.protein * factor;
                    double fat = e.fat * factor;
                    double carbs = e.carbs * factor;
                    double fiber = e.fiber * factor;
                    if (!e.dish && oilGrams > 0) fat += oilGrams * 0.999;
                    double kcal = protein * 4 + carbs * 4 + fat * 9;
                    item.setCalories(round(kcal));
                    item.setProtein(round(protein));
                    item.setFat(round(fat));
                    item.setCarbs(round(carbs));
                    item.setFiber(round(fiber));
                    item.setSource("table");
                    item.setMatchedName(e.name);
                } else {
                    double protein = Math.max(0, aiProtein);
                    double fat = Math.max(0, aiFat);
                    double carbs = Math.max(0, aiCarbs);
                    double kcal = aiKcal > 0 ? aiKcal : protein * 4 + carbs * 4 + fat * 9;
                    if (kcal <= 0) continue;
                    item.setCalories(round(kcal));
                    item.setProtein(round(protein));
                    item.setFat(round(fat));
                    item.setCarbs(round(carbs));
                    item.setFiber(round(aiFiber));
                    item.setSource("ai");
                }
            }
            items.add(item);
        }
        return items;
    }

    /** 用户明确说「去皮/不吃皮」时，强制把鸡腿类条目的标准名改为「去皮鸡腿肉」，避免模型沿用带皮条目 */
    private void applySkinlessHint(List<Map<String, Object>> raw, String hint) {
        if (hint == null || !hint.matches(".*(去皮|去了皮|去皮的|不吃皮|去鸡皮).*")) return;
        for (Map<String, Object> m : raw) {
            String nm = str(m.get("name"));
            String fd = str(m.get("food"));
            if ((nm.contains("鸡腿") || fd.contains("鸡腿")) && !fd.contains("去皮")) {
                m.put("food", "去皮鸡腿肉");
                if (!nm.contains("去皮")) m.put("name", "去皮鸡腿肉");
            }
        }
    }

    /** 根据做法校正烹调油估算：蒸煮类强制 0，油炸/煎/炒 给出保底值 */
    private double effectiveOil(String cooking, double oil) {
        String c = cooking == null ? "" : cooking;
        if (c.matches(".*(蒸|煮|炖|卤|烤|凉拌|汤|白灼|焯|微波|生).*")) return 0;
        if (c.contains("炸") || c.contains("干锅")) return clamp(Math.max(oil, 10), 0, 40);
        if (c.contains("煎")) return clamp(Math.max(oil, 3), 0, 40);
        if (c.contains("炒") || c.contains("红烧") || c.contains("干煸")) return clamp(Math.max(oil, 6), 0, 40);
        return clamp(oil, 0, 40);
    }

    private String normalizeConfidence(String c) {
        String t = c == null ? "" : c.trim().toLowerCase();
        if (t.contains("high") || t.contains("高")) return "high";
        if (t.contains("low") || t.contains("低")) return "low";
        return "medium";
    }

    private String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private double clamp(double v, double min, double max) {
        if (Double.isNaN(v)) return min;
        return Math.max(min, Math.min(max, v));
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

    /** 内置规则：食物库关键词 + 简单数量解析（AI 不可用时的兜底） */
    private List<FoodItem> parseByRule(String text) {
        List<FoodItem> items = new ArrayList<>();
        for (Map.Entry<String, double[]> e : foodLibrary.FOODS.entrySet()) {
            if (text.contains(e.getKey())) {
                double amount = extractAmount(text, e.getKey());
                double[] per100 = e.getValue();
                FoodItem it = toItem(e.getKey(), amount, "克", per100);
                it.setSource("rule");
                items.add(it);
            }
        }
        return items;
    }

    /** 提取食物名前的数量（默认 100 克） */
    private double extractAmount(String text, String food) {
        int idx = text.indexOf(food);
        if (idx <= 0) return 100;
        String before = text.substring(0, idx);
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("([0-9]+(?:\\.[0-9]+)?|半|一|两|二|三|四|五|六|七|八|九|十)\\s*([克gG]|毫升|ml|个|只|片|份|碗|杯|根|串)?\\s*$")
                .matcher(before.trim());
        if (m.find()) {
            String num = m.group(1);
            String unit = m.group(2);
            double n = chineseToNum(num);
            if (unit == null) return n;
            if (unit.matches("克|g|G|毫升|ml")) return n;
            if (unit.matches("个|只|片|根|串")) return singleWeight(food) * n;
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
        String f = food == null ? "" : food;
        if (f.contains("米饭") || f.contains("米饭")) return 200;
        if (f.contains("粥")) return 300;
        if (f.contains("面条") || f.contains("米粉") || f.contains("米线")) return 300;
        if (f.contains("牛奶") || f.contains("豆浆") || f.contains("饮料")) return 250;
        if (f.matches("^(水煮蛋|煎蛋|卤蛋|茶叶蛋|咸鸭蛋|皮蛋|生鸡蛋|鸡蛋|鸭蛋|鹌鹑蛋)$")) return 50;
        if (f.contains("馒头")) return 100;
        if (f.contains("包子") || f.contains("饺子")) return 80;
        if (f.contains("苹果") || f.contains("橙子") || f.contains("梨")) return 200;
        if (f.contains("香蕉")) return 120;
        if (f.contains("薯片")) return 50;
        if (f.contains("鸡腿") || f.contains("鸡胸")) return 150;
        if (f.contains("玉米")) return 200;
        if (f.contains("面包") || f.contains("吐司")) return 50;
        return 100;
    }

    private FoodItem toItem(String name, double amount, String unit, double[] per100) {
        double factor = amount / 100.0;
        return new FoodItem(name, round(amount), unit,
                round(per100[0] * factor), round(per100[1] * factor),
                round(per100[2] * factor), round(per100[3] * factor),
                round(per100[4] * factor));
    }

    // ------------------------------------------------------------------
    // 模型调用
    // ------------------------------------------------------------------

    /** 调用视觉模型：优先独立视觉模型（通义千问），失败时降级到 DeepSeek 视觉 */
    private String callVision(String prompt, String base64Image, String mimeType) {
        String mime = (mimeType == null || !mimeType.startsWith("image/")) ? "image/jpeg" : mimeType;
        if (isVisionEnabled()) {
            try {
                return callLlm(visionBaseUrl, visionApiKey, visionModel, prompt, base64Image, mime, true);
            } catch (Exception e) {
                log.warn("视觉模型 {} 调用失败: {}", visionModel, e.getMessage());
                if (!aiEnabled()) throw new IllegalStateException("视觉模型识别失败: " + e.getMessage(), e);
            }
        }
        return callLlm(baseUrl, apiKey, model, prompt, base64Image, mime, false);
    }

    /** 调用文本模型（DeepSeek deepseek-flash） */
    private String callText(String prompt) {
        return callLlm(baseUrl, apiKey, model, prompt, null, null, false);
    }

    private String callLlm(String endpointBase, String key, String modelName, String prompt,
                           String base64Image, String mime, boolean disableThinking) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", modelName);
            Map<String, Object> userMsg = new LinkedHashMap<>();
            userMsg.put("role", "user");
            if (base64Image != null) {
                List<Map<String, Object>> parts = new ArrayList<>();
                Map<String, Object> textPart = new LinkedHashMap<>();
                textPart.put("type", "text");
                textPart.put("text", prompt);
                Map<String, Object> imgUrl = new LinkedHashMap<>();
                imgUrl.put("url", "data:" + mime + ";base64," + base64Image);
                Map<String, Object> imagePart = new LinkedHashMap<>();
                imagePart.put("type", "image_url");
                imagePart.put("image_url", imgUrl);
                parts.add(textPart);
                parts.add(imagePart);
                userMsg.put("content", parts);
            } else {
                userMsg.put("content", prompt);
            }
            body.put("messages", List.of(userMsg));
            if (disableThinking) {
                // 百炼 Qwen3.8-Max 默认可能带思考过程，识别任务不需要，关闭以降低延迟与费用
                body.put("enable_thinking", false);
            }

            String respBody = send(endpointBase, key, body);
            // 若接口不接受 enable_thinking 参数则去掉后重试一次
            if (disableThinking && respBody != null && respBody.contains("enable_thinking")) {
                body.remove("enable_thinking");
                respBody = send(endpointBase, key, body);
            }

            Map<String, Object> root = mapper.readValue(respBody, new TypeReference<>() {});
            List<Map<String, Object>> choices = (List<Map<String, Object>>) root.get("choices");
            if (choices == null || choices.isEmpty()) throw new IllegalStateException("模型未返回 choices");
            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
            Object contentObj = message.get("content");
            String content = contentObj == null ? "" : String.valueOf(contentObj);
            content = content.replaceAll("(?s)<think>.*?</think>", "");
            return content;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("AI 识别失败: " + e.getMessage(), e);
        }
    }

    private String send(String endpointBase, String key, Map<String, Object> body) throws Exception {
        String base = endpointBase.endsWith("/") ? endpointBase.substring(0, endpointBase.length() - 1) : endpointBase;
        String jsonBody = mapper.writeValueAsString(body);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(base + "/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + key)
                .timeout(Duration.ofSeconds(120))
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            String snippet = resp.body() == null ? "" : resp.body().substring(0, Math.min(300, resp.body().length()));
            throw new IllegalStateException("模型调用失败: HTTP " + resp.statusCode() + " " + snippet);
        }
        return resp.body();
    }

    private List<Map<String, Object>> parseJsonArrayMaps(String content) {
        try {
            if (content == null) return new ArrayList<>();
            int s = content.indexOf('[');
            int e = content.lastIndexOf(']');
            if (s >= 0 && e > s) {
                return mapper.readValue(content.substring(s, e + 1), new TypeReference<>() {});
            }
            Map<String, Object> single = parseJsonObject(content);
            if (single != null) return new ArrayList<>(List.of(single));
            return new ArrayList<>();
        } catch (Exception e) {
            log.warn("解析模型 JSON 数组失败: {}", e.toString());
            return new ArrayList<>();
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

    private double round(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
