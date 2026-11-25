package com.vria.delivery.trace;

import com.vria.users.enums.TypeRole;
import com.vria.users.model.User;
import org.springframework.stereotype.Component;

/**
 * El historial es visible para cualquier administrador y para el usuario
 * (asesor comercial o administrador) que registró el domicilio.
 */
@Component
public class CreatorOrAdminHistoryAccessPolicy implements DeliveryHistoryAccessPolicy {

    @Override
    public boolean canView(User viewer, Long creatorId) {
        if (viewer == null || viewer.getIdUser() == null) {
            return false;
        }
        if (viewer.getRole() == TypeRole.ADMIN) {
            return true;
        }
        return creatorId != null && creatorId.equals(viewer.getIdUser());
    }
}
