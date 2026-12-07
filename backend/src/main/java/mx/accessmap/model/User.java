package mx.accessmap.model;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR) // VARCHAR y no ENUM de SQL: así se pueden agregar valores nuevos
    @Column(nullable = false, length = 20)
    private Role role = Role.USER;

    /** Cuenta activa. Una cuenta desactivada no puede iniciar sesión y sus tokens dejan de valer. */
    // Nullable para que "ddl-auto: update" pueda agregar la columna a una tabla con filas; null = activa.
    @Column
    private Boolean active = true;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public User(String name, String email, String password, Role role) {
        this.name = name;
        this.email = email;
        this.password = password;
        this.role = role;
    }

    /** Moderador o superadministrador. */
    public boolean isAdmin() {
        return role.includes(Role.ADMIN);
    }

    public boolean isSuperAdmin() {
        return role == Role.SUPERADMIN;
    }

    public boolean isActive() {
        return !Boolean.FALSE.equals(active);
    }

    /** Jerarquía: un SUPERADMIN también tiene ROLE_ADMIN y ROLE_USER, y un ADMIN también ROLE_USER. */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Arrays.stream(Role.values())
                .filter(role::includes)
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r.name()))
                .toList();
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return isActive();
    }
}
