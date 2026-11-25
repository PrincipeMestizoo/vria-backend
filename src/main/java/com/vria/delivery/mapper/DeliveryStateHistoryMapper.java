package com.vria.delivery.mapper;

import com.vria.delivery.dto.DeliveryStateHistoryDTO;
import com.vria.delivery.model.DeliveryStateHistory;
import org.springframework.stereotype.Component;

@Component
public class DeliveryStateHistoryMapper {

    public DeliveryStateHistoryDTO toDTO(DeliveryStateHistory history) {
        return new DeliveryStateHistoryDTO(
                history.getIdHistory(),
                history.getIdDelivery(),
                history.getNameClient(),
                history.getAction(),
                history.getFromState(),
                history.getToState(),
                history.getReason(),
                history.getActorId(),
                history.getActorName(),
                history.getActorRole(),
                history.getChangedAt()
        );
    }
}
