package com.kbank.controller;

import com.kbank.dto.UserResponse;
import com.kbank.security.SecurityUserDetails;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeController {

    @GetMapping
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal SecurityUserDetails principal) {
        UserResponse response = new UserResponse(
                principal.getId(),
                principal.getUsername(),
                principal.getUser().getEmail(),
                principal.getUser().getRole(),
                principal.getUser().getStatus());
        return ResponseEntity.ok(response);
    }
}