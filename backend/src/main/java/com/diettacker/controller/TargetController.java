package com.diettacker.controller;

import com.diettacker.dto.TargetDto;
import com.diettacker.entity.DailyTarget;
import com.diettacker.repository.DailyTargetRepository;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/target")
public class TargetController {

    private final DailyTargetRepository targetRepository;

    public TargetController(DailyTargetRepository targetRepository) {
        this.targetRepository = targetRepository;
    }

    @GetMapping
    public DailyTarget get(@RequestParam(required = false) String date) {
        LocalDate d = date == null ? LocalDate.now() : LocalDate.parse(date);
        return targetRepository.findByDate(d).orElse(null);
    }

    /** 保存/覆盖某日目标（支持手动修改） */
    @PostMapping
    public DailyTarget save(@RequestParam(required = false) String date, @RequestBody TargetDto t) {
        LocalDate d = date == null ? LocalDate.now() : LocalDate.parse(date);
        DailyTarget target = targetRepository.findByDate(d).orElseGet(() -> {
            DailyTarget n = new DailyTarget();
            n.setDate(d);
            return n;
        });
        target.setCalories(t.getCalories());
        target.setProtein(t.getProtein());
        target.setFat(t.getFat());
        target.setCarbs(t.getCarbs());
        target.setFiber(t.getFiber());
        return targetRepository.save(target);
    }
}
