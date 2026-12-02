package com.cloudcostx.forecast.controller;

import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.forecast.dto.ForecastDtos;
import com.cloudcostx.forecast.service.ForecastService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/forecasts")
public class ForecastController {
    private final ForecastService service;

    public ForecastController(ForecastService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('FORECAST_READ')")
    public List<ForecastDtos.ForecastDto> list(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId) {
        return service.list(orgId);
    }

    @PostMapping("/generate")
    @PreAuthorize("hasAuthority('FORECAST_WRITE')")
    public ForecastDtos.ForecastDto generate(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestBody(required = false) ForecastDtos.GenerateRequest request) {
        return service.generate(orgId, request);
    }

    @PatchMapping("/{forecastId}/actual")
    @PreAuthorize("hasAuthority('FORECAST_WRITE')")
    public ForecastDtos.ForecastDto actual(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID forecastId,
            @Valid @RequestBody ForecastDtos.ActualRequest request) {
        return service.recordActual(orgId, forecastId, request);
    }
}
