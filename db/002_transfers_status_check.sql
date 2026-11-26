-- Permite los estados de conciliación RECIBIDO y RECHAZADO en transfers.status.
-- Ejecutar UNA vez en bases de datos creadas antes de este cambio.
-- Hibernate (ddl-auto: update) no actualiza las restricciones CHECK existentes.

BEGIN;

ALTER TABLE transfers DROP CONSTRAINT IF EXISTS transfers_status_check;

ALTER TABLE transfers
    ADD CONSTRAINT transfers_status_check
    CHECK (status IN ('PENDIENTE_CONCILIACION', 'RECIBIDO', 'RECHAZADO'));

COMMIT;
