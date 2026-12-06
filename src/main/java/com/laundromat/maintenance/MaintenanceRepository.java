package com.laundromat.maintenance;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface MaintenanceRepository extends JpaRepository<MaintenanceRecord, Long> {

    boolean existsByMachineIdAndStatus(Long machineId, String status);

    List<MaintenanceRecord> findAllByOrderByIdDesc();

    List<MaintenanceRecord> findByStatusOrderByIdDesc(String status);

    @Query("select max(m.completedAt) from MaintenanceRecord m where m.machine.id = :machineId and m.status = 'COMPLETED'")
    LocalDateTime lastCompletedAt(@Param("machineId") Long machineId);

    // Wear is derived from completed reservations, so no extra column on machines
    @Query("select count(r) from Reservation r where r.machine.id = :machineId and r.status = 'COMPLETED' and r.endTime > :since")
    long completedCyclesSince(@Param("machineId") Long machineId, @Param("since") LocalDateTime since);
}
