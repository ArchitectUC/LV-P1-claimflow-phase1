package com.sahyadri.claimflow.controller;

import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.repository.ClaimRepository;
import com.sahyadri.claimflow.service.AuthService;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

// Excluded in loader modes, which run headless without the web/login slice.
@RestController
@Profile("!loader & !loader-check")
@RequestMapping("/api")
@CrossOrigin(origins = {
        "https://claimflow-frontend-3v8o.onrender.com",
        "http://localhost:5173"
})
public class AuthAndClaimsController {

    private final AuthService authService;
    private final ClaimRepository claimRepository;

    public AuthAndClaimsController(AuthService authService, ClaimRepository claimRepository) {
        this.authService = authService;
        this.claimRepository = claimRepository;
    }

    public record LoginRequest(
            String companyCode,
            Long companyId,
            @NotBlank @Email String email
    ) {}

    @PostMapping("/auth/login")
    public ResponseEntity<AuthService.LoginResult> login(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(
                authService.login(request.companyCode(), request.companyId(), request.email())
        );
    }

    @GetMapping("/claims")
    public ResponseEntity<List<Claim>> getClaims(@AuthenticationPrincipal AuthService.SessionUser user) {
        List<Claim> claims = claimRepository.findAllByCompanyIdOrderByClaimIdDesc(user.companyId());
        return ResponseEntity.ok(claims);
    }

    @GetMapping("/claims/{claimId}")
    public ResponseEntity<Claim> getClaim(@PathVariable Long claimId, @AuthenticationPrincipal AuthService.SessionUser user) {
        return claimRepository.findByClaimIdAndCompanyId(claimId, user.companyId())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}