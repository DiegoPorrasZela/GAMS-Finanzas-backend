package com.gams.finanzas.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.gams.finanzas.dto.ReporteFinanzas;
import com.gams.finanzas.dto.ReporteSegmentos;
import com.gams.finanzas.dto.ReporteUsuarios;
import com.gams.finanzas.service.ReporteService;

/**
 * Reportes del negocio. Requiere el permiso REPORTES_VER (SecurityConfig). Solo lectura y solo datos agregados.
 * Período opcional: ?desde=2026-06&hasta=2026-11 (sin él, los últimos 6 meses).
 */
@RestController
@RequestMapping("/api/reportes")
public class ReporteController {

    private final ReporteService reporteService;

    public ReporteController(ReporteService reporteService) {
        this.reporteService = reporteService;
    }

    @GetMapping("/usuarios")
    public ReporteUsuarios usuarios(@RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta) {
        return reporteService.usuarios(desde, hasta);
    }

    @GetMapping("/finanzas")
    public ReporteFinanzas finanzas(@RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta) {
        return reporteService.finanzas(desde, hasta);
    }

    @GetMapping("/segmentos")
    public ReporteSegmentos segmentos(@RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta) {
        return reporteService.segmentos(desde, hasta);
    }
}
