package com.tomasdev.localmarket.cart;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
@AllArgsConstructor
public class CartItemDTO {
    @NotBlank(message = "Por favor, ingrese el id del producto")
    private String productId;
    @NotNull(message = "Por favor, ingrese una cantidad.")
    @Positive(message = "Por favor, ingrese una cantidad mayor a 0.")
    private Integer quantity;
}
