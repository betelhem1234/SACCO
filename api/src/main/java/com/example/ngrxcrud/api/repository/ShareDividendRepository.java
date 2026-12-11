package com.example.ngrxcrud.api.repository;

import com.example.ngrxcrud.api.model.ShareDividend;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ShareDividendRepository extends JpaRepository<ShareDividend, UUID> {
    List<ShareDividend> findAllByDividendId(UUID dividendId);

    void deleteByDividendId(UUID dividendId);
}
