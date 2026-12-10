package mx.accessmap.service;

import lombok.RequiredArgsConstructor;
import mx.accessmap.dto.ProfileDtos.*;
import mx.accessmap.dto.ReportDtos.ReportDto;
import mx.accessmap.model.ReportStatus;
import mx.accessmap.model.User;
import mx.accessmap.repository.ReportRepository;
import mx.accessmap.repository.ReviewRepository;
import mx.accessmap.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Cuenta propia: datos, contraseña y actividad (reseñas y reportes). Cada usuario solo ve lo suyo. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileService {

    private final UserRepository users;
    private final ReviewRepository reviews;
    private final ReportRepository reports;
    private final PasswordEncoder encoder;

    public ProfileDto get(User user) {
        return ProfileDto.of(user, reviews.countByUserId(user.getId()), reports.countByUserId(user.getId()),
                reports.countByUserIdAndStatus(user.getId(), ReportStatus.ABIERTO));
    }

    @Transactional
    public ProfileDto update(User current, ProfileUpdateRequest req) {
        User u = load(current);
        u.setName(req.name().trim());
        return get(u);
    }

    @Transactional
    public void changePassword(User current, PasswordChangeRequest req) {
        User u = load(current);
        if (!encoder.matches(req.currentPassword(), u.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña actual no es correcta");
        }
        u.setPassword(encoder.encode(req.newPassword()));
    }

    public List<MyReviewDto> myReviews(User user) {
        return reviews.findByUserIdOrderByCreatedAtDesc(user.getId()).stream().map(MyReviewDto::of).toList();
    }

    public List<ReportDto> myReports(User user) {
        return reports.findByUserIdOrderByCreatedAtDesc(user.getId()).stream().map(ReportDto::of).toList();
    }

    /** El usuario del token viene de otra sesión de Hibernate: se vuelve a cargar para poder modificarlo. */
    private User load(User current) {
        return users.findById(current.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
    }
}
