package com.fishcaring.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Body of {@code POST /api/auth/google}: the ID token Google gave the browser and the nonce the browser asked for. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class GoogleLoginRequest {

    @NotBlank
    @Size(max = 4096)
    private String idToken;

    @NotBlank
    @Size(max = 200)
    private String nonce;
}
