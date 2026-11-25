package com.vria.delivery.trace;

import com.vria.users.enums.TypeRole;
import com.vria.users.model.User;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CreatorOrAdminHistoryAccessPolicyTest {

    private final DeliveryHistoryAccessPolicy policy = new CreatorOrAdminHistoryAccessPolicy();

    private static User user(long id, TypeRole role) {
        return User.builder().idUser(id).role(role).build();
    }

    @Test
    void adminSeesAnyHistory() {
        assertThat(policy.canView(user(1, TypeRole.ADMIN), 99L)).isTrue();
        assertThat(policy.canView(user(1, TypeRole.ADMIN), null)).isTrue();
    }

    @Test
    void creatorAdvisorSeesOwnDelivery() {
        assertThat(policy.canView(user(5, TypeRole.COMMERCIAL_ADVISOR), 5L)).isTrue();
    }

    @Test
    void otherAdvisorCannotSeeHistory() {
        assertThat(policy.canView(user(6, TypeRole.COMMERCIAL_ADVISOR), 5L)).isFalse();
    }

    @Test
    void nonAdminCannotSeeHistoryWithUnknownCreator() {
        assertThat(policy.canView(user(5, TypeRole.COMMERCIAL_ADVISOR), null)).isFalse();
    }

    @Test
    void otherRolesCannotSeeHistoryOfOthers() {
        assertThat(policy.canView(user(7, TypeRole.WAREHOUSE_KEEPER), 5L)).isFalse();
    }

    @Test
    void rejectsMissingViewer() {
        assertThat(policy.canView(null, 5L)).isFalse();
        assertThat(policy.canView(User.builder().role(TypeRole.ADMIN).build(), 5L)).isFalse();
    }
}
