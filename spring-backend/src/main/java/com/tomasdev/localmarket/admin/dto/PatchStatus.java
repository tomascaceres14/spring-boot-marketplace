package com.tomasdev.localmarket.admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class PatchStatus {
    @NotNull(message = "Por favor, introduzca un estado.")
    private Integer status;
}
