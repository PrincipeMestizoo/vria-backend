package com.vria.delivery.repository;

import com.vria.delivery.model.DeliveryStateHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeliveryStateHistoryRepository extends JpaRepository<DeliveryStateHistory, Long> {

    List<DeliveryStateHistory> findByIdDeliveryOrderByChangedAtAscIdHistoryAsc(Long idDelivery);
}
