package com.laundromat.simulation;

import com.laundromat.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface SimulationReservationRepository extends JpaRepository<Reservation, Long> {

    @Query("select r from Reservation r where r.machine.id = :machineId and r.status = 'CONFIRMED' and r.startTime <= :now and r.endTime > :now")
    List<Reservation> findRunning(@Param("machineId") Long machineId, @Param("now") LocalDateTime now);

    @Query("select r from Reservation r where r.machine.id = :machineId and r.status = 'CONFIRMED' and r.startTime > :from and r.startTime <= :to")
    List<Reservation> findStartingBetween(@Param("machineId") Long machineId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select r from Reservation r where r.machine.id = :machineId and r.status = 'CONFIRMED' and r.endTime <= :now")
    List<Reservation> findFinished(@Param("machineId") Long machineId, @Param("now") LocalDateTime now);
}
