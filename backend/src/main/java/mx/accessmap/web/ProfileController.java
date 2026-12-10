package mx.accessmap.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mx.accessmap.dto.ProfileDtos.*;
import mx.accessmap.dto.ReportDtos.ReportDto;
import mx.accessmap.model.User;
import mx.accessmap.service.ProfileService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Perfil del usuario que inició sesión (cualquier rol). */
@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService service;

    @GetMapping
    public ProfileDto get(@AuthenticationPrincipal User user) {
        return service.get(user);
    }

    @PutMapping
    public ProfileDto update(@AuthenticationPrincipal User user, @Valid @RequestBody ProfileUpdateRequest req) {
        return service.update(user, req);
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal User user, @Valid @RequestBody PasswordChangeRequest req) {
        service.changePassword(user, req);
    }

    @GetMapping("/reviews")
    public List<MyReviewDto> reviews(@AuthenticationPrincipal User user) {
        return service.myReviews(user);
    }

    @GetMapping("/reports")
    public List<ReportDto> reports(@AuthenticationPrincipal User user) {
        return service.myReports(user);
    }
}
