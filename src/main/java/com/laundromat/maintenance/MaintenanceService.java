package com.laundromat.maintenance;

import com.laundromat.event.MaintenanceRequiredEvent;
import com.laundromat.machine.MachineStatus;
import com.laundromat.model.Machine;
import com.laundromat.repository.MachineRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class MaintenanceService {

    public static final String OPEN = "OPEN";
    public static final String COMPLETED = "COMPLETED";
    private static final LocalDateTime EPOCH = LocalDateTime.of(2000, 1, 1, 0, 0);

    private final MaintenanceRepository records;
    private final MachineRepository machines;
    private final ApplicationEventPublisher events;

    public MaintenanceService(MaintenanceRepository records, MachineRepository machines,
                              ApplicationEventPublisher events) {
        this.records = records;
        this.machines = machines;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<MaintenanceResponse> list(String status) {
        List<MaintenanceRecord> found;
        if (status == null || status.isBlank()) {
            found = records.findAllByOrderByIdDesc();
        } else {
            String s = status.trim().toUpperCase();
            if (!Set.of(OPEN, COMPLETED).contains(s)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be OPEN or COMPLETED");
            }
            found = records.findByStatusOrderByIdDesc(s);
        }
        return found.stream().map(MaintenanceResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public MaintenanceResponse get(Long id) {
        return MaintenanceResponse.from(find(id));
    }

    /** Admin opens maintenance: the machine goes out of service. */
    @Transactional
    public MaintenanceResponse open(Long machineId, String description) {
        Machine machine = machines.findByIdForUpdate(machineId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Machine not found"));
        if (records.existsByMachineIdAndStatus(machineId, OPEN)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Machine already has open maintenance");
        }
        return MaintenanceResponse.from(openFor(machine, "MANUAL", description));
    }

    /** Core of every "maintenance needed" path. The caller must already hold the machine row lock. */
    @Transactional
    public MaintenanceRecord openFor(Machine machine, String type, String description) {
        machine.setStatus(MachineStatus.OUT_OF_SERVICE);
        MaintenanceRecord record = records.save(new MaintenanceRecord(machine, type, description));
        events.publishEvent(new MaintenanceRequiredEvent(record.getId(), machine.getId(),
                machine.getMachineNumber(), type, description));
        return record;
    }

    @Transactional
    public MaintenanceResponse complete(Long id) {
        MaintenanceRecord record = find(id);
        Machine machine = machines.findByIdForUpdate(record.getMachine().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Machine not found"));
        if (COMPLETED.equals(record.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Maintenance is already completed");
        }
        record.setStatus(COMPLETED);
        record.setCompletedAt(LocalDateTime.now());
        if (MachineStatus.OUT_OF_SERVICE.equals(machine.getStatus())) {
            machine.setStatus(MachineStatus.AVAILABLE);
        }
        return MaintenanceResponse.from(record);
    }

    @Transactional(readOnly = true)
    public boolean hasOpen(Long machineId) {
        return records.existsByMachineIdAndStatus(machineId, OPEN);
    }

    /** True when the machine has completed at least {@code threshold} cycles since its last repair. */
    @Transactional(readOnly = true)
    public boolean wearThresholdReached(Long machineId, int threshold) {
        if (threshold <= 0) return false;
        LocalDateTime since = records.lastCompletedAt(machineId);
        return records.completedCyclesSince(machineId, since == null ? EPOCH : since) >= threshold;
    }

    private MaintenanceRecord find(Long id) {
        return records.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Maintenance record not found"));
    }
}
