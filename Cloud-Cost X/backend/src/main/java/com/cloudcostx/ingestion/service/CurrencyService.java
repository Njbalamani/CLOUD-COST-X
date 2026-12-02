package com.cloudcostx.ingestion.service;

import com.cloudcostx.common.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;

@Service
public class CurrencyService {
    private final Map<String, BigDecimal> rates;

    public CurrencyService(@Value("${app.fx.usd:1}") String usd,
                           @Value("${app.fx.eur:1.08}") String eur,
                           @Value("${app.fx.gbp:1.27}") String gbp,
                           @Value("${app.fx.inr:0.012}") String inr,
                           @Value("${app.fx.jpy:0.0067}") String jpy) {
        this.rates = Map.of(
                "USD", new BigDecimal(usd),
                "EUR", new BigDecimal(eur),
                "GBP", new BigDecimal(gbp),
                "INR", new BigDecimal(inr),
                "JPY", new BigDecimal(jpy));
    }

    public BigDecimal toUsd(BigDecimal amount, String currency) {
        if (amount == null) return BigDecimal.ZERO;
        String code = currency == null ? "USD" : currency.toUpperCase(Locale.ROOT);
        BigDecimal rate = rates.get(code);
        if (rate == null) {
            throw new ApiException("Unsupported currency: " + code + ". Configure app.fx.rates for this currency.",
                    HttpStatus.BAD_REQUEST);
        }
        return amount.multiply(rate).setScale(4, java.math.RoundingMode.HALF_UP);
    }

    public BigDecimal rate(String currency) {
        String code = currency == null ? "USD" : currency.toUpperCase(Locale.ROOT);
        BigDecimal rate = rates.get(code);
        if (rate == null) throw new ApiException("Unsupported currency: " + code, HttpStatus.BAD_REQUEST);
        return rate;
    }
}
