package com.laundromat.machine;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MachineRequest(

    @NotBlank
    @Size(max = 30)
    String machineNumber,

    @NotNull
    String machineType,

    @NotNull
    String status,

    @NotNull
    Boolean isActive

) {}
