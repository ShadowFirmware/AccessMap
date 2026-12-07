package mx.accessmap.service;

import lombok.RequiredArgsConstructor;
import mx.accessmap.dto.UserAdminDtos.AdminUserDto;
import mx.accessmap.dto.UserAdminDtos.UserCreateRequest;
import mx.accessmap.dto.UserAdminDtos.UserUpdateRequest;
import mx.accessmap.model.Role;
import mx.accessmap.model.User;
import mx.accessmap.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** CRUD del catálogo de usuarios. Solo lo usa el superadministrador. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserAdminService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JdbcTemplate jdbc;

    public List<AdminUserDto> list(String q, Role role) {
        String text = q == null ? "" : q.trim().toLowerCase();
        return users.findAll(Sort.by("createdAt").descending()).stream()
                .filter(u -> role == null || u.getRole() == role)
                .filter(u -> text.isEmpty() || u.getName().toLowerCase().contains(text) || u.getEmail().contains(text))
                .map(AdminUserDto::of)
                .toList();
    }

    public AdminUserDto get(Long id) {
        return AdminUserDto.of(find(id));
    }

    @Transactional
    public AdminUserDto create(UserCreateRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta con ese correo");
        }
        return AdminUserDto.of(users.save(new User(req.name().trim(), email, encoder.encode(req.password()), req.role())));
    }

    @Transactional
    public AdminUserDto update(Long id, UserUpdateRequest req, User current) {
        User u = find(id);
        String email = req.email().trim().toLowerCase();
        if (!email.equalsIgnoreCase(u.getEmail()) && users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta con ese correo");
        }
        boolean self = u.getId().equals(current.getId());
        if (self && (req.role() != Role.SUPERADMIN || !req.active())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No puedes quitarte el rol de superadministrador ni desactivar tu propia cuenta");
        }
        String password = req.password() == null ? "" : req.password();
        if (!password.isBlank() && password.length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña debe tener entre 6 y 72 caracteres");
        }
        u.setName(req.name().trim());
        u.setEmail(email);
        u.setRole(req.role());
        u.setActive(req.active());
        if (!password.isBlank()) u.setPassword(encoder.encode(password));
        return AdminUserDto.of(u);
    }

    /**
     * Elimina la cuenta con sus reseñas y reportes. Los lugares que agregó o editó se conservan
     * (son información de la comunidad), solo se quita la referencia al autor.
     */
    @Transactional
    public void delete(Long id, User current) {
        User u = find(id);
        if (u.getId().equals(current.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No puedes eliminar tu propia cuenta");
        }
        jdbc.update("delete from reviews where user_id = ?", id);
        jdbc.update("delete from reports where user_id = ?", id);
        jdbc.update("update reports set resolved_by = null where resolved_by = ?", id);
        jdbc.update("update places set created_by = null where created_by = ?", id);
        jdbc.update("update places set updated_by = null where updated_by = ?", id);
        users.delete(u);
    }

    private User find(Long id) {
        return users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
    }
}
