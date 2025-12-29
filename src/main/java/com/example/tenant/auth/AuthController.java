package com.example.tenant.auth;

import com.example.tenant.audit.AuditService;
import com.example.tenant.organization.PendingInvite;
import com.example.tenant.organization.PendingInviteRepository;
import com.example.tenant.security.RefreshToken;
import com.example.tenant.security.RefreshTokenRepository;
import com.example.tenant.security.TokenProvider;
import com.example.tenant.user.LoginMethod;
import com.example.tenant.user.Membership;
import com.example.tenant.user.MembershipRepository;
import com.example.tenant.user.User;
import com.example.tenant.user.UserRepository;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.example.tenant.common.RateLimiter;
import org.springframework.core.ParameterizedTypeReference;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;


@RestController
@RequestMapping("/auth")
@Tag(name = "Authentication", description = "Authentication and user management endpoints")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final UserRepository userRepository;
    private final MembershipRepository membershipRepository;
    private final PendingInviteRepository pendingInviteRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenProvider tokenProvider;
    private final RefreshTokenRepository refreshTokenRepository;
    private final WebClient webClient;
    private final GoogleIdTokenVerifier googleVerifier;
    private final EmailService emailService;
    private final AuditService auditService;
    private final RateLimiter otpRateLimiter = new RateLimiter(10, 600000);
    private final RateLimiter passwordResetRateLimiter = new RateLimiter(5, 3600000);

    @Value("${app.oauth2.google.client-id}")
    private String googleClientId;

    public AuthController(UserRepository userRepository,
                          MembershipRepository membershipRepository,
                          PendingInviteRepository pendingInviteRepository,
                          PasswordEncoder passwordEncoder,
                          TokenProvider tokenProvider,
                          RefreshTokenRepository refreshTokenRepository,
                          WebClient.Builder webClientBuilder,
                          EmailService emailService,
                          AuditService auditService) {
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.pendingInviteRepository = pendingInviteRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.refreshTokenRepository = refreshTokenRepository;
        this.webClient = webClientBuilder.build();
        this.googleVerifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), new GsonFactory())
                .setAudience(Collections.singletonList(googleClientId))
                .build();
        this.emailService = emailService;
        this.auditService = auditService;
    }

    @RequestMapping(value = "/register", method = RequestMethod.OPTIONS)
    public ResponseEntity<?> handleOptions() {
        return ResponseEntity.ok()
                .header("Access-Control-Allow-Origin", "https://tenantx.niti.life")
                .header("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, PATCH, OPTIONS")
                .header("Access-Control-Allow-Headers", "*")
                .header("Access-Control-Allow-Credentials", "true")
                .build();
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new user", description = "Creates a new user account with email verification")
    @ApiResponse(responseCode = "200", description = "Registration successful, verification email sent")
    @ApiResponse(responseCode = "400", description = "Email already exists or invalid request")
    public ResponseEntity<?> register(@RequestBody RegisterRequest req) {
        User existingUser = userRepository.findByEmail(req.getEmail()).orElse(null);
        
        if (existingUser != null) {
            if (existingUser.isVerified()) {
                return ResponseEntity.badRequest().body("email-already-exists");
            } else {
                SecureRandom random = new SecureRandom();
                String otp = String.format("%06d", random.nextInt(1000000));
                existingUser.setName(req.getName());
                existingUser.setPasswordHash(passwordEncoder.encode(req.getPassword()));
                existingUser.setOtpCode(otp);
                existingUser.setOtpExpiry(Instant.now().plusSeconds(300));
                existingUser.setOtpAttempts(0);
                userRepository.save(existingUser);
                logger.info("Regenerated OTP for unverified user {}", existingUser.getEmail());
                emailService.sendOtpEmail(req.getEmail(), otp);
                return ResponseEntity.ok("registration successful");
            }
        }
        
        User user = new User();
        user.setEmail(req.getEmail());
        user.setName(req.getName());
        user.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        user.setVerified(false);
        user.setLoginMethod(LoginMethod.EMAIL);
        SecureRandom random = new SecureRandom();
        String otp = String.format("%06d", random.nextInt(1000000));
        user.setOtpCode(otp);
        user.setOtpExpiry(Instant.now().plusSeconds(300));
        user.setOtpAttempts(0);
        userRepository.save(user);
        logger.info("Generated OTP for new user {}", user.getEmail());
        emailService.sendOtpEmail(req.getEmail(), otp);

        List<PendingInvite> pendingInvites = pendingInviteRepository.findByEmail(req.getEmail());
        for (PendingInvite invite : pendingInvites) {
            Membership membership = new Membership();
            membership.setId(UUID.randomUUID());
            membership.setUserId(user.getId());
            membership.setOrganizationId(invite.getOrganizationId());
            membership.setRole(invite.getRole());
            membershipRepository.save(membership);

            auditService.log(invite.getOrganizationId(), invite.getInvitedBy(), "USER_JOINED_VIA_INVITE", "MEMBERSHIP", membership.getId(), null, null, null);

            pendingInviteRepository.delete(invite);
        }

        return ResponseEntity.ok("registration successful");
    }

    @PostMapping("/verify-otp")
    @Transactional
    public ResponseEntity<?> verifyOtp(@RequestBody VerifyOtpRequest req) {
        if (!otpRateLimiter.allow(req.getEmail())) {
            return ResponseEntity.status(429).body(Map.of("error", "Too many verification attempts"));
        }
        User user = userRepository.findByEmail(req.getEmail()).orElse(null);

        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "User not found"));
        }

        if (user.isVerified()) {
            return ResponseEntity.badRequest().body(Map.of("error", "User already verified"));
        }

        if (user.getOtpAttempts() >= 5) {
            return ResponseEntity.badRequest().body(Map.of("error", "Too many failed attempts"));
        }

        boolean otpValid = req.getOtp().equals(user.getOtpCode()) && user.getOtpExpiry() != null && user.getOtpExpiry().isAfter(Instant.now());
        if (!otpValid) {
            user.setOtpAttempts(user.getOtpAttempts() + 1);
            userRepository.save(user);
            auditService.log(null, user.getId(), "OTP_VERIFICATION_FAILED", "USER", user.getId(), null, null, null);
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid or expired OTP"));
        }

        user.setVerified(true);
        user.setOtpCode(null);
        user.setOtpExpiry(null);
        user.setOtpAttempts(0);
        userRepository.save(user);

        List<PendingInvite> pendingInvites = pendingInviteRepository.findByEmail(req.getEmail());
        for (PendingInvite invite : pendingInvites) {
            Membership membership = new Membership();
            membership.setId(UUID.randomUUID());
            membership.setUserId(user.getId());
            membership.setOrganizationId(invite.getOrganizationId());
            membership.setRole(invite.getRole());
            membershipRepository.save(membership);

            auditService.log(invite.getOrganizationId(), invite.getInvitedBy(), "USER_JOINED_VIA_INVITE", "MEMBERSHIP", membership.getId(), null, null, null);

            pendingInviteRepository.delete(invite);
        }

        auditService.log(null, user.getId(), "USER_VERIFIED", "USER", user.getId(), null, null, null);

        return ResponseEntity.ok("verification successful");
    }

    @PostMapping("/resend-otp")
    @Transactional
    public ResponseEntity<?> resendOtp(@RequestBody ResendOtpRequest req) {
        if (!otpRateLimiter.allow(req.getEmail())) {
            return ResponseEntity.status(429).body(Map.of("error", "Too many OTP requests"));
        }
        User user = userRepository.findByEmail(req.getEmail()).orElse(null);

        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "User not found"));
        }

        if (user.isVerified()) {
            return ResponseEntity.badRequest().body(Map.of("error", "User already verified"));
        }

        if (user.getOtpExpiry() != null && user.getOtpExpiry().isAfter(Instant.now().minusSeconds(60))) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please wait before requesting another OTP"));
        }

        SecureRandom random = new SecureRandom();
        String otp = String.format("%06d", random.nextInt(1000000));
        user.setOtpCode(otp);
        user.setOtpExpiry(Instant.now().plusSeconds(300));
        user.setOtpAttempts(0);
        userRepository.save(user);
        emailService.sendOtpEmail(req.getEmail(), otp);

        auditService.log(null, user.getId(), "OTP_RESENT", "USER", user.getId(), null, null, null);

        return ResponseEntity.ok("OTP sent");
    }

    @PostMapping("/login")
    @Transactional
    public ResponseEntity<?> login(@RequestBody LoginRequest req) {
        User user = userRepository.findByEmail(req.getEmail()).orElse(null);

        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid email or password"));
        }

        if (user.getLoginMethod() != LoginMethod.EMAIL) {
            return ResponseEntity.badRequest().body(Map.of("error", "Use the appropriate login method"));
        }

        if (!user.isVerified()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Account not verified"));
        }

        if (!passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid email or password"));
        }

        UUID organizationId = req.getOrganizationId();
        String roleString = null;

        if (organizationId != null) {
            Membership membership = membershipRepository.findByUserIdAndOrganizationId(user.getId(), organizationId).orElse(null);
            if (membership == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "User not member of organization"));
            }
            roleString = membership.getRole();
        } else {
            roleString = "USER";
        }

        String accessToken = tokenProvider.createAccessToken(user.getId(), organizationId, roleString);
        String refreshTokenString = tokenProvider.createRefreshToken(user.getId());

        refreshTokenRepository.deleteAllByUserId(user.getId());

        RefreshToken rt = new RefreshToken();
        rt.setId(UUID.randomUUID());
        rt.setUserId(user.getId());
        rt.setToken(refreshTokenString);
        rt.setCreatedAt(Instant.now());
        rt.setExpiresAt(Instant.now().plusSeconds(604800));
        refreshTokenRepository.save(rt);

        return ResponseEntity.ok(new AuthResponse(accessToken, refreshTokenString));
    }

    @PostMapping("/refresh")
    @Transactional
    public ResponseEntity<?> refresh(@RequestBody RefreshRequest req) {
        logger.info("Refresh attempt with token: {}... and orgId: {}", req.getRefreshToken().substring(0, 20), req.getOrganizationId());
        String incoming = req.getRefreshToken();
        RefreshToken stored = refreshTokenRepository.findByToken(incoming).orElse(null);

        if (stored == null || stored.isRevoked() || stored.getExpiresAt().isBefore(Instant.now())) {
            logger.warn("Invalid refresh token for user: {}", stored != null ? stored.getUserId() : "unknown");
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid refresh token"));
        }

        UUID userId = stored.getUserId();
        UUID organizationId = req.getOrganizationId();
        String roleString = null;

        if (organizationId != null) {
            Membership membership = membershipRepository.findByUserIdAndOrganizationId(userId, organizationId).orElse(null);
            if (membership == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "User not member of organization"));
            }
            roleString = membership.getRole();
        } else {
            roleString = "USER";
        }

        try {
            stored.setRevoked(true);
            refreshTokenRepository.save(stored);

            String newRefresh = tokenProvider.createRefreshToken(userId);
            RefreshToken newStored = new RefreshToken();
            newStored.setId(UUID.randomUUID());
            newStored.setUserId(userId);
            newStored.setToken(newRefresh);
            newStored.setCreatedAt(Instant.now());
            newStored.setExpiresAt(Instant.now().plusSeconds(604800));
            refreshTokenRepository.save(newStored);

            String newAccess = tokenProvider.createAccessToken(userId, organizationId, roleString);
            return ResponseEntity.ok(new AuthResponse(newAccess, newRefresh));
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("uq_refresh_token")) {
                String newAccess = tokenProvider.createAccessToken(userId, organizationId, roleString);
                return ResponseEntity.ok(new AuthResponse(newAccess, incoming));
            }
            throw e;
        }
    }

    @PostMapping("/oauth2/google")
    @Transactional
    public ResponseEntity<?> loginWithGoogle(@RequestBody GoogleLoginRequest req) {
        try {
            GoogleIdToken idToken = googleVerifier.verify(req.getIdToken());
            if (idToken == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid Google token"));
            }
            GoogleIdToken.Payload payload = idToken.getPayload();
            String email = payload.getEmail();
            String name = (String) payload.get("name");

            User user = userRepository.findByEmail(email).orElseGet(() -> {
                User newUser = new User();
                newUser.setEmail(email);
                newUser.setName(name);
                newUser.setPasswordHash(""); // OAuth users have no password
                newUser.setVerified(true);
                newUser.setLoginMethod(LoginMethod.GOOGLE);
                return userRepository.save(newUser);
            });

            if (user.getName() == null || user.getName().isEmpty()) {
                user.setName(name);
                userRepository.save(user);
            }

            if (user.getLoginMethod() != LoginMethod.GOOGLE) {
                return ResponseEntity.badRequest().body(Map.of("error", "Use the appropriate login method"));
            }

            UUID organizationId = req.getOrganizationId();
            Membership membership = membershipRepository.findByUserIdAndOrganizationId(user.getId(), organizationId).orElse(null);
            if (membership == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "User not member of organization"));
            }

            String roleString = membership.getRole();

            String accessToken = tokenProvider.createAccessToken(user.getId(), organizationId, roleString);
            String refreshTokenString = tokenProvider.createRefreshToken(user.getId());

            refreshTokenRepository.deleteAllByUserId(user.getId());

            RefreshToken rt = new RefreshToken();
            rt.setId(UUID.randomUUID());
            rt.setUserId(user.getId());
            rt.setToken(refreshTokenString);
            rt.setCreatedAt(Instant.now());
            rt.setExpiresAt(Instant.now().plusSeconds(604800));
            refreshTokenRepository.save(rt);

            return ResponseEntity.ok(new AuthResponse(accessToken, refreshTokenString));
        } catch (GeneralSecurityException | IOException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Google login failed"));
        }
    }

    @PostMapping("/oauth2/github")
    @Transactional
    public ResponseEntity<?> loginWithGitHub(@RequestBody GitHubLoginRequest req) {
        Map<String, Object> userInfo = webClient.get()
                .uri("https://api.github.com/user")
                .header("Authorization", "Bearer " + req.getAccessToken())
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                .block();

        if (userInfo == null || !userInfo.containsKey("email")) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid GitHub token"));
        }

        String email = (String) userInfo.get("email");
        String name = (String) userInfo.get("name");

        User user = userRepository.findByEmail(email).orElseGet(() -> {
            User newUser = new User();
            newUser.setEmail(email);
            newUser.setName(name);
            newUser.setPasswordHash("");
            newUser.setVerified(true);
            newUser.setLoginMethod(LoginMethod.GITHUB);
            return userRepository.save(newUser);
        });

        // Update name if not set
        if (user.getName() == null || user.getName().isEmpty()) {
            user.setName(name);
            userRepository.save(user);
        }

        if (user.getLoginMethod() != LoginMethod.GITHUB) {
            return ResponseEntity.badRequest().body(Map.of("error", "Use the appropriate login method"));
        }

        UUID organizationId = req.getOrganizationId();
        Membership membership = membershipRepository.findByUserIdAndOrganizationId(user.getId(), organizationId).orElse(null);
        if (membership == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "User not member of organization"));
        }

        String roleString = membership.getRole();

        String accessToken = tokenProvider.createAccessToken(user.getId(), organizationId, roleString);
        String refreshTokenString = tokenProvider.createRefreshToken(user.getId());

        refreshTokenRepository.deleteAllByUserId(user.getId());

        RefreshToken rt = new RefreshToken();
        rt.setId(UUID.randomUUID());
        rt.setUserId(user.getId());
        rt.setToken(refreshTokenString);
        rt.setCreatedAt(Instant.now());
        rt.setExpiresAt(Instant.now().plusSeconds(604800));
        refreshTokenRepository.save(rt);

        return ResponseEntity.ok(new AuthResponse(accessToken, refreshTokenString));
    }

    @PostMapping("/verify")
    public ResponseEntity<?> verify(@RequestBody VerifyRequest req) {
        User user = userRepository.findByVerificationToken(req.getToken())
                .orElseThrow(() -> new RuntimeException("invalid token"));

        user.setVerified(true);
        user.setVerificationToken(null);
        userRepository.save(user);
        return ResponseEntity.ok("account verified");
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@RequestBody ForgotPasswordRequest req) {
        User user = userRepository.findByEmail(req.getEmail()).orElse(null);

        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "User not found"));
        }

        if (user.getLoginMethod() != LoginMethod.EMAIL) {
            return ResponseEntity.badRequest().body(Map.of("error", "Password reset not available for this login method"));
        }

        String resetToken = UUID.randomUUID().toString();
        user.setResetToken(resetToken);
        user.setResetTokenExpiry(Instant.now().plusSeconds(3600)); // 1 hour
        userRepository.save(user);
        emailService.sendPasswordResetEmail(req.getEmail(), resetToken);
        return ResponseEntity.ok("password reset email sent");
    }

    @PostMapping("/forgot-password-otp")
    public ResponseEntity<?> forgotPasswordOtp(@RequestBody ForgotPasswordRequest req) {
        if (!passwordResetRateLimiter.allow(req.getEmail())) {
            return ResponseEntity.status(429).body(Map.of("error", "Too many password reset attempts"));
        }
        User user = userRepository.findByEmail(req.getEmail()).orElse(null);

        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "User not found"));
        }

        if (user.getLoginMethod() != LoginMethod.EMAIL) {
            return ResponseEntity.badRequest().body(Map.of("error", "Password reset not available for this login method"));
        }

        SecureRandom random = new SecureRandom();
        String otp = String.format("%06d", random.nextInt(1000000));
        user.setOtpCode(otp);
        user.setOtpExpiry(Instant.now().plusSeconds(300)); // 5 minutes
        user.setOtpAttempts(0); // Reset attempts
        userRepository.save(user);
        emailService.sendOtpEmail(req.getEmail(), otp);

        auditService.log(null, user.getId(), "OTP_SENT", "USER", user.getId(), null, null, null);

        return ResponseEntity.ok("OTP sent to email");
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@RequestBody ResetPasswordRequest req) {
        if (!req.getNewPassword().equals(req.getConfirmPassword())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Passwords do not match"));
        }

        User user = userRepository.findByResetToken(req.getToken())
                .filter(u -> u.getResetTokenExpiry() != null && u.getResetTokenExpiry().isAfter(Instant.now()))
                .orElse(null);

        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid or expired token"));
        }

        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        user.setResetToken(null);
        user.setResetTokenExpiry(null);
        userRepository.save(user);
        return ResponseEntity.ok("password reset successful");
    }

    @PostMapping("/reset-password-otp")
    public ResponseEntity<?> resetPasswordOtp(@RequestBody ResetPasswordOtpRequest req) {
        if (!passwordResetRateLimiter.allow(req.getEmail())) {
            return ResponseEntity.status(429).body(Map.of("error", "Too many password reset attempts"));
        }
        if (!req.getNewPassword().equals(req.getConfirmPassword())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Passwords do not match"));
        }

        User user = userRepository.findByEmail(req.getEmail()).orElse(null);

        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "User not found"));
        }

        if (user.getOtpAttempts() >= 3) {
            auditService.log(null, user.getId(), "OTP_RESET_ATTEMPT_LIMIT_EXCEEDED", "USER", user.getId(), null, null, null);
            return ResponseEntity.badRequest().body(Map.of("error", "Too many failed attempts"));
        }

        boolean otpValid = req.getOtp().equals(user.getOtpCode()) && user.getOtpExpiry() != null && user.getOtpExpiry().isAfter(Instant.now());
        if (!otpValid) {
            user.setOtpAttempts(user.getOtpAttempts() + 1);
            userRepository.save(user);
            auditService.log(null, user.getId(), "OTP_RESET_FAILED", "USER", user.getId(), null, null, null);
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid or expired OTP"));
        }

        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        user.setOtpCode(null);
        user.setOtpExpiry(null);
        user.setOtpAttempts(0);
        userRepository.save(user);

        auditService.log(null, user.getId(), "PASSWORD_RESET_SUCCESS", "USER", user.getId(), null, null, null);
        return ResponseEntity.ok("password reset successful");
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(@RequestBody LogoutRequest req) {
        RefreshToken stored = refreshTokenRepository.findByToken(req.getRefreshToken()).orElse(null);
        if (stored != null) {
            stored.setRevoked(true);
            refreshTokenRepository.save(stored);
        }
        return ResponseEntity.ok("logged out");
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                @CookieValue(value = "accessToken", required = false) String accessTokenCookie) {
        String token = null;

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7);
        } else if (accessTokenCookie != null) {
            token = accessTokenCookie;
        }

        if (token == null) {
            return ResponseEntity.status(401).body("not authenticated");
        }

        try {
            Jws<Claims> claimsJws = tokenProvider.validateAndParse(token);
            Claims claims = claimsJws.getBody();

            UUID userId = UUID.fromString(claims.getSubject());
            String orgClaim = (String) claims.get("org");
            UUID organizationId = orgClaim != null ? UUID.fromString(orgClaim) : null;
            String role = claims.get("role", String.class);

            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new RuntimeException("user not found"));

            return ResponseEntity.ok(new UserInfo(
                    user.getId(),
                    user.getEmail(),
                    user.getName(),
                    user.getLoginMethod(),
                    organizationId,
                    role
            ));

        } catch (Exception e) {
            return ResponseEntity.status(401).body("invalid token");
        }
    }
}
