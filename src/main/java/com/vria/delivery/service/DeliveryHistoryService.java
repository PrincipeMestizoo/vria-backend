package com.vria.delivery.service;

import com.vria.delivery.dto.DeliveryStateHistoryDTO;
import com.vria.delivery.enums.DeliveryTraceAction;
import com.vria.delivery.mapper.DeliveryStateHistoryMapper;
import com.vria.delivery.model.DeliveryStateHistory;
import com.vria.delivery.repository.DeliveryRepository;
import com.vria.delivery.repository.DeliveryStateHistoryRepository;
import com.vria.delivery.trace.DeliveryHistoryAccessPolicy;
import com.vria.notifications.actor.CurrentActorProvider;
import com.vria.users.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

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
    private final DeliveryHistoryAccessPolicy accessPolicy;
    private final CurrentActorProvider actorProvider;

    /**
     * Devuelve los movimientos en orden cronológico. Un domicilio eliminado conserva su historial;
     * solo se rechaza un id sin domicilio ni registros.
     *
     * @throws IllegalArgumentException si el id es inválido o el domicilio no existe
     * @throws AccessDeniedException    si el usuario no es administrador ni creador del domicilio
     */
    public List<DeliveryStateHistoryDTO> findByDelivery(Long idDelivery) {
        if (idDelivery == null || idDelivery <= 0) {
            throw new IllegalArgumentException("El id del domicilio debe ser un número positivo");
        }
        List<DeliveryStateHistory> entries =
                historyRepository.findByIdDeliveryOrderByChangedAtAscIdHistoryAsc(idDelivery);

        Optional<Long> creatorId = resolveCreator(idDelivery, entries);
        if (creatorId.isEmpty() && entries.isEmpty()) {
            throw new IllegalArgumentException("Entrega no encontrada con id: " + idDelivery);
        }

        User viewer = actorProvider.currentActor()
                .orElseThrow(() -> new AccessDeniedException("Usuario no autenticado"));
        if (!accessPolicy.canView(viewer, creatorId.orElse(null))) {
            throw new AccessDeniedException("Solo un administrador o quien registró el domicilio puede ver su historial");
        }

        return entries.stream().map(historyMapper::toDTO).toList();
    }

    /**
     * Creador del domicilio: el usuario asociado si aún existe; si fue eliminado,
     * el actor del registro de creación en la trazabilidad.
     */
    private Optional<Long> resolveCreator(Long idDelivery, List<DeliveryStateHistory> entries) {
        return deliveryRepository.findById(idDelivery)
                .map(delivery -> delivery.getUser().getIdUser())
                .or(() -> entries.stream()
                        .filter(entry -> entry.getAction() == DeliveryTraceAction.CREATED)
                        .map(DeliveryStateHistory::getActorId)
                        .findFirst());
    }
}
