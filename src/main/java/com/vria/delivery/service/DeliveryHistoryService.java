package com.vria.delivery.service;

import com.vria.delivery.dto.DeliveryStateHistoryDTO;
import com.vria.delivery.mapper.DeliveryStateHistoryMapper;
import com.vria.delivery.model.DeliveryStateHistory;
import com.vria.delivery.repository.DeliveryRepository;
import com.vria.delivery.repository.DeliveryStateHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Consulta de la trazabilidad de domicilios (solo lectura).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DeliveryHistoryService {

    private final DeliveryStateHistoryRepository historyRepository;
    private final DeliveryRepository deliveryRepository;
    private final DeliveryStateHistoryMapper historyMapper;

    /**
     * Devuelve los movimientos en orden cronológico. Un domicilio eliminado conserva su historial;
     * solo se rechaza un id sin domicilio ni registros.
     */
    public List<DeliveryStateHistoryDTO> findByDelivery(Long idDelivery) {
        if (idDelivery == null || idDelivery <= 0) {
            throw new IllegalArgumentException("El id del domicilio debe ser un número positivo");
        }
        List<DeliveryStateHistory> entries =
                historyRepository.findByIdDeliveryOrderByChangedAtAscIdHistoryAsc(idDelivery);
        if (entries.isEmpty() && !deliveryRepository.existsById(idDelivery)) {
            throw new IllegalArgumentException("Entrega no encontrada con id: " + idDelivery);
        }
        return entries.stream().map(historyMapper::toDTO).toList();
    }
}
