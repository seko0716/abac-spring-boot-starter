package ru.seko0716.abac.blog.api;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.seko0716.abac.blog.security.JwtService;

import java.util.List;

/**
 * Demo sign-in: any username with any roles gets a token. A real service would check credentials here.
 */
@RestController
@RequestMapping("/api/v1/sign-in")
public class SignInController {

    private final JwtService jwtService;

    public SignInController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @PostMapping
    public String signIn(@RequestBody SignInRequest request) {
        return jwtService.issue(request.username(), request.roles() == null ? List.of() : request.roles());
    }

    public record SignInRequest(String username, List<String> roles) {
    }
}
