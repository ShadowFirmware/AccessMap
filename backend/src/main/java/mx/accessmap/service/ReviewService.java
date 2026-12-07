package mx.accessmap.service;

import lombok.RequiredArgsConstructor;
import mx.accessmap.dto.ReviewDtos.ReviewDto;
import mx.accessmap.dto.ReviewDtos.ReviewRequest;
import mx.accessmap.model.Place;
import mx.accessmap.model.Review;
import mx.accessmap.model.User;
import mx.accessmap.repository.ReviewRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviews;
    private final PlaceService placeService;

    /** Crea la reseña del usuario o actualiza la que ya tenía en ese lugar. */
    @Transactional
    public ReviewDto upsert(Long placeId, ReviewRequest req, User user) {
        Place place = placeService.find(placeId);
        Review r = reviews.findByPlaceIdAndUserId(placeId, user.getId()).orElseGet(() -> {
            Review n = new Review();
            n.setPlace(place);
            n.setUser(user);
            place.getReviews().add(n);
            return n;
        });
        r.setRating(req.rating());
        r.setComment(req.comment() == null || req.comment().isBlank() ? null : req.comment().trim());
        r.setCreatedAt(Instant.now());
        return ReviewDto.of(reviews.save(r));
    }

    @Transactional
    public void delete(Long reviewId, User user) {
        Review r = reviews.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reseña no encontrada"));
        if (!user.isAdmin() && !r.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo puedes borrar tus propias reseñas");
        }
        r.getPlace().getReviews().remove(r);
        reviews.delete(r);
    }
}
