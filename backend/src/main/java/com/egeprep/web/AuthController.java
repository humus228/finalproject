package com.egeprep.web;

import com.egeprep.dto.AuthDtos;
import com.egeprep.security.AuthUserDetails;
import com.egeprep.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public AuthDtos.AuthResponse register(@Valid @RequestBody AuthDtos.RegisterRequest body) {
        AuthDtos.AuthResult result = authService.register(body);
        return new AuthDtos.AuthResponse(
                result.accessToken(), "Bearer",
                result.user().userId(), result.user().email(),
                result.user().displayName(), result.user().role());
    }

    @PostMapping("/login")
    public AuthDtos.AuthResponse login(@Valid @RequestBody AuthDtos.LoginRequest body) {
        AuthDtos.AuthResult result = authService.login(body);
        return new AuthDtos.AuthResponse(
                result.accessToken(), "Bearer",
                result.user().userId(), result.user().email(),
                result.user().displayName(), result.user().role());
    }

    @GetMapping("/me")
    public AuthDtos.MeResponse me(@org.springframework.security.core.annotation.AuthenticationPrincipal AuthUserDetails user) {
        AuthDtos.UserProfile profile = authService.me(user.id());
        return new AuthDtos.MeResponse(profile.userId(), profile.email(), profile.displayName(), profile.role());
    }
}
