package com.vria.delivery.service;

import com.vria.delivery.activity.DeliveryActivityNotifier;
import com.vria.delivery.dto.DeliveryDTO;
import com.vria.delivery.enums.StateDelivery;
import com.vria.delivery.mapper.DeliveryMapper;
import com.vria.delivery.model.Delivery;
import com.vria.delivery.repository.DeliveryRepository;
import com.vria.delivery.trace.DeliveryTraceRecorder;
import com.vria.delivery.workflow.DeliveryWorkflowValidator;
import com.vria.users.model.User;
import com.vria.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final UserRepository userRepository;
    private final DeliveryMapper deliveryMapper;
    private final DeliveryActivityNotifier activityNotifier;
    private final DeliveryWorkflowValidator workflowValidator;
    private final DeliveryTraceRecorder traceRecorder;

    @Transactional(readOnly = true)
    public List<DeliveryDTO> findAll() {
        return deliveryRepository.findAll().stream().map(deliveryMapper::toDTO).toList();
    }

    @Transactional(readOnly = true)
    public DeliveryDTO findById(Long id) {
        return deliveryMapper.toDTO(findEntity(id));
    }

    @Transactional(readOnly = true)
    public List<DeliveryDTO> findByState(StateDelivery state) {
        return deliveryRepository.findByState(state).stream().map(deliveryMapper::toDTO).toList();
    }

    public DeliveryDTO create(DeliveryDTO dto, User initiator) {
        workflowValidator.validateCreation(dto.state());
        User user = userRepository.getReferenceById(initiator.getIdUser());
        Delivery saved = deliveryRepository.save(deliveryMapper.toEntity(dto, user));
        traceRecorder.recordCreation(saved);
        activityNotifier.created(saved);
        return deliveryMapper.toDTO(saved);
    }

    public DeliveryDTO updateState(Long id, StateDelivery state, String reason) {
        Delivery delivery = findEntity(id);
        StateDelivery previous = delivery.getState();
        if (previous == state) {
            return deliveryMapper.toDTO(delivery); // Idempotente: sin cambios ni notificación.
        }
        workflowValidator.validateTransition(delivery, state, reason);
        delivery.setState(state);
        Delivery saved = deliveryRepository.save(delivery);
        traceRecorder.recordTransition(saved, previous, reason);
        activityNotifier.stateChanged(previous, saved);
        return deliveryMapper.toDTO(saved);
    }

    public void delete(Long id, String reason) {
        Delivery delivery = findEntity(id);
        workflowValidator.validateDeletion(delivery, reason);
        traceRecorder.recordDeletion(delivery, reason);
        deliveryRepository.delete(delivery);
        activityNotifier.deleted(delivery);
    }

    private Delivery findEntity(Long id) {
        return deliveryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Entrega no encontrada con id: " + id));
    }
}
