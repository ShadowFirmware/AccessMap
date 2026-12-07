package mx.accessmap.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.accessmap.model.Role;
import mx.accessmap.model.User;
import mx.accessmap.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Crea la cuenta de superadministrador la primera vez que arranca la aplicación.
 * Si la cuenta ya existe con un rol menor (versiones anteriores la creaban como ADMIN), la promueve.
 * Los lugares reales se importan de OpenStreetMap (ver {@code OsmImportService});
 * no se cargan lugares, usuarios, reseñas ni reportes inventados.
 */
@Component
@org.springframework.core.annotation.Order(1)
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private static final String DEV_PASSWORD = "cambiar-esta-contrasena";

    private final UserRepository users;
    private final PasswordEncoder encoder;

    @Value("${app.superadmin.email}")
    private String email;

    @Value("${app.superadmin.password}")
    private String password;

    @Value("${app.superadmin.name:Superadministrador}")
    private String name;

    @Override
    public void run(String... args) {
        String normalized = email.trim().toLowerCase();
        var existing = users.findByEmailIgnoreCase(normalized);
        if (existing.isPresent()) {
            User u = existing.get();
            if (u.getRole() != Role.SUPERADMIN || !u.isActive()) {
                u.setRole(Role.SUPERADMIN);
                u.setActive(true);
                users.save(u);
                log.info("La cuenta {} ahora es superadministrador", normalized);
            }
            return;
        }
        users.save(new User(name, normalized, encoder.encode(password), Role.SUPERADMIN));
        if (DEV_PASSWORD.equals(password)) {
            log.warn("Se creó el superadministrador {} con la contraseña de desarrollo. " +
                    "Define SUPERADMIN_PASSWORD (y SUPERADMIN_EMAIL) antes de usar la app en serio.", normalized);
        } else {
            log.info("Cuenta de superadministrador creada: {}", normalized);
        }
    }
}
