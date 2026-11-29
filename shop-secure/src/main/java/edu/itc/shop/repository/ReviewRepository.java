package edu.itc.shop.repository;

import java.util.List;

import edu.itc.shop.domain.Review;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByProductIdOrderByIdAsc(long productId);
}
