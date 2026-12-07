package mx.accessmap.service;

import lombok.RequiredArgsConstructor;
import mx.accessmap.dto.CategoryDtos.CategoryDto;
import mx.accessmap.dto.CategoryDtos.CategoryRequest;
import mx.accessmap.model.PlaceCategory;
import mx.accessmap.repository.PlaceCategoryRepository;
import mx.accessmap.repository.PlaceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** CRUD del catálogo de categorías. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

    private final PlaceCategoryRepository categories;
    private final PlaceRepository places;

    public List<CategoryDto> list() {
        Map<String, Long> counts = places.countGroupedByCategory().stream()
                .collect(Collectors.toMap(r -> (String) r[0], r -> (Long) r[1]));
        return categories.findAllByOrderBySortOrderAscLabelAsc().stream()
                .map(c -> CategoryDto.of(c, counts.getOrDefault(c.getCode(), 0L)))
                .toList();
    }

    /** Valida la categoría de un lugar nuevo o editado. Se permite conservar una inactiva que ya tenía. */
    public void requireUsable(String code, String current) {
        if (code != null && code.equals(current) && categories.existsById(code)) return;
        if (code == null || !categories.existsByCodeAndActiveTrue(code)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La categoría no existe o está desactivada");
        }
    }

    @Transactional
    public CategoryDto create(CategoryRequest req) {
        if (req.code() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La clave es obligatoria");
        }
        if (categories.existsById(req.code())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una categoría con esa clave");
        }
        int order = req.sortOrder() != null ? req.sortOrder() : (int) categories.count();
        PlaceCategory c = new PlaceCategory(req.code(), req.label().trim(), req.icon().trim(), order);
        c.setActive(req.active());
        return CategoryDto.of(categories.save(c), 0);
    }

    @Transactional
    public CategoryDto update(String code, CategoryRequest req) {
        PlaceCategory c = find(code);
        c.setLabel(req.label().trim());
        c.setIcon(req.icon().trim());
        c.setActive(req.active());
        if (req.sortOrder() != null) c.setSortOrder(req.sortOrder());
        return CategoryDto.of(c, places.countByCategory(code));
    }

    @Transactional
    public void delete(String code) {
        PlaceCategory c = find(code);
        if (c.isBuiltIn()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Es una categoría base de OpenStreetMap: puedes desactivarla, pero no eliminarla");
        }
        long used = places.countByCategory(code);
        if (used > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Hay " + used + " lugares con esta categoría: desactívala en lugar de eliminarla");
        }
        categories.delete(c);
    }

    private PlaceCategory find(String code) {
        return categories.findById(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoría no encontrada"));
    }
}
