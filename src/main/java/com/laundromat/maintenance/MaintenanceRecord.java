package com.laundromat.maintenance;


import com.laundromat.model.Machine;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "maintenance_records")
public class MaintenanceRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "maintenance_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "machine_id", nullable = false)
    private Machine machine;

    @Column(nullable = false, length = 20)
    private String type;            // FAILURE, WEAR, MANUAL

    @Column(nullable = false, length = 20)
    private String status = "OPEN"; // OPEN, COMPLETED

    @Column(nullable = false, length = 500)
    private String description;

    @Column(name = "opened_at", nullable = false)
    private LocalDateTime openedAt = LocalDateTime.now();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    protected MaintenanceRecord() {}

    public MaintenanceRecord(Machine machine, String type, String description) {
        this.machine = machine;
        this.type = type;
        this.description = description.length() > 500 ? description.substring(0, 500) : description;
    }

    public Long getId() { return id; }
    public Machine getMachine() { return machine; }
    public String getType() { return type; }
    public String getStatus() { return status; }
    public String getDescription() { return description; }
    public LocalDateTime getOpenedAt() { return openedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setStatus(String status) { this.status = status; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
}