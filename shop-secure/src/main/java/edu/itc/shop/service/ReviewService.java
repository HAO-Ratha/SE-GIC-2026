package edu.itc.shop.service;

import java.util.List;

import edu.itc.shop.domain.Review;
import edu.itc.shop.repository.ReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {

    private final ReviewRepository reviews;
    private final ProductService products;

    public ReviewService(ReviewRepository reviews, ProductService products) {
        this.reviews = reviews;
        this.products = products;
    }

    @Transactional
    public Review add(long productId, String author, int stars, String text) {
        products.get(productId);
        return reviews.save(new Review(productId, author, stars, text));
    }

    @Transactional(readOnly = true)
    public List<Review> forProduct(long productId) {
        products.get(productId);
        return reviews.findByProductIdOrderByIdAsc(productId);
    }
}
