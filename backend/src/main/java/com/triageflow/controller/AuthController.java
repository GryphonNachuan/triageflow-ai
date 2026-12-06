package com.triageflow.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.triageflow.common.ApiResponse;
import com.triageflow.config.JwtService;
import com.triageflow.mapper.SysUserMapper;
import com.triageflow.model.entity.SysUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public record LoginRequest(
            @NotBlank(message = "username is required") String username,
            @NotBlank(message = "password is required") String password
    ) {}

    public record DemoSwitchRequest(
            @NotBlank(message = "role is required") String role
    ) {}

    public record AuthTokenVO(
            String token,
            String username,
            String role,
            String displayName
    ) {}

    @PostMapping("/login")
    public ApiResponse<AuthTokenVO> login(@Valid @RequestBody LoginRequest request) {
        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, request.username().trim())
        );
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid username or password");
        }
        String token = jwtService.generateToken(user.getUsername(), user.getRole(), user.getDisplayName());
        return ApiResponse.ok(new AuthTokenVO(token, user.getUsername(), user.getRole(), user.getDisplayName()));
    }

    @PostMapping("/demo-switch")
    public ApiResponse<AuthTokenVO> demoSwitch(@Valid @RequestBody DemoSwitchRequest request) {
        String targetRole = request.role().trim().toUpperCase();
        if (!targetRole.equals("ADMIN") && !targetRole.equals("TSE")) {
            throw new IllegalArgumentException("Role must be ADMIN or TSE");
        }
        String username = targetRole.equals("ADMIN") ? "admin" : "tse";
        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username)
        );
        String displayName = (user != null && user.getDisplayName() != null)
                ? user.getDisplayName()
                : (targetRole.equals("ADMIN") ? "Demo Admin" : "Demo TSE");

        String token = jwtService.generateToken(username, targetRole, displayName);
        return ApiResponse.ok(new AuthTokenVO(token, username, targetRole, displayName));
    }

    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return ApiResponse.ok(Map.of(
                    "authenticated", false,
                    "username", "guest",
                    "role", "TSE",
                    "displayName", "Guest TSE"
            ));
        }
        String role = authentication.getAuthorities().stream()
                .map(a -> a.getAuthority().replace("ROLE_", ""))
                .findFirst()
                .orElse("TSE");
        return ApiResponse.ok(Map.of(
                "authenticated", true,
                "username", authentication.getName(),
                "role", role
        ));
    }
}
