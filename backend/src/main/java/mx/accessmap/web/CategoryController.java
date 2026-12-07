package mx.accessmap.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mx.accessmap.dto.CategoryDtos.CategoryDto;
import mx.accessmap.dto.CategoryDtos.CategoryRequest;
import mx.accessmap.service.CategoryService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Catálogo de categorías: lectura pública, administración solo del superadministrador. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService service;

    @GetMapping("/categories")
    public List<CategoryDto> list() {
        return service.list();
    }

    @PostMapping("/admin/categories")
    @PreAuthorize("hasRole('SUPERADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryDto create(@Valid @RequestBody CategoryRequest req) {
        return service.create(req);
    }

    @PutMapping("/admin/categories/{code}")
    @PreAuthorize("hasRole('SUPERADMIN')")
    public CategoryDto update(@PathVariable String code, @Valid @RequestBody CategoryRequest req) {
        return service.update(code, req);
    }

    @DeleteMapping("/admin/categories/{code}")
    @PreAuthorize("hasRole('SUPERADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String code) {
        service.delete(code);
    }
}
