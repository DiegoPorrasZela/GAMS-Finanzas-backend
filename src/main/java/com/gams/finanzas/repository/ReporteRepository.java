package com.gams.finanzas.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.gams.finanzas.config.DatosIniciales;
import com.gams.finanzas.entity.Categoria;
import com.gams.finanzas.entity.Rol;
import com.gams.finanzas.service.PeriodoReporte;

/**
 * Consultas de solo lectura para los reportes, escritas en SQL porque son sumas y conteos que la base calcula
 * mucho mejor que cargando entidades una por una.
 *
 * Algunas devuelven datos por persona (ej. cuánto gastó cada una): se usan SOLO dentro del backend para armar
 * los grupos y aplicar la regla de las 5 personas (ver Anonimato). Nunca se envían al frontend.
 *
 * Quiénes cuentan ("población"): cuentas con rol USUARIO que aceptaron la política de privacidad, registradas
 * hasta el final del período. No cuentan el ADMIN ni el ANALISTA (no usan la app como clientes) ni la cuenta demo
 * (la comparten todos los visitantes: sus datos son de ejemplo, no de una persona).
 */
@Repository
public class ReporteRepository {

    private static final String POBLACION = """
            poblacion AS (
                SELECT u.id, CAST(u.fecha_creacion AT TIME ZONE 'America/Lima' AS date) AS registro
                FROM usuario u
                JOIN rol r ON r.id = u.rol_id
                WHERE r.nombre = :rolUsuario
                  AND u.version_politica IS NOT NULL
                  AND u.email <> :emailDemo
                  AND CAST(u.fecha_creacion AT TIME ZONE 'America/Lima' AS date) <= :fin
            )
            """;

    // Qué es ingreso y gasto de verdad: el saldo inicial y los retiros de ahorros no son ingresos ganados,
    // y separar dinero para ahorrar no es un gasto (igual que en la app)
    private static final String ES_INGRESO = "c.tipo = 'INGRESO' AND c.nombre NOT IN (:saldoInicial, :retiro)";
    private static final String ES_GASTO = "c.tipo = 'GASTO' AND c.nombre <> :ahorro";
    private static final String ES_INGRESO_O_GASTO = "c.nombre NOT IN (:saldoInicial, :retiro, :ahorro)";

    private final NamedParameterJdbcTemplate jdbc;

    public ReporteRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---- Lo que devuelve cada consulta (solo para uso interno) ----

    /** Una persona de la población: su perfil y lo que hizo en el período. */
    public record Persona(long id, LocalDate registro, String departamento, String sexo, LocalDate fechaNacimiento,
            boolean indicoSexo, boolean indicoEstadoCivil, boolean indicoDistrito, boolean indicoNacimiento,
            BigDecimal ingresos, BigDecimal gastos, int movimientos, boolean separoAhorro, boolean usoOtraMoneda,
            boolean tieneAutomaticos, boolean presupuestoEnPeriodo, boolean tieneMetas, boolean registroMovimiento,
            boolean planifico, int diasDeUso) {
    }

    /** Una persona usó la app en un mes (entró o registró un movimiento con fecha de ese mes). */
    public record Actividad(long usuarioId, YearMonth mes) {
    }

    /** Lo que una persona registró en un día. */
    public record Dia(long usuarioId, LocalDate fecha, BigDecimal ingresos, BigDecimal gastos, int movimientos,
            int enOtraMoneda, BigDecimal solesOtraMoneda) {
    }

    /** Lo que una persona gastó en una categoría. */
    public record GastoCategoria(long categoriaId, String nombre, String icono, String color, long usuarioId,
            BigDecimal total) {
    }

    /** Un presupuesto mensual y lo que realmente se gastó ese mes. */
    public record Presupuesto(long usuarioId, YearMonth mes, BigDecimal limite, BigDecimal gastado) {
    }

    /** Una meta de ahorro y lo que lleva ahorrado. */
    public record Meta(long usuarioId, BigDecimal objetivo, BigDecimal ahorrado) {
    }

    // ---- Consultas ----

    public List<Persona> personas(PeriodoReporte periodo) {
        String sql = "WITH " + POBLACION + """
                SELECT p.id, p.registro, dep.nombre AS departamento, s.descripcion AS sexo, dp.fecha_nacimiento,
                       dp.sexo_id IS NOT NULL AS indico_sexo,
                       dp.estado_civil_id IS NOT NULL AS indico_estado_civil,
                       dp.distrito_id IS NOT NULL AS indico_distrito,
                       dp.fecha_nacimiento IS NOT NULL AS indico_nacimiento,
                       COALESCE(mov.ingresos, 0) AS ingresos,
                       COALESCE(mov.gastos, 0) AS gastos,
                       COALESCE(mov.movimientos, 0) AS movimientos,
                       COALESCE(mov.separo_ahorro, FALSE) AS separo_ahorro,
                       COALESCE(mov.otra_moneda, FALSE) AS otra_moneda,
                       EXISTS (SELECT 1 FROM movimiento_recurrente r WHERE r.usuario_id = p.id) AS tiene_automaticos,
                       EXISTS (SELECT 1 FROM presupuesto_mensual pm WHERE pm.usuario_id = p.id
                               AND make_date(pm.anio, pm.mes, 1) BETWEEN :inicio AND :fin) AS presupuesto_en_periodo,
                       EXISTS (SELECT 1 FROM meta_ahorro ma WHERE ma.usuario_id = p.id) AS tiene_metas,
                       EXISTS (SELECT 1 FROM movimiento m JOIN categoria c ON c.id = m.categoria_id
                               WHERE m.usuario_id = p.id AND c.nombre <> :saldoInicial) AS registro_movimiento,
                       (EXISTS (SELECT 1 FROM presupuesto_mensual pm WHERE pm.usuario_id = p.id)
                        OR EXISTS (SELECT 1 FROM meta_ahorro ma WHERE ma.usuario_id = p.id)) AS planifico,
                       (SELECT count(*) FROM (SELECT a.fecha FROM actividad_diaria a WHERE a.usuario_id = p.id
                                              UNION
                                              SELECT m.fecha FROM movimiento m WHERE m.usuario_id = p.id) d)
                           AS dias_de_uso
                FROM poblacion p
                LEFT JOIN datos_personales dp ON dp.usuario_id = p.id
                LEFT JOIN sexo s ON s.id = dp.sexo_id
                LEFT JOIN distrito di ON di.id = dp.distrito_id
                LEFT JOIN provincia pr ON pr.id = di.provincia_id
                LEFT JOIN departamento dep ON dep.id = pr.departamento_id
                LEFT JOIN (
                    SELECT m.usuario_id,
                           sum(CASE WHEN %s THEN m.monto ELSE 0 END) AS ingresos,
                           sum(CASE WHEN %s THEN m.monto ELSE 0 END) AS gastos,
                           count(*) FILTER (WHERE %s) AS movimientos,
                           bool_or(c.tipo = 'GASTO' AND c.nombre = :ahorro) AS separo_ahorro,
                           bool_or(m.moneda_original IS NOT NULL) AS otra_moneda
                    FROM movimiento m
                    JOIN categoria c ON c.id = m.categoria_id
                    WHERE m.fecha BETWEEN :inicio AND :fin
                    GROUP BY m.usuario_id
                ) mov ON mov.usuario_id = p.id
                """.formatted(ES_INGRESO, ES_GASTO, ES_INGRESO_O_GASTO);
        return jdbc.query(sql, parametros(periodo), (fila, i) -> new Persona(
                fila.getLong("id"), fila.getObject("registro", LocalDate.class), fila.getString("departamento"),
                fila.getString("sexo"), fila.getObject("fecha_nacimiento", LocalDate.class),
                fila.getBoolean("indico_sexo"), fila.getBoolean("indico_estado_civil"),
                fila.getBoolean("indico_distrito"), fila.getBoolean("indico_nacimiento"),
                fila.getBigDecimal("ingresos"), fila.getBigDecimal("gastos"), fila.getInt("movimientos"),
                fila.getBoolean("separo_ahorro"), fila.getBoolean("otra_moneda"), fila.getBoolean("tiene_automaticos"),
                fila.getBoolean("presupuesto_en_periodo"), fila.getBoolean("tiene_metas"),
                fila.getBoolean("registro_movimiento"), fila.getBoolean("planifico"), fila.getInt("dias_de_uso")));
    }

    /**
     * En qué meses usó la app cada persona, desde el inicio del período hasta hoy (los meses posteriores al
     * período sirven para la retención: si volvió 1, 2 o 3 meses después de registrarse).
     */
    public List<Actividad> actividad(PeriodoReporte periodo) {
        String sql = "WITH " + POBLACION + """
                SELECT DISTINCT x.usuario_id, CAST(date_trunc('month', x.fecha) AS date) AS mes
                FROM (SELECT usuario_id, fecha FROM actividad_diaria WHERE fecha >= :inicio
                      UNION ALL
                      SELECT usuario_id, fecha FROM movimiento WHERE fecha >= :inicio) x
                JOIN poblacion p ON p.id = x.usuario_id
                """;
        return jdbc.query(sql, parametros(periodo), (fila, i) -> new Actividad(fila.getLong("usuario_id"),
                YearMonth.from(fila.getObject("mes", LocalDate.class))));
    }

    public List<Dia> dias(PeriodoReporte periodo) {
        String sql = "WITH " + POBLACION + """
                SELECT m.usuario_id, m.fecha,
                       sum(CASE WHEN %s THEN m.monto ELSE 0 END) AS ingresos,
                       sum(CASE WHEN %s THEN m.monto ELSE 0 END) AS gastos,
                       count(*) FILTER (WHERE %s) AS movimientos,
                       count(*) FILTER (WHERE m.moneda_original IS NOT NULL) AS en_otra_moneda,
                       COALESCE(sum(m.monto) FILTER (WHERE m.moneda_original IS NOT NULL), 0) AS soles_otra_moneda
                FROM movimiento m
                JOIN categoria c ON c.id = m.categoria_id
                JOIN poblacion p ON p.id = m.usuario_id
                WHERE m.fecha BETWEEN :inicio AND :fin
                GROUP BY m.usuario_id, m.fecha
                """.formatted(ES_INGRESO, ES_GASTO, ES_INGRESO_O_GASTO);
        return jdbc.query(sql, parametros(periodo), (fila, i) -> new Dia(fila.getLong("usuario_id"),
                fila.getObject("fecha", LocalDate.class), fila.getBigDecimal("ingresos"),
                fila.getBigDecimal("gastos"), fila.getInt("movimientos"), fila.getInt("en_otra_moneda"),
                fila.getBigDecimal("soles_otra_moneda")));
    }

    public List<GastoCategoria> gastosPorCategoria(PeriodoReporte periodo) {
        String sql = "WITH " + POBLACION + """
                SELECT c.id, c.nombre, c.icono, c.color, m.usuario_id, sum(m.monto) AS total
                FROM movimiento m
                JOIN categoria c ON c.id = m.categoria_id
                JOIN poblacion p ON p.id = m.usuario_id
                WHERE m.fecha BETWEEN :inicio AND :fin AND %s
                GROUP BY c.id, c.nombre, c.icono, c.color, m.usuario_id
                """.formatted(ES_GASTO);
        return jdbc.query(sql, parametros(periodo), (fila, i) -> new GastoCategoria(fila.getLong("id"),
                fila.getString("nombre"), fila.getString("icono"), fila.getString("color"),
                fila.getLong("usuario_id"), fila.getBigDecimal("total")));
    }

    /** Presupuestos de los meses del período, con lo gastado ese mes (sin contar lo separado para ahorrar). */
    public List<Presupuesto> presupuestos(PeriodoReporte periodo) {
        String sql = "WITH " + POBLACION + """
                SELECT pm.usuario_id, make_date(pm.anio, pm.mes, 1) AS mes, pm.limite_gasto,
                       COALESCE((SELECT sum(m.monto)
                                 FROM movimiento m
                                 JOIN categoria c ON c.id = m.categoria_id
                                 WHERE m.usuario_id = pm.usuario_id AND %s
                                   AND date_trunc('month', m.fecha) = make_date(pm.anio, pm.mes, 1)), 0) AS gastado
                FROM presupuesto_mensual pm
                JOIN poblacion p ON p.id = pm.usuario_id
                WHERE make_date(pm.anio, pm.mes, 1) BETWEEN :inicio AND :fin
                """.formatted(ES_GASTO);
        return jdbc.query(sql, parametros(periodo), (fila, i) -> new Presupuesto(fila.getLong("usuario_id"),
                YearMonth.from(fila.getObject("mes", LocalDate.class)), fila.getBigDecimal("limite_gasto"),
                fila.getBigDecimal("gastado")));
    }

    /** Todas las metas (hasta hoy) de la población, con lo ahorrado en cada una. */
    public List<Meta> metas(PeriodoReporte periodo) {
        String sql = "WITH " + POBLACION + """
                SELECT ma.usuario_id, ma.monto_objetivo,
                       COALESCE((SELECT sum(a.monto) FROM aporte a WHERE a.meta_id = ma.id), 0) AS ahorrado
                FROM meta_ahorro ma
                JOIN poblacion p ON p.id = ma.usuario_id
                """;
        return jdbc.query(sql, parametros(periodo), (fila, i) -> new Meta(fila.getLong("usuario_id"),
                fila.getBigDecimal("monto_objetivo"), fila.getBigDecimal("ahorrado")));
    }

    private static MapSqlParameterSource parametros(PeriodoReporte periodo) {
        return new MapSqlParameterSource()
                .addValue("rolUsuario", Rol.USUARIO)
                .addValue("emailDemo", DatosIniciales.EMAIL_DEMO)
                .addValue("inicio", periodo.inicio())
                .addValue("fin", periodo.fin())
                .addValue("saldoInicial", Categoria.SALDO_INICIAL)
                .addValue("retiro", Categoria.RETIRO_AHORROS)
                .addValue("ahorro", Categoria.AHORRO);
    }
}
