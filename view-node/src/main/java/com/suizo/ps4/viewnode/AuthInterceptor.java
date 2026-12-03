package com.suizo.ps4.viewnode;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final SecretKey signingKey;

    public AuthInterceptor(@Value("${jwt.secret}") String secret) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }



    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {

        HttpSession session = request.getSession(false);
        String token = (session != null) ? (String) session.getAttribute(CurrentUser.SESSION_TOKEN_KEY) : null;


        if (token == null || token.isBlank()) {
            response.sendRedirect("/login");
            return false;
        }


        CurrentUser user;


        try {


            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .clockSkewSeconds(60) // tolerates minor clock drift across VMs
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();



            // gets information from claim and passes to extractUser
            user = extractUser(claims);


        } catch (JwtException | IllegalArgumentException e) {
            session.invalidate();
            response.sendRedirect("/login?error=Session+expired");
            return false;
        }



        String path = request.getRequestURI();


        if (path.startsWith("/student") && !user.isStudent()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Student access required");
            return false;
        }

        if (path.startsWith("/faculty") && !user.isFaculty()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Faculty access required");
            return false;
        }

        if (path.startsWith("/admin") && !user.isAdmin()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Admin access required");
            return false;
        }


        // this happens while dashboard is called in AuthController redirectByRole()
        request.setAttribute(CurrentUser.REQUEST_USER_ATTR, user);
        return true;


    }


    // after being called, it gets the information sent
    private CurrentUser extractUser(Claims claims) {

        String usernameClaim = claims.get("username", String.class);
        Number userIdClaim = claims.get("userId", Number.class);


        String username = (usernameClaim != null) ? usernameClaim : claims.getSubject();
        long userId = (userIdClaim != null)
                ? userIdClaim.longValue()
                : Long.parseLong(claims.getSubject());


        String role = claims.get("role", String.class);
        Number refClaim = claims.get("referenceId", Number.class);
        int referenceId = (refClaim != null) ? refClaim.intValue() : 0;

        return new CurrentUser(userId, username, role, referenceId);
    }
}