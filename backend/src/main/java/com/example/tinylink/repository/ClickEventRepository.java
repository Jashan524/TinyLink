package com.example.tinylink.repository;

import com.example.tinylink.entity.ClickEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClickEventRepository
        extends JpaRepository<ClickEventEntity, Long> {

    List<ClickEventEntity> findByUrl_ShortCodeOrderByTimestampDesc(
            String shortCode
    );

    long countByUrl_ShortCode(String shortCode);
}