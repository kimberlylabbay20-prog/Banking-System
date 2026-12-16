package com.kbank.model;

import java.time.OffsetDateTime;

public record CustomerAdminView(
        Long id,
        Long userId,
        String username,
        String email,
        String firstName,
        String middleName,
        String lastName,
        String phone,
        String address,
        UserStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
