package com.laundromat.machine;
import jakarta.validation.constraints.NotNull;

public record MachineStatusRequest(
    @NotNull String status
) {}
