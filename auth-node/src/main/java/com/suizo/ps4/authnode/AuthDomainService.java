package com.suizo.ps4.authnode;

import com.suizo.ps4.authnode.domain.*;
import com.suizo.ps4.authnode.repository.UserRepository;
import com.suizo.ps4.authnode.JwtService;
import com.suizo.ps4.grpc.enrollment.*;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuthDomainService {

    public record AuthResult(String token, String username, Role role, Integer referenceId) {}
    public record TokenValidationResult(boolean valid, long userId, String username, String role, int referenceId) {}

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @GrpcClient("enrollment-service")
    private EnrollmentServiceGrpc.EnrollmentServiceBlockingStub enrollmentStub;



    public AuthDomainService(UserRepository userRepository, JwtService jwtService) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
    }



    @Transactional
    public AuthResult register(String username, String password, String roleStr, int referenceId) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password is required");
        }
        if (password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters");
        }

        Role role = parseRole(roleStr);
        int resolvedRefId = resolveDomainId(role, username, referenceId);
        String normalizedUsername = String.valueOf(resolvedRefId);

        if (userRepository.existsByUsername(normalizedUsername)) {
            throw new StatusRuntimeException(
                    Status.ALREADY_EXISTS.withDescription("Account already exists for ID: " + normalizedUsername)
            );
        }
        if (userRepository.existsByRoleAndReferenceId(role, resolvedRefId)) {
            throw new StatusRuntimeException(
                    Status.ALREADY_EXISTS.withDescription(role + " ID " + resolvedRefId + " already has an account")
            );
        }

        verifyProfileExists(role, resolvedRefId);

        String hash = passwordEncoder.encode(password);
        User saved = userRepository.save(new User(normalizedUsername, hash, role, resolvedRefId));
        String token = jwtService.generateToken(saved);

        return new AuthResult(token, saved.getUsername(), saved.getRole(), saved.getReferenceId());
    }



    private int resolveDomainId(Role role, String username, int referenceId) {
        boolean hasUsername = username != null && !username.isBlank();

        if (hasUsername) {
            int parsedId;
            try {
                parsedId = Integer.parseInt(username.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(role + " username must be a valid numeric ID");
            }
            if (parsedId <= 0) {
                throw new IllegalArgumentException("Valid " + role + " ID is required");
            }
            if (referenceId > 0 && referenceId != parsedId) {
                throw new IllegalArgumentException("Username must match reference_id");
            }
            return parsedId;
        }

        if (referenceId > 0) {
            return referenceId;
        }

        throw new IllegalArgumentException(role + " ID is required as username");
    }



    private void verifyProfileExists(Role role, int referenceId) {
        try {
            switch (role) {
                case STUDENT -> enrollmentStub.getStudentProfile(
                        GetStudentRequest.newBuilder().setStudentId(referenceId).build()
                );
                case FACULTY -> {
                    FacultyExistsResponse resp = enrollmentStub.verifyFacultyExists(
                            GetFacultyRequest.newBuilder().setFacultyId(referenceId).build()
                    );
                    if (!resp.getExists()) {
                        throw new StatusRuntimeException(
                                Status.NOT_FOUND.withDescription("Faculty ID not found: " + referenceId)
                        );
                    }
                }
                case ADMIN -> enrollmentStub.getAdminProfile(
                        GetAdminRequest.newBuilder().setAdminId(referenceId).build()
                );
            }
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                throw new StatusRuntimeException(
                        Status.NOT_FOUND.withDescription(role + " profile not found for ID: " + referenceId)
                );
            }
            throw new StatusRuntimeException(
                    Status.UNAVAILABLE.withDescription("enrollment-node error: " + e.getStatus().getDescription())
            );
        }
    }




    // called by AuthGrpcService and accesses UserRepository

    @Transactional(readOnly = true)
    public AuthResult login(String username, String password) {

        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Username and password are required");
        }



        String normalizedUsername = username.trim().toLowerCase();


        User user = userRepository.findByUsername(normalizedUsername)
                .orElseThrow(() -> new StatusRuntimeException(
                        Status.UNAUTHENTICATED.withDescription("Invalid username or password")
                ));



        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new StatusRuntimeException(
                    Status.UNAUTHENTICATED.withDescription("Invalid username or password")
            );
        }


        // creates token for current user from JwtService
        String token = jwtService.generateToken(user);


        // returns with current user details, sends to AuthGrpcService
        return new AuthResult(token, user.getUsername(), user.getRole(), user.getReferenceId());

    }



    @Transactional
    public AuthResult oauthLogin(String provider, String email) {
        if (provider == null || provider.isBlank() || email == null || email.isBlank()) {
            throw new IllegalArgumentException("Provider and email are required");
        }

        String normalizedEmail = email.trim().toLowerCase();
        User user = userRepository.findByUsername(normalizedEmail)
                .orElseGet(() -> userRepository.save(
                        new User(
                                normalizedEmail,
                                passwordEncoder.encode(UUID.randomUUID().toString()),
                                Role.STUDENT,
                                null
                        )
                ));

        String token = jwtService.generateToken(user);
        return new AuthResult(token, user.getUsername(), user.getRole(), user.getReferenceId());
    }



    public TokenValidationResult validateToken(String token) {
        if (token == null || token.isBlank()) {
            return new TokenValidationResult(false, 0L, "", "", 0);
        }
        try {
            Claims claims = jwtService.parseClaims(token);
            long userId = claims.get("userId", Number.class).longValue();
            String username = claims.getSubject();
            String role = claims.get("role", String.class);
            Number refClaim = claims.get("referenceId", Number.class);
            int referenceId = refClaim != null ? refClaim.intValue() : 0;
            return new TokenValidationResult(true, userId, username, role, referenceId);
        } catch (JwtException | IllegalArgumentException | NullPointerException e) {
            return new TokenValidationResult(false, 0L, "", "", 0);
        }
    }



    private Role parseRole(String roleStr) {
        if (roleStr == null || roleStr.isBlank()) {
            throw new IllegalArgumentException("Role is required (STUDENT, FACULTY, ADMIN)");
        }
        try {
            return Role.valueOf(roleStr.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid role: " + roleStr + ". Allowed: STUDENT, FACULTY, ADMIN");
        }
    }


}