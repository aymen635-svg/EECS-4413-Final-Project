package com.laundromat.simulation;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@ConditionalOnProperty(name = "app.simulation.enabled", havingValue = "true", matchIfMissing = true)
public class MachineSimulationScheduler {

    private final SimulationRunner runner;

    public MachineSimulationScheduler(SimulationRunner runner) {
        this.runner = runner;
    }

    @Scheduled(fixedDelayString = "${app.simulation.tick-ms:10000}",
               initialDelayString = "${app.simulation.initial-delay-ms:15000}")
    public void tick() {
        runner.runOnce(LocalDateTime.now());
    }
}