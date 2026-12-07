package mx.accessmap.web;

import lombok.RequiredArgsConstructor;
import mx.accessmap.dto.PlaceDtos.Stats;
import mx.accessmap.dto.ReportDtos.ReportDto;
import mx.accessmap.model.ReportStatus;
import mx.accessmap.model.User;
import mx.accessmap.service.PlaceService;
import mx.accessmap.service.ReportService;
import mx.accessmap.service.ReviewService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Reportes, reseñas (borrado) y estadísticas generales. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CommunityController {

    private final ReportService reportService;
    private final ReviewService reviewService;
    private final PlaceService placeService;

    @GetMapping("/reports")
    public List<ReportDto> reports(@RequestParam(required = false) ReportStatus status) {
        return reportService.list(status);
    }

    @PatchMapping("/reports/{id}/resolve")
    public ReportDto resolve(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return reportService.resolve(id, user);
    }

    @DeleteMapping("/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReview(@PathVariable Long id, @AuthenticationPrincipal User user) {
        reviewService.delete(id, user);
    }

    @GetMapping("/stats")
    public Stats stats() {
        return placeService.stats();
    }
}
