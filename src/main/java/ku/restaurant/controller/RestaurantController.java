package ku.restaurant.controller;

import jakarta.validation.Valid;
import ku.restaurant.dto.RestaurantRequest;
import ku.restaurant.entity.Restaurant;
import ku.restaurant.service.RestaurantService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static ku.restaurant.util.LogSanitizer.sanitize;

@RestController
@RequestMapping("/api")
public class RestaurantController {

    private static final Logger logger = LoggerFactory.getLogger(RestaurantController.class);

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> SORTABLE_FIELDS =
            Set.of("name", "rating", "location", "createdAt");

    private final RestaurantService service;

    @Autowired
    public RestaurantController(RestaurantService service) {
        this.service = service;
    }

    // Lab 6: pagination
    @GetMapping("/restaurants")
    public Page<Restaurant> getAllRestaurants(
            @RequestParam(value = "offset", required = false) Integer offset,
            @RequestParam(value = "pageSize", required = false) Integer pageSize,
            @RequestParam(value = "sortBy", required = false) String sortBy) {

        if (null == offset) offset = 0;
        if (null == pageSize) pageSize = 10;
        if (!StringUtils.hasText(sortBy)) sortBy = "name";

        // reject values that would let a client dump the whole table or sort by any column
        if (offset < 0)
            throw new IllegalArgumentException("offset must be 0 or more");
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE)
            throw new IllegalArgumentException("pageSize must be between 1 and " + MAX_PAGE_SIZE);
        if (!SORTABLE_FIELDS.contains(sortBy))
            throw new IllegalArgumentException("sortBy must be one of " + SORTABLE_FIELDS);

        return service.getRestaurantsPage(PageRequest.of(offset, pageSize, Sort.by(sortBy)));
    }

    @GetMapping("/restaurants/{id}")
    public Restaurant getRestaurantById(@PathVariable UUID id) {
        return service.getRestaurantById(id);
    }

    @PostMapping("/restaurants")
    public Restaurant create(@Valid @RequestBody RestaurantRequest restaurant,
                             Authentication authentication) {
        Restaurant created = service.create(restaurant);
        logger.info("Restaurant {} '{}' created by '{}'", created.getId(),
                sanitize(created.getName()), sanitize(authentication.getName()));
        return created;
    }

    @PutMapping("/restaurants")
    public Restaurant update(@Valid @RequestBody RestaurantRequest restaurant,
                             Authentication authentication) {
        Restaurant updated = service.update(restaurant);
        logger.info("Restaurant {} updated by '{}'", updated.getId(),
                sanitize(authentication.getName()));
        return updated;
    }

    @DeleteMapping("/restaurants/{id}")
    public Restaurant delete(@PathVariable UUID id, Authentication authentication) {
        Restaurant deleted = service.delete(id);
        logger.info("Restaurant {} '{}' deleted by '{}'", id,
                sanitize(deleted.getName()), sanitize(authentication.getName()));
        return deleted;
    }

    @GetMapping("/restaurants/name/{name}")
    public Restaurant getRestaurantByName(@PathVariable String name) {
        return service.getRestaurantByName(name);
    }

    @GetMapping("/restaurants/location/{location}")
    public List<Restaurant> getRestaurantByLocation(@PathVariable String location) {
        return service.getRestaurantByLocation(location);
    }
}
