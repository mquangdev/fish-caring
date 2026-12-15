package com.fishcaring.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Body of {@code POST /api/auth/reset-password}. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResetPasswordRequest {

    @NotBlank
    @Size(max = 200)
    private String token;

    // BCrypt only uses the first 72 bytes, so longer passwords are rejected.
    @NotBlank
    @Size(min = 8, max = 72)
    private String password;
}
