package com.diettacker.controller;

import com.diettacker.dto.TargetDto;
import com.diettacker.entity.UserProfile;
import com.diettacker.repository.UserProfileRepository;
import com.diettacker.service.NutritionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final UserProfileRepository profileRepository;
    private final NutritionService nutritionService;

    public ProfileController(UserProfileRepository profileRepository, NutritionService nutritionService) {
        this.profileRepository = profileRepository;
        this.nutritionService = nutritionService;
    }

    @GetMapping
    public UserProfile get() {
        return profileRepository.findById(1L).orElse(null);
    }

    @PostMapping
    public UserProfile save(@RequestBody UserProfile p) {
        p.setId(1L);
        p.setUpdatedAt(LocalDateTime.now());
        return profileRepository.save(p);
    }

    /** 根据当前档案计算默认每日营养目标 */
    @GetMapping("/default-target")
    public Map<String, Object> defaultTarget() {
        UserProfile p = profileRepository.findById(1L).orElse(null);
        Map<String, Object> map = new HashMap<>();
        if (p == null) {
            map.put("error", "请先完善身高、体重等档案信息");
            return map;
        }
        TargetDto t = nutritionService.defaultTarget(p);
        map.put("bmr", round(nutritionService.bmr(p)));
        map.put("tdee", round(nutritionService.tdee(p)));
        map.put("target", t);
        return map;
    }

    private double round(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
