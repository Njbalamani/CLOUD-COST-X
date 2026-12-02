package com.cloudcostx.forecast.dto;

import com.cloudcostx.forecast.domain.CostForecast;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class ForecastDtos {
    private ForecastDtos() {}

    public record GenerateRequest(String scopeType, String scopeKey, String period, int monthsAhead) {}

    public record ForecastDto(java.util.UUID id, String scopeType, String scopeKey, LocalDate periodStart,
                              LocalDate periodEnd, BigDecimal forecastAmount, BigDecimal lowerBound,
                              BigDecimal upperBound, BigDecimal confidenceLevel, String method,
                              String assumptions, int historicalMonths, BigDecimal actualAmount,
                              BigDecimal forecastErrorPct) {}

    public record ActualRequest(BigDecimal actualAmount) {}

    public static ForecastDto from(CostForecast f) {
        return new ForecastDto(f.id, f.scopeType, f.scopeKey, f.periodStart, f.periodEnd,
                f.forecastAmount, f.lowerBound, f.upperBound, f.confidenceLevel, f.method,
                f.assumptions, f.historicalMonths, f.actualAmount, f.forecastErrorPct);
    }
}
