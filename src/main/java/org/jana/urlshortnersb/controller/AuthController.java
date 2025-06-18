package org.jana.urlshortnersb.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.mail.MessagingException;
import lombok.AllArgsConstructor;
import org.jana.urlshortnersb.dtos.LoginRequest;
import org.jana.urlshortnersb.dtos.RegisterRequest;
import org.jana.urlshortnersb.models.User;
import org.jana.urlshortnersb.security.jwt.JwtAuthenticationResponse;
import org.jana.urlshortnersb.security.jwt.JwtUtils;
import org.jana.urlshortnersb.service.UserDetailsImpl;
import org.jana.urlshortnersb.service.UserService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.time.Duration;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;
import jakarta.transaction.Transactional;

import org.jana.urlshortnersb.models.PasswordResetToken;
import org.jana.urlshortnersb.models.User;
import org.jana.urlshortnersb.repository.PasswordResetTokenRepository;
import org.jana.urlshortnersb.repository.UserRepository;
import org.jana.urlshortnersb.service.EmailService;
import org.springframework.security.crypto.password.PasswordEncoder;

@RestController
@RequestMapping("/api/auth")
@AllArgsConstructor
public class AuthController {

    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    private UserService userService;
    private JwtUtils jwtUtils;
    private UserDetailsService userDetailsService;

    @PostMapping("/public/login")
    public ResponseEntity<?> loginUser(@RequestBody LoginRequest loginRequest, HttpServletResponse response) {
        JwtAuthenticationResponse tokens = userService.authenticateUser(loginRequest);
        
        // Set refresh token as HttpOnly cookie
        ResponseCookie refreshCookie = ResponseCookie.from("refreshToken", tokens.getRefreshToken())
            .httpOnly(true)
            .secure(true)  // Enable in production
            .path("/")
            .maxAge(Duration.ofDays(7).toSeconds())
            .sameSite("Strict")
            .build();
        
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());
        
        // Return only access token in response body
        return ResponseEntity.ok(Collections.singletonMap("accessToken", tokens.getAccessToken()));
    }

    @PostMapping("/public/register")
    public ResponseEntity<?> registerUser(@RequestBody RegisterRequest registerRequest){
        User user = new User();
        user.setUsername(registerRequest.getUsername());
        user.setPassword(registerRequest.getPassword());
        user.setEmail(registerRequest.getEmail());
        user.setRole("ROLE_USER");
        userService.registerUser(user);
        return ResponseEntity.ok("User registered successfully");
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refreshToken(@CookieValue(name = "refreshToken", required = false) String refreshToken) {
        if (refreshToken == null || refreshToken.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Refresh token is missing");
        }
        
        try {
            if (!jwtUtils.validateToken(refreshToken)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid refresh token");
            }
            
            String username = jwtUtils.getUserNameFromJwtToken(refreshToken);
            UserDetailsImpl userDetails = (UserDetailsImpl) userDetailsService.loadUserByUsername(username);
            String newAccessToken = jwtUtils.generateAccessToken(userDetails);
            
            // Return new access token in response body
            return ResponseEntity.ok(Collections.singletonMap("accessToken", newAccessToken));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Error refreshing token: " + e.getMessage());
        }
    }    @PostMapping("/public/forgot-password")
    @Transactional
    public ResponseEntity<?> forgotPassword(@RequestBody ForgotPasswordRequest request) {
        Optional<User> userOpt = userRepository.findByEmail(request.getEmail());
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("User not found");
        }
        User user = userOpt.get();        // Delete any existing token for this user
        passwordResetTokenRepository.deleteByUserId(user.getId());

        // Generate token
        String token = UUID.randomUUID().toString();
        PasswordResetToken resetToken = new PasswordResetToken(token, user);
        passwordResetTokenRepository.save(resetToken);

        try {
            // Send email
            emailService.sendPasswordResetEmail(user.getEmail(), token);
            return ResponseEntity.ok("Password reset email sent");
        } catch (MessagingException e) {
            // Log the error
            System.err.println("Failed to send password reset email: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Failed to send password reset email. Please try again later.");
        }
    }

    // Inner class for forgot password request
    static class ForgotPasswordRequest {
        private String email;

        // Getter and setter
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
    }

    @PostMapping("/public/reset-password")
    public ResponseEntity<?> resetPassword(@RequestBody ResetPasswordRequest request) {
        // Validate token
        Optional<PasswordResetToken> tokenOpt = passwordResetTokenRepository.findByToken(request.getToken());
        if (tokenOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid token");
        }

        PasswordResetToken token = tokenOpt.get();
        if (token.isExpired()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Token expired");
        }

        // Update password
        User user = token.getUser();
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        // Delete token
        passwordResetTokenRepository.delete(token);

        return ResponseEntity.ok("Password reset successfully");
    }

    // Inner class for reset password request
    static class ResetPasswordRequest {
        private String token;
        private String newPassword;

        // Getters and setters
        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }
        public String getNewPassword() { return newPassword; }
        public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
    }
}
