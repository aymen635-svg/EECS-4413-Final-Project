package com.laundromat.analytics;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.TreeMap;

@Service
public class AnalyticsService {

    @PersistenceContext
    private EntityManager em;

    private final String currency;

    public AnalyticsService(@Value("${app.payment.currency:CAD}") String currency) {
        this.currency = currency;
    }

    // One read-only transaction so all numbers come from the same snapshot of the data
    @Transactional(readOnly = true)
    public AnalyticsSummary summary() {
        Map<String, Long> machinesByStatus = counts("select m.status, count(m) from Machine m where m.active = true group by m.status");
        Map<String, Long> machinesByType = counts("select m.machineType, count(m) from Machine m where m.active = true group by m.machineType");
        Map<String, Long> reservationsByStatus = counts("select r.status, count(r) from Reservation r group by r.status");
        Map<String, Long> paymentsByStatus = counts("select p.paymentStatus, count(p) from Payment p group by p.paymentStatus");

        BigDecimal succeeded = sum("SUCCEEDED");
        BigDecimal refunded = sum("REFUNDED");

        return new AnalyticsSummary(
                new AnalyticsSummary.Machines(single("select count(m) from Machine m"),
                        single("select count(m) from Machine m where m.active = true"), machinesByStatus, machinesByType),
                new AnalyticsSummary.Reservations(total(reservationsByStatus), reservationsByStatus),
                new AnalyticsSummary.Payments(total(paymentsByStatus), paymentsByStatus),
                new AnalyticsSummary.Revenue(succeeded.add(refunded), refunded, succeeded),
                currency, LocalDateTime.now());
    }

    private Map<String, Long> counts(String jpql) {
        Map<String, Long> out = new TreeMap<>();
        for (Object[] row : em.createQuery(jpql, Object[].class).getResultList()) {
            out.put((String) row[0], (Long) row[1]);
        }
        return out;
    }

    private long single(String jpql) {
        return em.createQuery(jpql, Long.class).getSingleResult();
    }

    private BigDecimal sum(String paymentStatus) {
        BigDecimal value = em.createQuery("select sum(p.amount) from Payment p where p.paymentStatus = :s", BigDecimal.class)
                .setParameter("s", paymentStatus).getSingleResult();
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private static long total(Map<String, Long> byStatus) {
        return byStatus.values().stream().mapToLong(Long::longValue).sum();
    }
}
