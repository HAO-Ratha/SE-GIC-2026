package edu.itc.shop.web;

import java.util.List;

import edu.itc.shop.domain.Review;
import edu.itc.shop.service.ReviewService;
import edu.itc.shop.web.dto.ReviewRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;

@Controller
public class ReviewController {

    private final ReviewService reviews;

    public ReviewController(ReviewService reviews) {
        this.reviews = reviews;
    }

    @PostMapping(path = "/api/reviews", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    @ResponseStatus(HttpStatus.CREATED)
    Review add(@Valid @RequestBody ReviewRequest request, Authentication authentication) {
        return reviews.add(request.productId(), authentication.getName(), request.stars(), request.text());
    }

    @GetMapping(path = "/api/products/{id}/reviews", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    List<Review> list(@PathVariable long id) {
        return reviews.forProduct(id);
    }

    @GetMapping(path = "/products/{id}/reviews.html", produces = MediaType.TEXT_HTML_VALUE)
    String page(@PathVariable long id, Model model) {
        model.addAttribute("reviews", reviews.forProduct(id));
        return "reviews";
    }
}
