package com.laundromat.machine;

import com.laundromat.model.Machine;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final MachineService machineService;

    public AiController(MachineService machineService) {
        this.machineService = machineService;
    }

    @PostMapping("/search")
    public ResponseEntity<List<Machine>> search(@RequestBody Map<String, String> body) {
        String query = body.getOrDefault("query", "").toLowerCase().trim();

        boolean wantWasher = query.contains("washer");
        boolean wantDryer = query.contains("dryer");
        boolean wantAvailable = query.contains("available");
        boolean filterType = wantWasher || wantDryer;

        List<Machine> result = new ArrayList<>();

        for (Machine m : machineService.listActive()) {
            String type = m.getMachineType();
            String status = m.getStatus();

            if (filterType) {
                boolean typeMatch =
                        (wantWasher && "WASHER".equalsIgnoreCase(type)) ||
                        (wantDryer && "DRYER".equalsIgnoreCase(type));
                if (!typeMatch) continue;
            }

            if (wantAvailable && !"AVAILABLE".equalsIgnoreCase(status)) {
                continue;
            }

            result.add(m);
        }

        return ResponseEntity.ok(result);
    }
}