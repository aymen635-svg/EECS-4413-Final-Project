package com.laundromat.availability;
import com.laundromat.model.Machine;
import com.laundromat.repository.MachineRepository;
import com.laundromat.repository.ReservationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AvailabilityService {

    private final MachineRepository machines;
    private final ReservationRepository reservations;

    public AvailabilityService(MachineRepository machines, ReservationRepository reservations) {
        this.machines = machines;
        this.reservations = reservations;
    }

    public List<Machine> available(
        LocalDateTime start,
        LocalDateTime end,
        String category
) {

    if (start == null || end == null || !end.isAfter(start)) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "endTime must be after startTime"
        );
    }

    // Determine overlap per machine using the shared reservation repository.
    // Canceled reservations do not block.

    return machines.findByActiveTrue()
            .stream()

            .filter(m ->
                    !"OUT_OF_SERVICE".equalsIgnoreCase(m.getStatus())
                    && !"IN_USE".equalsIgnoreCase(m.getStatus())
            )

            .filter(m ->
                    category == null
                    || category.equalsIgnoreCase(m.getMachineType())
            )

            .filter(m ->
                    !reservations.existsOverlappingReservation(
                            m.getId(),
                            start,
                            end
                    )
            )

            .toList();
}
}

