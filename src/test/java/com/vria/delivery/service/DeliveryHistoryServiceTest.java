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
import com.vria.delivery.trace.CreatorOrAdminHistoryAccessPolicy;
import com.vria.notifications.actor.CurrentActorProvider;
import com.vria.users.enums.TypeRole;
import com.vria.users.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeliveryHistoryServiceTest {

    private static final long DELIVERY_ID = 5L;
    private static final long CREATOR_ID = 10L;

    private static final User ADMIN = User.builder().idUser(1L).role(TypeRole.ADMIN).build();
    private static final User CREATOR = User.builder().idUser(CREATOR_ID).role(TypeRole.COMMERCIAL_ADVISOR).build();
    private static final User OTHER_ADVISOR = User.builder().idUser(11L).role(TypeRole.COMMERCIAL_ADVISOR).build();

    @Mock private DeliveryStateHistoryRepository historyRepository;
    @Mock private DeliveryRepository deliveryRepository;
    @Mock private CurrentActorProvider actorProvider;

    private DeliveryHistoryService service;

    @BeforeEach
    void setUp() {
        service = new DeliveryHistoryService(historyRepository, deliveryRepository, new DeliveryStateHistoryMapper(),
                new CreatorOrAdminHistoryAccessPolicy(), actorProvider);
    }

    private static Delivery delivery() {
        return Delivery.builder().idDelivery(DELIVERY_ID).nameClient("Cliente")
                .state(StateDelivery.PREPARING).user(CREATOR).build();
    }

    private static DeliveryStateHistory createdBy(long actorId) {
        return DeliveryStateHistory.record(delivery(), DeliveryTraceAction.CREATED, null, StateDelivery.PREPARING,
                new TraceActor(actorId, "Ana Pérez", TypeRole.COMMERCIAL_ADVISOR), null,
                LocalDateTime.of(2026, 11, 24, 9, 0));
    }

    private void givenExistingDelivery(List<DeliveryStateHistory> entries) {
        when(historyRepository.findByIdDeliveryOrderByChangedAtAscIdHistoryAsc(DELIVERY_ID)).thenReturn(entries);
        when(deliveryRepository.findById(DELIVERY_ID)).thenReturn(Optional.of(delivery()));
    }

    private void givenDeletedDelivery(List<DeliveryStateHistory> entries) {
        when(historyRepository.findByIdDeliveryOrderByChangedAtAscIdHistoryAsc(DELIVERY_ID)).thenReturn(entries);
        when(deliveryRepository.findById(DELIVERY_ID)).thenReturn(Optional.empty());
    }

    private void givenViewer(User user) {
        when(actorProvider.currentActor()).thenReturn(Optional.of(user));
    }

    // --- Acceso ---------------------------------------------------------------

    @Test
    void adminSeesChronologicalTrail() {
        givenExistingDelivery(List.of(createdBy(CREATOR_ID)));
        givenViewer(ADMIN);

        List<DeliveryStateHistoryDTO> trail = service.findByDelivery(DELIVERY_ID);

        assertThat(trail).singleElement().satisfies(dto -> {
            assertThat(dto.idDelivery()).isEqualTo(DELIVERY_ID);
            assertThat(dto.action()).isEqualTo(DeliveryTraceAction.CREATED);
            assertThat(dto.actorName()).isEqualTo("Ana Pérez");
        });
    }

    @Test
    void creatorSeesOwnDeliveryTrail() {
        givenExistingDelivery(List.of(createdBy(CREATOR_ID)));
        givenViewer(CREATOR);

        assertThat(service.findByDelivery(DELIVERY_ID)).hasSize(1);
    }

    @Test
    void otherAdvisorIsDenied() {
        givenExistingDelivery(List.of(createdBy(CREATOR_ID)));
        givenViewer(OTHER_ADVISOR);

        assertThatThrownBy(() -> service.findByDelivery(DELIVERY_ID))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("administrador");
    }

    @Test
    void creatorIsTakenFromDeliveryEvenWithoutCreationTrace() {
        // Domicilios anteriores a la trazabilidad: el creador se obtiene del domicilio.
        givenExistingDelivery(List.of());
        givenViewer(CREATOR);

        assertThat(service.findByDelivery(DELIVERY_ID)).isEmpty();
    }

    @Test
    void deletedDeliveryUsesCreationTraceToIdentifyCreator() {
        givenDeletedDelivery(List.of(createdBy(CREATOR_ID)));
        givenViewer(CREATOR);

        assertThat(service.findByDelivery(DELIVERY_ID)).hasSize(1);
    }

    @Test
    void deletedDeliveryDeniesOtherAdvisor() {
        givenDeletedDelivery(List.of(createdBy(CREATOR_ID)));
        givenViewer(OTHER_ADVISOR);

        assertThatThrownBy(() -> service.findByDelivery(DELIVERY_ID)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void deniesWhenNoAuthenticatedUser() {
        givenExistingDelivery(List.of(createdBy(CREATOR_ID)));
        when(actorProvider.currentActor()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findByDelivery(DELIVERY_ID)).isInstanceOf(AccessDeniedException.class);
    }

    // --- Validación de entrada ------------------------------------------------

    @Test
    void rejectsUnknownDeliveryBeforeCheckingAccess() {
        givenDeletedDelivery(List.of());

        assertThatThrownBy(() -> service.findByDelivery(DELIVERY_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(DELIVERY_ID));
        verifyNoInteractions(actorProvider);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L})
    void rejectsInvalidIds(Long id) {
        assertThatThrownBy(() -> service.findByDelivery(id)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(historyRepository, deliveryRepository, actorProvider);
    }
}
