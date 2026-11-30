-- Consentimiento: qué versión de la política de privacidad aceptó cada cuenta y cuándo.
-- NULL en las dos = todavía no la acepta (cuentas creadas antes de esta versión): la app se la pide una vez.
-- Solo agrega columnas opcionales: la versión anterior de la aplicación sigue funcionando sin conocerlas.
ALTER TABLE usuario
    ADD COLUMN version_politica VARCHAR(10),
    ADD COLUMN fecha_aceptacion_politica TIMESTAMPTZ;

-- Las dos van juntas: no puede haber una versión aceptada sin fecha, ni una fecha sin versión
ALTER TABLE usuario ADD CONSTRAINT ck_usuario_politica
    CHECK ((version_politica IS NULL) = (fecha_aceptacion_politica IS NULL));
