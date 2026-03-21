package com.podoal.domain.repository;

import com.podoal.domain.entity.SeatHoldItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeatHoldItemRepository extends JpaRepository<SeatHoldItem, Long> {

    List<SeatHoldItem> findByHoldId(UUID holdId);
}
