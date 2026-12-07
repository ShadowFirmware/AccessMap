package mx.accessmap.service;

import lombok.RequiredArgsConstructor;
import mx.accessmap.dto.AuthDtos.AuthResponse;
import mx.accessmap.dto.AuthDtos.LoginRequest;
import mx.accessmap.dto.AuthDtos.RegisterRequest;
import mx.accessmap.dto.AuthDtos.UserDto;
import mx.accessmap.model.Role;
import mx.accessmap.model.User;
import mx.accessmap.repository.UserRepository;
import mx.accessmap.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta con ese correo");
        }
        User user = users.save(new User(req.name().trim(), email, passwordEncoder.encode(req.password()), Role.USER));
        return new AuthResponse(jwtService.generate(user), UserDto.of(user));
    }

    public AuthResponse login(LoginRequest req) {
        var auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.email().trim().toLowerCase(), req.password()));
        User user = (User) auth.getPrincipal();
        return new AuthResponse(jwtService.generate(user), UserDto.of(user));
    }
}
