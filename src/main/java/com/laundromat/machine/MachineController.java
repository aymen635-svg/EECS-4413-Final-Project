package com.laundromat.machine;

import com.laundromat.model.Machine;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/machines")
public class MachineController {

    private final MachineService service;

    public MachineController(MachineService service) {
        this.service = service;
    }

    // Get all active machines
    @GetMapping
    public List<Machine> list() {
        return service.listActive();
    }

    // Get all machines (active and inactive) — admin UI
    @GetMapping("/all")
    public List<Machine> listAll() {
        return service.listAll();
    }

    // Get machine by ID
    @GetMapping("/{id}")
    public Machine get(@PathVariable Long id) {
        return service.get(id);
    }

    // Create machine
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Machine create(
            @Valid @RequestBody MachineRequest request
    ) {
        return service.create(request);
    }

    // Update machine
    @PutMapping("/{id}")
    public Machine update(
            @PathVariable Long id,
            @Valid @RequestBody MachineRequest request
    ) {
        return service.update(id, request);
    }

    // Change machine status
    @PatchMapping("/{id}/status")
    public Machine changeStatus(
            @PathVariable Long id,
            @Valid @RequestBody MachineStatusRequest request
    ) {
        return service.changeStatus(id, request.status());
    }

    // Deactivate machine
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable Long id) {
        service.deactivate(id);
    }
}