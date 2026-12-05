
package com.laundromat.reservation;

import com.laundromat.model.Machine;
import com.laundromat.model.Reservation;
import com.laundromat.model.User;

import com.laundromat.repository.MachineRepository;
import com.laundromat.repository.ReservationRepository;
import com.laundromat.repository.UserRepository;
import com.laundromat.service.PaymentService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.laundromat.event.ReservationCreatedEvent;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;

@Service
public class ReservationService {

    private final ReservationRepository reservations;
    private final MachineRepository machines;
    private final UserRepository users;
    private final PaymentService paymentService;

    // Event publisher
    private final ApplicationEventPublisher events;

    private static final List<String> BLOCKING =
            List.of("PENDING_PAYMENT", "CONFIRMED");

    public ReservationService(
            ReservationRepository reservations,
            MachineRepository machines,
            UserRepository users,
            PaymentService paymentService,
            ApplicationEventPublisher events
    ) {
        this.reservations = reservations;
        this.machines = machines;
        this.users = users;
        this.paymentService = paymentService;
        this.events = events;
    }

    // Create a reservation
    @Transactional
    public Reservation create(
            ReservationRequest request,
            Long userId
    ) {

        if (userId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Login required"
            );
        }

        // Retrieve machine with pessimistic lock
        Machine machine = machines.findByIdForUpdate(
                request.machineId()
        ).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Machine not found"
                )
        );

        // Check whether machine can be reserved
        if (!machine.isActive()
                || "OUT_OF_SERVICE".equalsIgnoreCase(machine.getStatus())
                || "IN_USE".equalsIgnoreCase(machine.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Machine is not bookable"
            );
        }

        // Check overlapping reservations
        if (reservations.existsOverlappingReservation(
                machine.getId(),
                request.startTime(),
                request.endTime()
        )) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Machine is already reserved for that time"
            );
        }

        // Retrieve logged-in user
        User user = users.findById(userId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "User session is invalid"
                        )
                );

        // Save reservation
        Reservation saved = reservations.save(
                new Reservation(
                        user,
                        machine,
                        request.startTime(),
                        request.endTime()
                )
        );

        // Publish reservation-created event
        events.publishEvent(
                new ReservationCreatedEvent(
                        saved.getId(),
                        user.getId(),
                        machine.getId(),
                        machine.getMachineNumber(),
                        saved.getStartTime(),
                        saved.getEndTime()
                )
        );

        return saved;
    }

    // Retrieve reservations belonging to logged-in customer
    @Transactional(readOnly = true)
    public List<Reservation> mine(Long userId) {

        if (userId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Login required"
            );
        }

        return reservations.findByUserId(userId);
    }

    // Retrieve reservation if user owns it or is admin
    @Transactional(readOnly = true)
    public Reservation getOwned(
            Long id,
            Long userId,
            boolean admin
    ) {

        Reservation reservation = find(id);

        if (!admin && (
                userId == null
                || !reservation.getUser().getId().equals(userId)
        )) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot access this reservation"
            );
        }

        return reservation;
    }

    // Cancel reservation
    @Transactional
    public Reservation cancel(
            Long id,
            Long userId,
            boolean admin
    ) {

        Reservation reservation = getOwned(id, userId, admin);

        if ("COMPLETED".equals(reservation.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Completed reservations cannot be cancelled"
            );
        }

        boolean wasPaid = "CONFIRMED".equals(reservation.getStatus());
        reservation.setStatus("CANCELLED");

        // A confirmed reservation was paid for: mark its payment REFUNDED
        if (wasPaid) {
            paymentService.refundReservation(reservation.getId());
        }

        return reservations.save(reservation);
    }

    // Find reservation
    private Reservation find(Long id) {

        return reservations.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Reservation not found"
                        )
                );
    }
}
