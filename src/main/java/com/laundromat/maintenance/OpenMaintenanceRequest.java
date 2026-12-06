package com.laundromat.maintenance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OpenMaintenanceRequest(@NotNull Long machineId, @NotBlank @Size(max = 500) String description) {}
