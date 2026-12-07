package mx.accessmap.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mx.accessmap.dto.UserAdminDtos.AdminUserDto;
import mx.accessmap.dto.UserAdminDtos.UserCreateRequest;
import mx.accessmap.dto.UserAdminDtos.UserUpdateRequest;
import mx.accessmap.model.Role;
import mx.accessmap.model.User;
import mx.accessmap.service.UserAdminService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Catálogo de usuarios: alta, consulta, edición (rol, estado, contraseña) y baja. */
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('SUPERADMIN')")
@RequiredArgsConstructor
public class UserAdminController {

    private final UserAdminService service;

    @GetMapping
    public List<AdminUserDto> list(@RequestParam(required = false) String q,
                                   @RequestParam(required = false) Role role) {
        return service.list(q, role);
    }

    @GetMapping("/{id}")
    public AdminUserDto get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminUserDto create(@Valid @RequestBody UserCreateRequest req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public AdminUserDto update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest req,
                               @AuthenticationPrincipal User current) {
        return service.update(id, req, current);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal User current) {
        service.delete(id, current);
    }
}
