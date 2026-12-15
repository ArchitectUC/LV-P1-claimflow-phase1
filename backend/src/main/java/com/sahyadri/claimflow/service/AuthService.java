package com.sahyadri.claimflow.service;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.sahyadri.claimflow.entity.AppUser;
import com.sahyadri.claimflow.entity.Organisation;
import com.sahyadri.claimflow.repository.AppUserRepository;
import com.sahyadri.claimflow.repository.OrganisationRepository;

// Excluded in loader modes, which run headless without the web/login slice.
@Service
@Profile("!loader & !loader-check")
public class AuthService {

    private static final String TOKEN_PREFIX = "claimflow:session:";

    private final OrganisationRepository organisationRepository;
    private final AppUserRepository appUserRepository;
    private final StringRedisTemplate redisTemplate;

    public AuthService(
            OrganisationRepository organisationRepository,
            AppUserRepository appUserRepository,
            StringRedisTemplate redisTemplate
    ) {
        this.organisationRepository = organisationRepository;
        this.appUserRepository = appUserRepository;
        this.redisTemplate = redisTemplate;
    }

    public record LoginResult(
            String token,
            Long userId,
            Long companyId,
            String companyCode,
            String fullName,
            String email
    ) {}

    public LoginResult login(String companyCode, Long companyIdInput, String email) {
        Organisation org;
        if (companyCode != null && !companyCode.isBlank()) {
            org = organisationRepository.findByCodeIgnoreCase(companyCode.trim())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid company or user"));
        } else if (companyIdInput != null) {
            org = organisationRepository.findById(companyIdInput)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid company or user"));
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "companyCode or companyId is required");
        }

        if (Boolean.FALSE.equals(org.getIsActive())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Company is inactive");
        }

        AppUser user = appUserRepository.findByCompanyIdAndEmailIgnoreCase(org.getCompanyId(), email.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));

        if (Boolean.FALSE.equals(user.getIsActive())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User account is inactive");
        }

        String token = UUID.randomUUID().toString();
        String redisKey = TOKEN_PREFIX + token;

        redisTemplate.opsForHash().putAll(redisKey, Map.of(
                "userId", String.valueOf(user.getUserId()),
                "companyId", String.valueOf(user.getCompanyId()),
                "companyCode", org.getCode(),
                "email", user.getEmail(),
                "fullName", user.getFullName()
        ));
        redisTemplate.expire(redisKey, Duration.ofHours(12));

        return new LoginResult(
                token,
                user.getUserId(),
                user.getCompanyId(),
                org.getCode(),
                user.getFullName(),
                user.getEmail()
        );
    }

        public record SessionUser(Long userId, Long companyId) {}

    public SessionUser resolveSession(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid Authorization header");
        }
        String redisKey = TOKEN_PREFIX + authorizationHeader.substring(7).trim();
        Object userId = redisTemplate.opsForHash().get(redisKey, "userId");
        Object companyId = redisTemplate.opsForHash().get(redisKey, "companyId");
        if (userId == null || companyId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session expired or invalid token");
        }
        return new SessionUser(Long.valueOf(userId.toString()), Long.valueOf(companyId.toString()));
    }
}
    
