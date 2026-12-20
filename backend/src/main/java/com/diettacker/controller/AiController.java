package com.diettacker.controller;

import com.diettacker.dto.FoodItem;
import com.diettacker.dto.RecognizeResult;
import com.diettacker.service.AiFoodService;
import com.diettacker.service.BarcodeService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Base64;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiFoodService aiFoodService;
    private final BarcodeService barcodeService;

    public AiController(AiFoodService aiFoodService, BarcodeService barcodeService) {
        this.aiFoodService = aiFoodService;
        this.barcodeService = barcodeService;
    }

    /** 扫码（条码 / 二维码）查商品营养信息 */
    @PostMapping("/scan-code")
    public ResponseEntity<?> scanCode(@RequestBody Map<String, String> body) {
        try {
            return ResponseEntity.ok(barcodeService.lookup(body.get("code")));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", "扫码查询失败: " + e.getMessage()));
        }
    }

    /** 拍营养成分表识别成功后，记住该条码对应的商品营养 */
    @PostMapping("/product-cache")
    public ResponseEntity<?> saveProductCache(@RequestBody Map<String, Object> body) {
        try {
            return ResponseEntity.ok(barcodeService.saveLearned(body));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", "保存失败: " + e.getMessage()));
        }
    }

    /** 文字/语音转写内容解析 */
    @PostMapping("/parse-text")
    public List<FoodItem> parseText(@RequestBody Map<String, String> body) {
        return aiFoodService.parseText(body.get("text"));
    }

    /** 单项食物：结合用户补充描述，让 AI 重新估算份量与营养 */
    @PostMapping("/recalc-item")
    public ResponseEntity<?> recalcItem(@RequestBody Map<String, Object> body) {
        try {
            return ResponseEntity.ok(aiFoodService.recalcItem(body));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(503).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", "AI 重算失败: " + e.getMessage()));
        }
    }

    /**
     * 照片食物识别；mode=label 时按「营养成分表」读取每 100 克营养。
     * note 为用户备注（做法、份量、吃了多少等），可修改后对同一张照片重新分析。
     * 返回 { items, analysis }：items 为食物列表，analysis 为 AI 的文字分析说明。
     */
    @PostMapping("/recognize-image")
    public ResponseEntity<?> recognizeImage(@RequestParam("file") MultipartFile file,
                                            @RequestParam(value = "mode", required = false) String mode,
                                            @RequestParam(value = "note", required = false) String note) {
        try {
            String base64 = Base64.getEncoder().encodeToString(file.getBytes());
            RecognizeResult result = "label".equalsIgnoreCase(mode)
                    ? new RecognizeResult(aiFoodService.recognizeLabel(base64, file.getContentType()), null)
                    : aiFoodService.recognizeImage(base64, file.getContentType(), note);
            return ResponseEntity.ok(result);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(503).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", "识别失败: " + e.getMessage()));
        }
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "aiEnabled", aiFoodService.aiEnabled(),
                "provider", aiFoodService.getProvider(),
                "model", aiFoodService.getModel(),
                "visionEnabled", aiFoodService.isVisionEnabled(),
                "visionProvider", aiFoodService.getVisionProvider(),
                "visionModel", aiFoodService.getVisionModel());
    }
}
