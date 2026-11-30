package com.gams.finanzas.entity.auditoria;

/** Estado de un registro maestro: los inactivos se conservan (no se borran), pero dejan de usarse. */
public enum EstadoRegistro {
    ACTIVO,
    INACTIVO
}
