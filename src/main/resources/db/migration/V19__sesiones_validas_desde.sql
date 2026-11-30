-- Al cambiar la contraseña, las sesiones abiertas en otros equipos dejan de servir: el token que se emitió antes
-- de esta fecha se rechaza (si alguien había robado una sesión, la pierde al instante).
-- NULL = todavía no cambió su contraseña: sirven todas sus sesiones vigentes.
ALTER TABLE usuario ADD COLUMN sesiones_validas_desde TIMESTAMPTZ;
