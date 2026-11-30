package com.gams.finanzas.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Period;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gams.finanzas.dto.ReporteFinanzas;
import com.gams.finanzas.dto.ReporteSegmentos;
import com.gams.finanzas.dto.ReporteUsuarios;
import com.gams.finanzas.repository.ReporteRepository;
import com.gams.finanzas.repository.ReporteRepository.Actividad;
import com.gams.finanzas.repository.ReporteRepository.Dia;
import com.gams.finanzas.repository.ReporteRepository.GastoCategoria;
import com.gams.finanzas.repository.ReporteRepository.Persona;
import com.gams.finanzas.service.Anonimato.Grupo;

/**
 * Reportes del negocio para el ADMIN y el ANALISTA (permiso REPORTES_VER). Solo devuelven datos agregados:
 * las filas por persona que trae ReporteRepository se suman aquí y nunca salen del backend.
 * Todo dato de dinero, ahorro o perfil se calcula sobre grupos de al menos 5 personas (ver Anonimato).
 */
@Service
public class ReporteService {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final int MINIMO = Anonimato.MINIMO_PERSONAS;
    private static final int MESES_RETENCION = 3;
    private static final String SIN_INDICAR = "Sin indicar";
    private static final String OTROS_GRUPOS = "Otros grupos (menos de 5 personas cada uno)";
    private static final String OTRAS_CATEGORIAS = "Otras categorías (menos de 5 personas cada una)";
    private static final List<String> EDADES = List.of("Menos de 18 años", "De 18 a 24 años", "De 25 a 34 años",
            "De 35 a 44 años", "45 años o más", SIN_INDICAR);
    private static final String[] DIAS = { "Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado",
            "Domingo" };

    private final ReporteRepository repositorio;

    public ReporteService(ReporteRepository repositorio) {
        this.repositorio = repositorio;
    }

    // =====================================================================
    // Usuarios: cuántos hay, cuántos llegan, cuántos vuelven y qué usan
    // =====================================================================

    @Transactional(readOnly = true)
    public ReporteUsuarios usuarios(String desde, String hasta) {
        YearMonth mesActual = YearMonth.now(LIMA);
        PeriodoReporte periodo = PeriodoReporte.de(desde, hasta, mesActual);
        List<Persona> personas = repositorio.personas(periodo);
        if (!Anonimato.suficiente(personas.size())) {
            return new ReporteUsuarios(periodo.desde().toString(), periodo.hasta().toString(), MINIMO,
                    personas.size(), false, 0, 0, null, List.of(), new ReporteUsuarios.Embudo(0, false, List.of()),
                    List.of(), List.of(), 0);
        }

        // Quiénes usaron la app cada mes
        Map<YearMonth, Set<Long>> activosPorMes = repositorio.actividad(periodo).stream()
                .collect(Collectors.groupingBy(Actividad::mes,
                        Collectors.mapping(Actividad::usuarioId, Collectors.toSet())));
        Set<Long> activosEnPeriodo = new HashSet<>();
        periodo.meses().forEach(mes -> activosEnPeriodo.addAll(activosPorMes.getOrDefault(mes, Set.of())));

        Predicate<Persona> nuevaEnPeriodo = p -> dentro(YearMonth.from(p.registro()), periodo);
        List<Persona> nuevas = personas.stream().filter(nuevaEnPeriodo).toList();

        List<ReporteUsuarios.Mes> meses = periodo.meses().stream()
                .map(mes -> new ReporteUsuarios.Mes(mes.toString(),
                        (int) nuevas.stream().filter(p -> YearMonth.from(p.registro()).equals(mes)).count(),
                        activosPorMes.getOrDefault(mes, Set.of()).size()))
                .toList();

        // Embudo de activación: de las cuentas nuevas, cuántas dieron cada paso
        boolean embudoSuficiente = Anonimato.suficiente(nuevas.size());
        List<ReporteUsuarios.Paso> pasos = !embudoSuficiente ? List.of() : List.of(
                paso("Crearon su cuenta", nuevas, p -> true),
                paso("Registraron un ingreso o un gasto", nuevas, Persona::registroMovimiento),
                paso("Usaron la app en 2 días o más", nuevas, p -> p.diasDeUso() >= 2),
                paso("Crearon un presupuesto o una meta", nuevas, Persona::planifico));

        // Uso de funciones entre quienes usaron la app en el período
        List<Persona> activos = personas.stream().filter(p -> activosEnPeriodo.contains(p.id())).toList();
        List<ReporteUsuarios.Uso> usos = !Anonimato.suficiente(activos.size()) ? List.of() : List.of(
                uso("Movimientos automáticos", activos, Persona::tieneAutomaticos),
                uso("Presupuesto mensual", activos, Persona::presupuestoEnPeriodo),
                uso("Metas de ahorro", activos, Persona::tieneMetas),
                uso("Separan dinero para ahorrar", activos, Persona::separoAhorro),
                uso("Pagos en dólares o euros", activos, Persona::usoOtraMoneda),
                uso("Perfil completo", activos,
                        p -> p.indicoSexo() && p.indicoDistrito() && p.indicoNacimiento()))
                .stream().sorted(Comparator.comparingInt(ReporteUsuarios.Uso::personas).reversed()).toList();

        // Retención: de los que se registraron en un mes, cuántos volvieron 1, 2 y 3 meses después
        Map<YearMonth, List<Persona>> porMesDeRegistro = nuevas.stream()
                .collect(Collectors.groupingBy(p -> YearMonth.from(p.registro())));
        List<ReporteUsuarios.Cohorte> cohortes = new ArrayList<>();
        int cohortesOcultas = 0;
        for (YearMonth mes : periodo.meses()) {
            List<Persona> cohorte = porMesDeRegistro.getOrDefault(mes, List.of());
            if (cohorte.isEmpty()) {
                continue;
            }
            if (!Anonimato.suficiente(cohorte.size())) {
                cohortesOcultas++;
                continue;
            }
            List<Double> retencion = new ArrayList<>();
            for (int k = 1; k <= MESES_RETENCION; k++) {
                YearMonth despues = mes.plusMonths(k);
                Set<Long> activosEseMes = activosPorMes.getOrDefault(despues, Set.of());
                retencion.add(despues.isAfter(mesActual) ? null
                        : porcentaje(cohorte.stream().filter(p -> activosEseMes.contains(p.id())).count(),
                                cohorte.size()));
            }
            cohortes.add(new ReporteUsuarios.Cohorte(mes.toString(), cohorte.size(), retencion));
        }

        return new ReporteUsuarios(periodo.desde().toString(), periodo.hasta().toString(), MINIMO, personas.size(),
                true, nuevas.size(), activos.size(), porcentaje(activos.size(), personas.size()), meses,
                new ReporteUsuarios.Embudo(nuevas.size(), embudoSuficiente, pasos), usos, cohortes, cohortesOcultas);
    }

    // =====================================================================
    // Finanzas: cuánto entra y sale, en qué se gasta y cuánto se ahorra
    // =====================================================================

    @Transactional(readOnly = true)
    public ReporteFinanzas finanzas(String desde, String hasta) {
        YearMonth mesActual = YearMonth.now(LIMA);
        PeriodoReporte periodo = PeriodoReporte.de(desde, hasta, mesActual);
        List<Persona> conMovimientos = repositorio.personas(periodo).stream().filter(p -> p.movimientos() > 0)
                .toList();
        int n = conMovimientos.size();
        if (!Anonimato.suficiente(n)) {
            return new ReporteFinanzas(periodo.desde().toString(), periodo.hasta().toString(), MINIMO, n, false,
                    null, null, null, null, 0, List.of(), List.of(), List.of(), null, null, List.of(), null);
        }

        BigDecimal ingresos = sumar(conMovimientos, Persona::ingresos);
        BigDecimal gastos = sumar(conMovimientos, Persona::gastos);
        long movimientos = conMovimientos.stream().mapToLong(Persona::movimientos).sum();
        List<Dia> dias = repositorio.dias(periodo);

        // Por mes (un mes con menos de 5 personas no se muestra)
        List<ReporteFinanzas.Mes> meses = periodo.meses().stream().map(mes -> {
            List<Dia> delMes = dias.stream().filter(d -> YearMonth.from(d.fecha()).equals(mes)).toList();
            if (!Anonimato.suficiente(personasDistintas(delMes, d -> d.movimientos() > 0))) {
                return new ReporteFinanzas.Mes(mes.toString(), null, null);
            }
            return new ReporteFinanzas.Mes(mes.toString(), dinero(sumar(delMes, Dia::ingresos)),
                    dinero(sumar(delMes, Dia::gastos)));
        }).toList();

        // Por día de la semana
        List<ReporteFinanzas.DiaSemana> diasSemana = new ArrayList<>();
        for (DayOfWeek dia : DayOfWeek.values()) {
            List<Dia> eseDia = dias.stream().filter(d -> d.fecha().getDayOfWeek() == dia).toList();
            BigDecimal total = sumar(eseDia, Dia::gastos);
            boolean visible = Anonimato.suficiente(personasDistintas(eseDia, d -> d.gastos().signum() > 0));
            diasSemana.add(new ReporteFinanzas.DiaSemana(dia.getValue(), DIAS[dia.getValue() - 1],
                    visible ? dinero(total) : null, visible ? porcentaje(total, gastos) : null));
        }

        // Pagos en otras monedas
        int personasOtraMoneda = personasDistintas(dias, d -> d.enOtraMoneda() > 0);
        ReporteFinanzas.OtraMoneda otraMoneda;
        if (Anonimato.suficiente(personasOtraMoneda)) {
            int enOtraMoneda = dias.stream().mapToInt(Dia::enOtraMoneda).sum();
            otraMoneda = new ReporteFinanzas.OtraMoneda(personasOtraMoneda, enOtraMoneda,
                    porcentaje(enOtraMoneda, movimientos), dinero(sumar(dias, Dia::solesOtraMoneda)));
        } else {
            otraMoneda = new ReporteFinanzas.OtraMoneda(personasOtraMoneda, null, null, null);
        }

        return new ReporteFinanzas(periodo.desde().toString(), periodo.hasta().toString(), MINIMO, n, true,
                dinero(ingresos), dinero(gastos), tasaAhorro(ingresos, gastos),
                promedioMensual(gastos, n, periodo.cantidadMeses()), movimientos, meses,
                categorias(repositorio.gastosPorCategoria(periodo), gastos), nivelesAhorro(conMovimientos),
                presupuestos(repositorio.presupuestos(periodo), mesActual), metas(repositorio.metas(periodo)),
                diasSemana, otraMoneda);
    }

    /** Lo que se gastó en cada categoría (de lo que más a lo que menos). */
    private static List<ReporteFinanzas.Categoria> categorias(List<GastoCategoria> filas, BigDecimal gastoTotal) {
        record Valor(BigDecimal total, String icono, String color) {
        }
        Map<Long, List<GastoCategoria>> porCategoria = filas.stream()
                .collect(Collectors.groupingBy(GastoCategoria::categoriaId, LinkedHashMap::new, Collectors.toList()));
        List<Grupo<Valor>> grupos = porCategoria.values().stream().map(lista -> {
            GastoCategoria primera = lista.get(0);
            Set<Long> personas = lista.stream().map(GastoCategoria::usuarioId).collect(Collectors.toSet());
            return new Grupo<>(primera.nombre(), personas,
                    new Valor(sumar(lista, GastoCategoria::total), primera.icono(), primera.color()));
        }).toList();
        return Anonimato.proteger(grupos, OTRAS_CATEGORIAS,
                        (a, b) -> new Valor(a.total().add(b.total()), "etiqueta", "gris"))
                .stream()
                .map(g -> new ReporteFinanzas.Categoria(g.nombre(), g.valor().icono(), g.valor().color(),
                        dinero(g.valor().total()), porcentaje(g.valor().total(), gastoTotal), g.esOtros()))
                .sorted(Comparator.comparing(ReporteFinanzas.Categoria::otras)
                        .thenComparing(ReporteFinanzas.Categoria::total, Comparator.reverseOrder()))
                .toList();
    }

    /** Cuántas personas ahorran cuánto de lo que ganan (en orden, de gastar de más a ahorrar mucho). */
    private static List<ReporteFinanzas.Nivel> nivelesAhorro(List<Persona> personas) {
        Map<String, Integer> conteo = new LinkedHashMap<>();
        for (String nivel : List.of("Gastan más de lo que ganan", "Ahorran menos del 10 %",
                "Ahorran del 10 % al 20 %", "Ahorran 20 % o más", "No registraron ingresos")) {
            conteo.put(nivel, 0);
        }
        for (Persona p : personas) {
            Double tasa = tasaAhorro(p.ingresos(), p.gastos());
            String nivel = tasa == null ? "No registraron ingresos"
                    : tasa < 0 ? "Gastan más de lo que ganan"
                    : tasa < 10 ? "Ahorran menos del 10 %"
                    : tasa < 20 ? "Ahorran del 10 % al 20 %"
                    : "Ahorran 20 % o más";
            conteo.merge(nivel, 1, Integer::sum);
        }
        // 0 personas se muestra (no revela a nadie); de 1 a 4, no
        return conteo.entrySet().stream()
                .map(e -> new ReporteFinanzas.Nivel(e.getKey(),
                        e.getValue() == 0 || Anonimato.suficiente(e.getValue()) ? e.getValue() : null))
                .toList();
    }

    /** Presupuestos de meses que ya terminaron: cuántos no se pasaron del límite. */
    private static ReporteFinanzas.Cumplimiento presupuestos(List<ReporteRepository.Presupuesto> todos,
            YearMonth mesActual) {
        List<ReporteRepository.Presupuesto> terminados = todos.stream().filter(p -> p.mes().isBefore(mesActual))
                .toList();
        Set<Long> personas = terminados.stream().map(ReporteRepository.Presupuesto::usuarioId)
                .collect(Collectors.toSet());
        if (!Anonimato.suficiente(personas.size())) {
            return new ReporteFinanzas.Cumplimiento(terminados.size(), null, null, null);
        }
        long cumplidos = terminados.stream().filter(p -> p.gastado().compareTo(p.limite()) <= 0).count();
        double usoPromedio = terminados.stream()
                .mapToDouble(p -> p.gastado().doubleValue() * 100 / p.limite().doubleValue()).average().orElse(0);
        return new ReporteFinanzas.Cumplimiento(terminados.size(), (int) cumplidos,
                porcentaje(cumplidos, terminados.size()), redondear(usoPromedio));
    }

    /** Metas de ahorro: cuántas llegaron a su objetivo y cuánto avanzaron en promedio. */
    private static ReporteFinanzas.Cumplimiento metas(List<ReporteRepository.Meta> metas) {
        Set<Long> personas = metas.stream().map(ReporteRepository.Meta::usuarioId).collect(Collectors.toSet());
        if (!Anonimato.suficiente(personas.size())) {
            return new ReporteFinanzas.Cumplimiento(metas.size(), null, null, null);
        }
        long cumplidas = metas.stream().filter(m -> m.ahorrado().compareTo(m.objetivo()) >= 0).count();
        double avancePromedio = metas.stream()
                .mapToDouble(m -> Math.min(100, m.ahorrado().doubleValue() * 100 / m.objetivo().doubleValue()))
                .average().orElse(0);
        return new ReporteFinanzas.Cumplimiento(metas.size(), (int) cumplidas, porcentaje(cumplidas, metas.size()),
                redondear(avancePromedio));
    }

    // =====================================================================
    // Segmentos: gasto y ahorro por región, sexo y edad
    // =====================================================================

    @Transactional(readOnly = true)
    public ReporteSegmentos segmentos(String desde, String hasta) {
        PeriodoReporte periodo = PeriodoReporte.de(desde, hasta, YearMonth.now(LIMA));
        List<Persona> poblacion = repositorio.personas(periodo);
        List<Persona> conMovimientos = poblacion.stream().filter(p -> p.movimientos() > 0).toList();
        if (!Anonimato.suficiente(conMovimientos.size())) {
            return new ReporteSegmentos(periodo.desde().toString(), periodo.hasta().toString(), MINIMO,
                    conMovimientos.size(), false, List.of(), List.of());
        }
        int meses = periodo.cantidadMeses();
        LocalDate fin = periodo.fin();
        List<ReporteSegmentos.Dimension> dimensiones = List.of(
                dimension("region", "Región", conMovimientos, p -> conValor(p.departamento()), null, meses),
                dimension("sexo", "Sexo", conMovimientos, p -> conValor(p.sexo()), null, meses),
                dimension("edad", "Edad", conMovimientos, p -> rangoDeEdad(p.fechaNacimiento(), fin), EDADES,
                        meses));
        List<ReporteSegmentos.Completitud> completitud = List.of(
                completitud("Sexo", poblacion, Persona::indicoSexo),
                completitud("Estado civil", poblacion, Persona::indicoEstadoCivil),
                completitud("Fecha de nacimiento", poblacion, Persona::indicoNacimiento),
                completitud("Distrito", poblacion, Persona::indicoDistrito));
        return new ReporteSegmentos(periodo.desde().toString(), periodo.hasta().toString(), MINIMO,
                conMovimientos.size(), true, dimensiones, completitud);
    }

    /**
     * Agrupa a las personas (ej. por región) y protege los grupos pequeños.
     *
     * @param orden orden fijo de los grupos (ej. rangos de edad); si es null, de más a menos personas
     */
    private static ReporteSegmentos.Dimension dimension(String clave, String nombre, List<Persona> personas,
            Function<Persona, String> grupoDe, List<String> orden, int meses) {
        record Totales(BigDecimal ingresos, BigDecimal gastos) {
            Totales sumar(Totales otro) {
                return new Totales(ingresos.add(otro.ingresos), gastos.add(otro.gastos));
            }
        }
        Map<String, List<Persona>> porGrupo = personas.stream().collect(Collectors.groupingBy(grupoDe));
        Comparator<String> comparador = orden != null ? Comparator.comparingInt(orden::indexOf)
                : Comparator.<String, Boolean>comparing(SIN_INDICAR::equals)
                        .thenComparing(g -> porGrupo.get(g).size(), Comparator.reverseOrder())
                        .thenComparing(Comparator.naturalOrder());
        List<Grupo<Totales>> grupos = porGrupo.keySet().stream().sorted(comparador).map(g -> {
            List<Persona> miembros = porGrupo.get(g);
            return new Grupo<>(g, miembros.stream().map(Persona::id).collect(Collectors.toSet()),
                    new Totales(sumar(miembros, Persona::ingresos), sumar(miembros, Persona::gastos)));
        }).toList();
        List<ReporteSegmentos.Segmento> segmentos = Anonimato.proteger(grupos, OTROS_GRUPOS, Totales::sumar)
                .stream()
                .map(g -> new ReporteSegmentos.Segmento(g.nombre(), g.cantidad(),
                        promedioMensual(g.valor().gastos(), g.cantidad(), meses),
                        tasaAhorro(g.valor().ingresos(), g.valor().gastos()), g.esOtros()))
                .toList();
        return new ReporteSegmentos.Dimension(clave, nombre, segmentos);
    }

    private static ReporteSegmentos.Completitud completitud(String dato, List<Persona> personas,
            Predicate<Persona> indico) {
        long cuantos = personas.stream().filter(indico).count();
        return new ReporteSegmentos.Completitud(dato, (int) cuantos, porcentaje(cuantos, personas.size()));
    }

    /** Rango de edad al final del período. */
    static String rangoDeEdad(LocalDate nacimiento, LocalDate fecha) {
        if (nacimiento == null) {
            return SIN_INDICAR;
        }
        int edad = Period.between(nacimiento, fecha).getYears();
        if (edad < 18) {
            return EDADES.get(0);
        }
        if (edad < 25) {
            return EDADES.get(1);
        }
        if (edad < 35) {
            return EDADES.get(2);
        }
        return edad < 45 ? EDADES.get(3) : EDADES.get(4);
    }

    // =====================================================================
    // Ayudas
    // =====================================================================

    private static ReporteUsuarios.Paso paso(String nombre, List<Persona> base, Predicate<Persona> condicion) {
        long cuantos = base.stream().filter(condicion).count();
        return new ReporteUsuarios.Paso(nombre, (int) cuantos, porcentaje(cuantos, base.size()));
    }

    private static ReporteUsuarios.Uso uso(String nombre, List<Persona> base, Predicate<Persona> condicion) {
        long cuantos = base.stream().filter(condicion).count();
        return new ReporteUsuarios.Uso(nombre, (int) cuantos, porcentaje(cuantos, base.size()));
    }

    private static boolean dentro(YearMonth mes, PeriodoReporte periodo) {
        return !mes.isBefore(periodo.desde()) && !mes.isAfter(periodo.hasta());
    }

    private static String conValor(String texto) {
        return texto == null ? SIN_INDICAR : texto;
    }

    private static int personasDistintas(List<Dia> dias, Predicate<Dia> condicion) {
        return (int) dias.stream().filter(condicion).map(Dia::usuarioId).distinct().count();
    }

    private static <T> BigDecimal sumar(List<T> lista, Function<T, BigDecimal> valor) {
        return lista.stream().map(valor).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** (ingresos − gastos) / ingresos, en porcentaje; null si no hubo ingresos. */
    static Double tasaAhorro(BigDecimal ingresos, BigDecimal gastos) {
        if (ingresos.signum() == 0) {
            return null;
        }
        return redondear(ingresos.subtract(gastos).doubleValue() * 100 / ingresos.doubleValue());
    }

    /** Lo que gastó en promedio cada persona en un mes. */
    private static BigDecimal promedioMensual(BigDecimal total, int personas, int meses) {
        return total.divide(BigDecimal.valueOf((long) personas * meses), 2, RoundingMode.HALF_UP);
    }

    private static Double porcentaje(long parte, long total) {
        return total == 0 ? null : redondear(parte * 100.0 / total);
    }

    private static Double porcentaje(BigDecimal parte, BigDecimal total) {
        return total.signum() == 0 ? null : redondear(parte.doubleValue() * 100 / total.doubleValue());
    }

    private static Double redondear(double valor) {
        return Math.round(valor * 10) / 10.0;
    }

    private static BigDecimal dinero(BigDecimal monto) {
        return monto.setScale(2, RoundingMode.HALF_UP);
    }
}
