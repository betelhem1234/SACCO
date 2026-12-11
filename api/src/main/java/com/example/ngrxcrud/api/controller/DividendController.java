package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.dto.DividendDetail;
import com.example.ngrxcrud.api.model.Dividend;
import com.example.ngrxcrud.api.service.DividendService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dividends")
@CrossOrigin(origins = "*")
public class DividendController {

    @Autowired private DividendService dividendService;

    @GetMapping
    public List<Dividend> list() {
        return dividendService.list();
    }

    @GetMapping("/{id}")
    public DividendDetail detail(@PathVariable java.util.UUID id) {
        return dividendService.detail(id);
    }

    @PostMapping("/preview")
    public Map<String, Object> preview(@RequestBody Map<String, Long> body) {
        return dividendService.preview(body.get("startDate"), body.get("endDate"));
    }

    @PostMapping("/generate")
    public Dividend generate(@RequestBody Map<String, Object> body) {
        Long startDate = body.get("startDate") instanceof Number n ? n.longValue() : null;
        Long endDate   = body.get("endDate")   instanceof Number n ? n.longValue() : null;
        Long dividendDate = body.get("dividendDate") instanceof Number n ? n.longValue() : null;
        String remark = body.get("remark") instanceof String s ? s : null;
        return dividendService.generate(startDate, endDate, dividendDate, remark);
    }

    @PostMapping("/{id}/publish")
    public Dividend publish(@PathVariable java.util.UUID id) {
        return dividendService.publish(id);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable java.util.UUID id) {
        dividendService.delete(id);
    }
}
