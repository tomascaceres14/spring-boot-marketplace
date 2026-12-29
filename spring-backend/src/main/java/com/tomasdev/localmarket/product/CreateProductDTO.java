package com.tomasdev.localmarket.product;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.groups.Default;
import lombok.Data;

import java.util.List;

@Data
public class CreateProductDTO {

    /** Reglas que solo aplican al crear: al editar, los campos ausentes no se modifican */
    public interface OnCreate extends Default {}

    @NotBlank(groups = OnCreate.class, message = "Por favor, introduzca un título.")
    private String title;
    private String description;
    @NotNull(groups = OnCreate.class, message = "Por favor, introduzca el stock.")
    @PositiveOrZero(message = "El stock no puede ser negativo.")
    private Integer stock;
    @NotNull(groups = OnCreate.class, message = "Por favor, introduzca un precio.")
    @PositiveOrZero(message = "El precio no puede ser negativo.")
    private Double price;
    private String categoryId;
    private List<ProductAttribute> attributes;
}
