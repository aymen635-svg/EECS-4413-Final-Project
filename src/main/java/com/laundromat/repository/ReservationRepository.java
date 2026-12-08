
package com.laundromat.repository;

import com.laundromat.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ReservationRepository
        extends JpaRepository<Reservation, Long> {

    // Find all reservations belonging to a customer
    List<Reservation> findByUserId(Long userId);

    // Find reservations for a specific machine
    List<Reservation> findByMachineId(Long machineId);

    // Check whether a machine has an overlapping reservation
    @Query("""
                SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END
                FROM Reservation r
                WHERE r.machine.id = :machineId
                AND r.status IN ('PENDING_PAYMENT', 'CONFIRMED')
                AND r.startTime < :endTime
                AND r.endTime > :startTime
            """)
    boolean existsOverlappingReservation(
            @Param("machineId") Long machineId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    // Reservations that block a machine somewhere in [from, to), used to build time slots.
    // Same statuses as existsOverlappingReservation, so slots match what booking accepts.
    @Query("""
                SELECT r FROM Reservation r
                WHERE r.machine.id = :machineId
                AND r.status IN ('PENDING_PAYMENT', 'CONFIRMED')
                AND r.startTime < :to
                AND r.endTime > :from
                ORDER BY r.startTime
            """)
    List<Reservation> findBlockingReservations(
            @Param("machineId") Long machineId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
