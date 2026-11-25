package com.vria.delivery.trace;

import com.vria.users.model.User;

/**
 * Decide quién puede consultar la trazabilidad de un domicilio.
 */
public interface DeliveryHistoryAccessPolicy {

    /**
     * @param viewer    usuario autenticado que consulta
     * @param creatorId id del usuario que registró el domicilio; {@code null} si no puede determinarse
     */
    boolean canView(User viewer, Long creatorId);
}
