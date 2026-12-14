package com.fishcaring.entity;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One row of the {@code users} table. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserEntity {

    private Long id;
    private String email;
    /** Null for an account that only signs in with Google. */
    private String passwordHash;
    /** Google's id for this person, null when the account was never linked to Google. */
    private String googleSub;
    private String displayName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
