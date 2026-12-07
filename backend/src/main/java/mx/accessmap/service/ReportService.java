package mx.accessmap.service;

import lombok.RequiredArgsConstructor;
import mx.accessmap.dto.ReportDtos.ReportDto;
import mx.accessmap.dto.ReportDtos.ReportRequest;
import mx.accessmap.model.Place;
import mx.accessmap.model.Report;
import mx.accessmap.model.ReportStatus;
import mx.accessmap.model.User;
import mx.accessmap.repository.ReportRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private final ReportRepository reports;
    private final PlaceService placeService;

    public List<ReportDto> list(ReportStatus status) {
        var list = status == null ? reports.findAllByOrderByCreatedAtDesc() : reports.findByStatusOrderByCreatedAtDesc(status);
        return list.stream().map(ReportDto::of).toList();
    }

    @Transactional
    public ReportDto create(Long placeId, ReportRequest req, User user) {
        Place place = placeService.find(placeId);
        Report r = new Report();
        r.setPlace(place);
        r.setUser(user);
        r.setType(req.type());
        r.setDescription(req.description() == null || req.description().isBlank() ? null : req.description().trim());
        place.getReports().add(r);
        return ReportDto.of(reports.save(r));
    }

    /** Lo puede resolver un administrador o la persona que levantó el reporte. */
    @Transactional
    public ReportDto resolve(Long id, User user) {
        Report r = reports.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reporte no encontrado"));
        if (!user.isAdmin() && !r.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo un administrador o quien hizo el reporte puede resolverlo");
        }
        if (r.getStatus() == ReportStatus.ABIERTO) {
            r.setStatus(ReportStatus.RESUELTO);
            r.setResolvedAt(Instant.now());
            r.setResolvedBy(user);
        }
        return ReportDto.of(r);
    }
}
