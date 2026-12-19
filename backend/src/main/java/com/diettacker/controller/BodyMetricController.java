package com.diettacker.controller;

import com.diettacker.entity.BodyMetric;
import com.diettacker.repository.BodyMetricRepository;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/body")
public class BodyMetricController {

    private final BodyMetricRepository bodyMetricRepository;

    public BodyMetricController(BodyMetricRepository bodyMetricRepository) {
        this.bodyMetricRepository = bodyMetricRepository;
    }

    @GetMapping
    public BodyMetric get(@RequestParam(required = false) String date) {
        LocalDate d = date == null ? LocalDate.now() : LocalDate.parse(date);
        return bodyMetricRepository.findByDate(d).orElse(null);
    }

    @GetMapping("/range")
    public List<BodyMetric> range(@RequestParam String start, @RequestParam String end) {
        return bodyMetricRepository.findByDateBetweenOrderByDateAsc(LocalDate.parse(start), LocalDate.parse(end));
    }

    /** 按日期 upsert */
    @PostMapping
    public BodyMetric save(@RequestBody BodyMetric m) {
        LocalDate d = m.getDate() == null ? LocalDate.now() : m.getDate();
        BodyMetric exist = bodyMetricRepository.findByDate(d).orElse(null);
        if (exist == null) {
            m.setDate(d);
            return bodyMetricRepository.save(m);
        }
        exist.setWeight(m.getWeight());
        exist.setWaist(m.getWaist());
        exist.setChest(m.getChest());
        exist.setHip(m.getHip());
        exist.setArm(m.getArm());
        exist.setThigh(m.getThigh());
        exist.setCalf(m.getCalf());
        exist.setNote(m.getNote());
        return bodyMetricRepository.save(exist);
    }
}
