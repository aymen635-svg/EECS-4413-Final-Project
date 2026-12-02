package com.laundromat.reservation;

import com.laundromat.model.Reservation;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    // Retrieve logged-in user's ID
    private Long userId(HttpSession session) {

        Object id = session.getAttribute("userId");

        return id instanceof Long
                ? (Long) id
                : (id instanceof Integer
                    ? ((Integer) id).longValue()
                    : null);
    }

    // Check administrator role
    private boolean admin(HttpSession session) {
        return "ADMIN".equals(session.getAttribute("role"));
    }

    // Create reservation
    @PostMapping
    public ResponseEntity<ReservationResponse> create(
            @Valid @RequestBody ReservationRequest request,
            HttpSession session
    ) {

        Reservation reservation = service.create(
                request,
                userId(session)
        );

        return ResponseEntity.status(201)
                .body(new ReservationResponse(reservation));
    }

    // Cancel reservation
    @PatchMapping("/{id}/cancel")
    public ResponseEntity<ReservationResponse> cancel(
            @PathVariable Long id,
            HttpSession session
    ) {

        return ResponseEntity.ok(
                new ReservationResponse(
                        service.cancel(
                                id,
                                userId(session),
                                admin(session)
                        )
                )
        );
    }

    // Get reservation by ID
    @GetMapping("/{id}")
    public ResponseEntity<ReservationResponse> get(
            @PathVariable Long id,
            HttpSession session
    ) {

        return ResponseEntity.ok(
                new ReservationResponse(
                        service.getOwned(
                                id,
                                userId(session),
                                admin(session)
                        )
                )
        );
    }

    // Get logged-in customer's reservations
    @GetMapping
    public ResponseEntity<List<ReservationResponse>> mine(
            HttpSession session
    ) {

        return ResponseEntity.ok(
                service.mine(userId(session))
                        .stream()
                        .map(ReservationResponse::new)
                        .toList()
        );
    }
}

