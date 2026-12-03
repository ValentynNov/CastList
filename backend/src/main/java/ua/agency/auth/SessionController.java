package ua.agency.auth;

import org.springframework.security.core.Authentication;
import java.util.Map;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
public class SessionController {
    @GetMapping("/session/csrf")
    public Map<String,String> csrf(CsrfToken csrf) {
        return Map.of("token", csrf.getToken(), "header", csrf.getHeaderName());
    }

    @GetMapping("/api/session")
    public Map<String,String> session(Authentication principal, CsrfToken csrf) {
        boolean model = principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_MODEL"));
        return Map.of("manager", principal.getName(), "role", model ? "MODEL" : "MANAGER", "token", csrf.getToken(), "header", csrf.getHeaderName());
    }
}
