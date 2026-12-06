package com.laundromat.simulation;

import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/simulation")
public class SimulationController {

    private final SimulationRunner runner;
    private final MachineSimulationService service;

    public SimulationController(SimulationRunner runner, MachineSimulationService service) {
        this.runner = runner;
        this.service = service;
    }

    // Run one simulation step now (handy for demos and grading)
    @PostMapping("/tick")
    public Map<String, Object> tick() {
        return Map.of("machinesProcessed", runner.runOnce(LocalDateTime.now()));
    }

    // Break a machine on demand to demonstrate failure handling
    @PostMapping("/machines/{id}/failure")
    public Map<String, String> fail(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String reason = body == null ? null : body.get("reason");
        service.forceFailure(id, reason == null || reason.isBlank() ? "Simulated failure (admin)" : reason.trim());
        return Map.of("status", "OUT_OF_SERVICE");
    }
}