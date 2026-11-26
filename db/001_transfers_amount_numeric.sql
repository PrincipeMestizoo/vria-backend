-- Convierte transfers.amount de REAL a NUMERIC(14,2).
-- Ejecutar UNA vez en bases de datos creadas antes de este cambio, con la aplicación detenida.
-- Hibernate (ddl-auto: update) no cambia el tipo de columnas existentes.
--
-- Haz una copia de seguridad antes:  pg_dump -t transfers <base_de_datos> > transfers_backup.sql
--
-- El paso por DOUBLE PRECISION es intencional: convertir REAL directamente a NUMERIC redondea
-- a 6 cifras significativas (1234567 quedaría en 1234570). La precisión que REAL ya perdió
-- al guardar el dato no se puede recuperar.

BEGIN;

ALTER TABLE transfers
    ALTER COLUMN amount TYPE NUMERIC(14, 2)
    USING amount::DOUBLE PRECISION::NUMERIC(14, 2);

COMMIT;
