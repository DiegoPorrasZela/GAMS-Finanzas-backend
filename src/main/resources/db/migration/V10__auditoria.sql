-- Auditoría en todas las tablas: cuándo se creó cada registro, cuándo se modificó por última vez y quién lo registró.
--   fecha_creacion       la pone la base al insertar (DEFAULT now()).
--   fecha_actualizacion  la pone un trigger en cada UPDATE: así es correcta aunque el cambio venga de otra
--                        versión de la aplicación o de un UPDATE hecho a mano.
--   usuario_registro     nombre de usuario de quien creó el registro, o 'sistema' si lo creó la aplicación
--                        (datos iniciales, movimientos automáticos). Se guarda como texto a propósito: el dato
--                        de auditoría se conserva aunque esa cuenta se elimine después.
-- Las fechas usan TIMESTAMPTZ (fecha y hora con zona horaria): el servidor está en UTC y los usuarios en Perú.
--
-- "estado" (ACTIVO / INACTIVO) va solo en las tablas maestras (rol, usuario, categoría): un registro inactivo
-- se conserva pero deja de usarse. Las tablas de movimientos de dinero no lo llevan: un movimiento "inactivo"
-- obligaría a filtrarlo en cada suma del saldo, y un solo olvido descuadraría el dinero.
--
-- Todo se agrega con valores por defecto: la versión anterior de la aplicación sigue funcionando con este esquema.

-- ---- 1. Columnas ----
DO $$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY['rol', 'usuario', 'categoria', 'movimiento', 'movimiento_recurrente',
                                 'presupuesto_mensual', 'meta_ahorro', 'aporte'] LOOP
        EXECUTE format('ALTER TABLE %I
                            ADD COLUMN fecha_creacion      TIMESTAMPTZ NOT NULL DEFAULT now(),
                            ADD COLUMN fecha_actualizacion TIMESTAMPTZ NOT NULL DEFAULT now(),
                            ADD COLUMN usuario_registro    VARCHAR(50)', tabla);
    END LOOP;

    FOREACH tabla IN ARRAY ARRAY['rol', 'usuario', 'categoria'] LOOP
        EXECUTE format('ALTER TABLE %I
                            ADD COLUMN estado VARCHAR(15) NOT NULL DEFAULT ''ACTIVO''
                                CONSTRAINT ck_%s_estado CHECK (estado IN (''ACTIVO'', ''INACTIVO''))',
                       tabla, tabla);
    END LOOP;
END $$;

-- ---- 2. Datos que ya existían ----
-- La fecha real de creación no se guardaba: se usa la mejor aproximación disponible (la fecha de sus
-- movimientos), para que los reportes de "usuarios nuevos" no muestren a todos como creados hoy.
-- Las fechas sin hora se toman como la medianoche de Perú.

-- Movimientos y aportes: su propia fecha
UPDATE movimiento SET fecha_creacion = LEAST(now(), fecha::timestamp AT TIME ZONE 'America/Lima');
UPDATE aporte     SET fecha_creacion = LEAST(now(), fecha::timestamp AT TIME ZONE 'America/Lima');

-- Usuarios: la fecha de su primer movimiento (si no tienen, se queda la fecha de hoy)
UPDATE usuario u
SET fecha_creacion = sub.primera
FROM (SELECT usuario_id, MIN(fecha_creacion) AS primera FROM movimiento GROUP BY usuario_id) sub
WHERE sub.usuario_id = u.id AND sub.primera < u.fecha_creacion;

-- Metas: su primer aporte · Automáticos: el primer movimiento que generaron
UPDATE meta_ahorro m
SET fecha_creacion = sub.primera
FROM (SELECT meta_id, MIN(fecha_creacion) AS primera FROM aporte GROUP BY meta_id) sub
WHERE sub.meta_id = m.id;

UPDATE movimiento_recurrente r
SET fecha_creacion = sub.primera
FROM (SELECT recurrente_id, MIN(fecha_creacion) AS primera FROM movimiento
      WHERE recurrente_id IS NOT NULL GROUP BY recurrente_id) sub
WHERE sub.recurrente_id = r.id;

-- Quién los registró: el dueño, salvo lo que creó la aplicación
UPDATE rol       SET usuario_registro = 'sistema';
UPDATE categoria SET usuario_registro = 'sistema';
UPDATE usuario   SET usuario_registro = CASE WHEN nombre_usuario IN ('admin', 'demo') OR nombre_usuario IS NULL
                                             THEN 'sistema' ELSE nombre_usuario END;
UPDATE movimiento m
SET usuario_registro = CASE WHEN m.recurrente_id IS NOT NULL OR m.descripcion = 'Ahorros (anteriores)'
                            THEN 'sistema' ELSE u.nombre_usuario END
FROM usuario u WHERE u.id = m.usuario_id;
UPDATE movimiento_recurrente r SET usuario_registro = u.nombre_usuario FROM usuario u WHERE u.id = r.usuario_id;
UPDATE presupuesto_mensual p   SET usuario_registro = u.nombre_usuario FROM usuario u WHERE u.id = p.usuario_id;
UPDATE meta_ahorro m           SET usuario_registro = u.nombre_usuario FROM usuario u WHERE u.id = m.usuario_id;
UPDATE aporte a
SET usuario_registro = u.nombre_usuario
FROM meta_ahorro m JOIN usuario u ON u.id = m.usuario_id
WHERE m.id = a.meta_id;

-- Lo ya existente no tiene historial de cambios: su última modificación es su creación
DO $$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY['rol', 'usuario', 'categoria', 'movimiento', 'movimiento_recurrente',
                                 'presupuesto_mensual', 'meta_ahorro', 'aporte'] LOOP
        EXECUTE format('UPDATE %I SET fecha_actualizacion = fecha_creacion', tabla);
    END LOOP;
END $$;

-- ---- 3. Trigger: fecha_actualizacion en cada UPDATE (se crea al final para no afectar los ajustes de arriba) ----
CREATE FUNCTION actualizar_fecha_actualizacion() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    NEW.fecha_actualizacion := now();
    RETURN NEW;
END $$;

DO $$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY['rol', 'usuario', 'categoria', 'movimiento', 'movimiento_recurrente',
                                 'presupuesto_mensual', 'meta_ahorro', 'aporte'] LOOP
        EXECUTE format('CREATE TRIGGER tg_%s_fecha_actualizacion
                            BEFORE UPDATE ON %I
                            FOR EACH ROW EXECUTE FUNCTION actualizar_fecha_actualizacion()', tabla, tabla);
    END LOOP;
END $$;
