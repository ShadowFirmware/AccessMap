package mx.accessmap.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.accessmap.model.Category;
import mx.accessmap.model.PlaceCategory;
import mx.accessmap.repository.PlaceCategoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Siembra el catálogo con las categorías base que falten. No toca las que el superadministrador ya editó. */
@Component
@Order(1)
@RequiredArgsConstructor
@Slf4j
public class CategorySeeder implements CommandLineRunner {

    private final PlaceCategoryRepository categories;

    @Override
    public void run(String... args) {
        int added = 0;
        for (Category c : Category.values()) {
            if (categories.existsById(c.name())) continue;
            categories.save(new PlaceCategory(c.name(), c.label(), c.icon(), c.ordinal()));
            added++;
        }
        if (added > 0) log.info("Catálogo de categorías: {} categorías base agregadas", added);
    }
}
