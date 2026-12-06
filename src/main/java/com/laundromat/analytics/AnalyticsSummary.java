package com.laundromat.analytics;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

public record AnalyticsSummary(Machines machines, Reservations reservations, Payments payments,
                               Revenue revenue, String currency, LocalDateTime generatedAt) {

    public record Machines(long total, long active, Map<String, Long> byStatus, Map<String, Long> byType) {}
    public record Reservations(long total, Map<String, Long> byStatus) {}
    public record Payments(long total, Map<String, Long> byStatus) {}

    /** gross = succeeded + refunded, refunded = money returned, net = money kept. */
    public record Revenue(BigDecimal gross, BigDecimal refunded, BigDecimal net) {}
}
