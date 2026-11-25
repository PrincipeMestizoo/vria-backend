package com.vria.delivery.service;

import com.vria.delivery.dto.DeliveryStateHistoryDTO;
import com.vria.delivery.enums.DeliveryTraceAction;
import com.vria.delivery.enums.StateDelivery;
import com.vria.delivery.mapper.DeliveryStateHistoryMapper;
import com.vria.delivery.model.Delivery;
import com.vria.delivery.model.DeliveryStateHistory;
import com.vria.delivery.model.DeliveryStateHistory.TraceActor;
import com.vria.delivery.repository.DeliveryRepository;
import com.vria.delivery.repository.DeliveryStateHistoryRepository;
import com.vria.users.enums.TypeRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeliveryHistoryServiceTest {

    @Mock private DeliveryStateHistoryRepository historyRepository;
    @Mock private DeliveryRepository deliveryRepository;

    private DeliveryHistoryService service;

    @BeforeEach
    void setUp() {
        service = new DeliveryHistoryService(historyRepository, deliveryRepository, new DeliveryStateHistoryMapper());
    }

    private static DeliveryStateHistory created() {
        Delivery delivery = Delivery.builder().idDelivery(5L).nameClient("Cliente").state(StateDelivery.PREPARING).build();
        return DeliveryStateHistory.record(delivery, DeliveryTraceAction.CREATED, null, StateDelivery.PREPARING,
                new TraceActor(1L, "Ana Pérez", TypeRole.ADMIN), null, LocalDateTime.of(2026, 11, 24, 9, 0));
    }

    @Test
    void returnsChronologicalTrail() {
        when(historyRepository.findByIdDeliveryOrderByChangedAtAscIdHistoryAsc(5L)).thenReturn(List.of(created()));

        List<DeliveryStateHistoryDTO> trail = service.findByDelivery(5L);

        assertThat(trail).singleElement().satisfies(dto -> {
            assertThat(dto.idDelivery()).isEqualTo(5L);
            assertThat(dto.action()).isEqualTo(DeliveryTraceAction.CREATED);
            assertThat(dto.toState()).isEqualTo(StateDelivery.PREPARING);
            assertThat(dto.actorName()).isEqualTo("Ana Pérez");
        });
        verify(deliveryRepository, never()).existsById(any());
    }

    @Test
    void returnsEmptyTrailForExistingDeliveryWithoutMovements() {
        when(historyRepository.findByIdDeliveryOrderByChangedAtAscIdHistoryAsc(5L)).thenReturn(List.of());
        when(deliveryRepository.existsById(5L)).thenReturn(true);

        assertThat(service.findByDelivery(5L)).isEmpty();
    }

    @Test
    void keepsTrailOfDeletedDelivery() {
        when(historyRepository.findByIdDeliveryOrderByChangedAtAscIdHistoryAsc(5L)).thenReturn(List.of(created()));

        assertThat(service.findByDelivery(5L)).hasSize(1);
    }

    @Test
    void rejectsUnknownDelivery() {
        when(historyRepository.findByIdDeliveryOrderByChangedAtAscIdHistoryAsc(99L)).thenReturn(List.of());
        when(deliveryRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.findByDelivery(99L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("99");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L})
    void rejectsInvalidIds(Long id) {
        assertThatThrownBy(() -> service.findByDelivery(id)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(historyRepository, deliveryRepository);
    }
}
