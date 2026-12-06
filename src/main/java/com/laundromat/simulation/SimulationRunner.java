package com.laundromat.simulation;

import com.laundromat.model.Machine;
import com.laundromat.repository.MachineRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class SimulationRunner {

    private static final Logger log = LoggerFactory.getLogger(SimulationRunner.class);

    private final MachineRepository machines;
    private final MachineSimulationService service;

    public SimulationRunner(MachineRepository machines, MachineSimulationService service) {
        this.machines = machines;
        this.service = service;
    }

    public int runOnce(LocalDateTime now) {
        int processed = 0;
        for (Machine machine : machines.findByActiveTrue()) {
            try {
                service.tickMachine(machine.getId(), now);
                processed++;
            } catch (RuntimeException e) {
                log.error("Simulation failed for machine {}: {}", machine.getMachineNumber(), e.getMessage());
            }
        }
        return processed;
    }
}