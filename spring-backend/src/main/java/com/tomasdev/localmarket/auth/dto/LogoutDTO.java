package com.tomasdev.localmarket.auth.dto;

import lombok.Data;

@Data
public class LogoutDTO {
    private String refreshToken;
}
