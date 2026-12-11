package com.example.ngrxcrud.api.repository;

import com.example.ngrxcrud.api.model.Dividend;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DividendRepository extends JpaRepository<Dividend, UUID> {
    List<Dividend> findAllByOrderByCreatedAtDesc();

    boolean existsByIsPublishedTrueAndStartDateLessThanEqualAndEndDateGreaterThanEqual(Long start, Long end);

    boolean existsByStartDateLessThanEqualAndEndDateGreaterThanEqual(Long start, Long end);
}
