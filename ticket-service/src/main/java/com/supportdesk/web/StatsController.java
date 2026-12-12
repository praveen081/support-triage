package com.supportdesk.web;

import com.supportdesk.service.StatsService;
import com.supportdesk.web.dto.StatsSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final StatsService service;

    public StatsController(StatsService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    public StatsSummary summary(@RequestHeader(name = "X-User-Id", required = false) Long userId) {
        return service.summary(userId);
    }
}
