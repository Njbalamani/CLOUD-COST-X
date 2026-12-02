package com.cloudcostx.cloudaccount.adapter;

import com.cloudcostx.cloudaccount.domain.ProviderCode;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CsvBillingParser {
    private CsvBillingParser() {}

    public static List<CloudProviderAdapter.NormalizedBillingRow> parse(InputStream input, ProviderCode provider,
                                                                       String accountId, String source) {
        List<CloudProviderAdapter.NormalizedBillingRow> rows = new ArrayList<>();
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true).setTrim(true).build();
        try (InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8);
             CSVParser parser = format.parse(reader)) {
            Map<String, Integer> header = parser.getHeaderMap();
            for (CSVRecord record : parser) {
                String dateText = value(record, header, "billing_date", "date", "usage_date", "day");
                if (dateText == null || dateText.isBlank()) {
                    throw new IllegalArgumentException("Row " + record.getRecordNumber() + ": billing date is required");
                }
                LocalDate date = LocalDate.parse(dateText.length() >= 10 ? dateText.substring(0, 10) : dateText);
                String service = value(record, header, "service_name", "service", "product", "product_service");
                if (service == null || service.isBlank()) service = "UNKNOWN";
                String region = coalesce(value(record, header, "region", "resource_location", "location"), "GLOBAL");
                String resourceId = value(record, header, "resource_id", "instance_id", "resource_name");
                String amountText = value(record, header, "amount", "cost", "pretax_cost", "unblended_cost", "blended_cost");
                if (amountText == null || amountText.isBlank()) {
                    throw new IllegalArgumentException("Row " + record.getRecordNumber() + ": amount is required");
                }
                BigDecimal amount = new BigDecimal(amountText.replace(",", ""));
                String currency = coalesce(value(record, header, "currency", "currency_code"), "USD").toUpperCase(Locale.ROOT);
                BigDecimal usage = parseDecimal(value(record, header, "usage_quantity", "usage", "quantity"));
                String usageUnit = value(record, header, "usage_unit", "unit");
                String externalId = value(record, header, "external_id", "id", "invoice_id", "line_item_id");
                if (externalId == null || externalId.isBlank()) {
                    externalId = provider + "|" + accountId + "|" + date + "|" + service + "|"
                            + region + "|" + record.getRecordNumber();
                }
                String description = value(record, header, "description", "charge_description", "charge_type");
                rows.add(new CloudProviderAdapter.NormalizedBillingRow(date, service, region, resourceId,
                        amount, currency, usage, usageUnit, externalId, description,
                        value(record, header, "project_code", "project"),
                        value(record, header, "department_code", "department"),
                        value(record, header, "cost_center_code", "cost_center")));
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Unable to parse billing CSV: " + ex.getMessage(), ex);
        }
        return rows;
    }

    private static String value(CSVRecord record, Map<String, Integer> header, String... names) {
        for (String name : names) {
            Integer index = header.get(name.toLowerCase(Locale.ROOT));
            if (index != null && index < record.size()) {
                String value = record.get(index);
                if (value != null && !value.isBlank()) return value.trim();
            }
        }
        return null;
    }

    private static String coalesce(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static BigDecimal parseDecimal(String value) {
        if (value == null || value.isBlank()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(value.replace(",", ""));
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }
}
