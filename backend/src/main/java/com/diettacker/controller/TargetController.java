package com.diettacker.controller;

import com.diettacker.dto.TargetDto;
import com.diettacker.entity.DailyTarget;
import com.diettacker.repository.DailyTargetRepository;
import com.diettacker.service.TargetService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/target")
public class TargetController {

    private final DailyTargetRepository targetRepository;
    private final TargetService targetService;

    public TargetController(DailyTargetRepository targetRepository, TargetService targetService) {
        this.targetRepository = targetRepository;
        this.targetService = targetService;
    }

    /** 返回某日生效的目标：当日没单独设置时自动继承上一日（最近一次设置） */
    @GetMapping
    public DailyTarget get(@RequestParam(required = false) String date) {
        LocalDate d = date == null ? LocalDate.now() : LocalDate.parse(date);
        return targetService.effective(d);
    }

    /** 保存/覆盖某日目标（从该日起生效，后续日期自动继承） */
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