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
 * Crea la cuenta de administrador la primera vez que arranca la aplicación.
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

    @Value("${app.admin.email}")
    private String adminEmail;

    @Value("${app.admin.password}")
    private String adminPassword;

    @Value("${app.admin.name:Administrador}")
    private String adminName;

    @Override
    public void run(String... args) {
        if (users.existsByEmailIgnoreCase(adminEmail)) return;
        users.save(new User(adminName, adminEmail.trim().toLowerCase(), encoder.encode(adminPassword), Role.ADMIN));
        if (DEV_PASSWORD.equals(adminPassword)) {
            log.warn("Se creó el administrador {} con la contraseña de desarrollo. " +
                    "Define ADMIN_PASSWORD (y ADMIN_EMAIL) antes de usar la app en serio.", adminEmail);
        } else {
            log.info("Cuenta de administrador creada: {}", adminEmail);
        }
    }
}
