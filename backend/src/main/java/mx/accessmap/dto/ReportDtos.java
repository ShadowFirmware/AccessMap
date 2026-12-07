package mx.accessmap.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mx.accessmap.model.Category;
import mx.accessmap.model.Report;
import mx.accessmap.model.ReportStatus;
import mx.accessmap.model.ReportType;

import java.time.Instant;

public final class ReportDtos {

    private ReportDtos() {}

    public record ReportRequest(
            @NotNull(message = "Indica el tipo de problema") ReportType type,
            @Size(max = 500) String description) {}

    public record ReportDto(
            Long id, Long placeId, String placeName, Category placeCategory,
            Long userId, String author, ReportType type, String description,
            ReportStatus status, Instant createdAt, Instant resolvedAt, String resolvedBy) {

        public static ReportDto of(Report r) {
            return new ReportDto(r.getId(), r.getPlace().getId(), r.getPlace().getName(), r.getPlace().getCategory(),
                    r.getUser().getId(), r.getUser().getName(), r.getType(), r.getDescription(),
                    r.getStatus(), r.getCreatedAt(), r.getResolvedAt(),
                    r.getResolvedBy() != null ? r.getResolvedBy().getName() : null);
        }
    }
}
