package com.laundromat.machine;

import com.laundromat.model.Machine;
import com.laundromat.repository.MachineRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class MachineService {

    private final MachineRepository repository;

    public MachineService(MachineRepository repository) {
        this.repository = repository;
    }

    // Get all active machines
    public List<Machine> listActive() {
        return repository.findByActiveTrue();
    }

    // Get machine by ID
    public Machine get(Long id) {
        return repository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Machine not found"
                        )
                );
    }

    // Create machine
    @Transactional
    public Machine create(MachineRequest request) {

        if (repository.existsByMachineNumber(request.machineNumber())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Machine number already exists"
            );
        }

        Machine machine = new Machine(
                request.machineNumber(),
                request.machineType().toUpperCase()
        );

        machine.setStatus(request.status().toUpperCase());
        machine.setActive(request.isActive());

        return repository.save(machine);
    }

    // Update machine
    @Transactional
    public Machine update(Long id, MachineRequest request) {

        Machine machine = get(id);

        if (!machine.getMachineNumber().equals(request.machineNumber())
                && repository.existsByMachineNumber(request.machineNumber())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Machine number already exists"
            );
        }

        machine.setMachineNumber(request.machineNumber());
        machine.setMachineType(request.machineType().toUpperCase());
        machine.setStatus(request.status().toUpperCase());
        machine.setActive(request.isActive());

        return machine;
    }

   /*  // Change machine status
    @Transactional
    public Machine changeStatus(Long id, String status) {

        Machine machine = get(id);

        machine.setStatus(status.toUpperCase());

        return machine;
    }
  */
      // Change machine status
      @Transactional
      public Machine changeStatus(Long id, String status) {
  
          if (!MachineStatus.isValid(status)) {
              throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                      "Status must be one of AVAILABLE, RESERVED, IN_USE, CYCLE_COMPLETE, OUT_OF_SERVICE");
          }
  
          Machine machine = get(id);
  
          machine.setStatus(status.toUpperCase());
  
          return machine;
      }
    // Deactivate machine
    @Transactional
    public void deactivate(Long id) {
        get(id).setActive(false);
    }
}