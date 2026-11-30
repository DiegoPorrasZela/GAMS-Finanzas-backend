package com.gams.finanzas.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gams.finanzas.dto.CategoriaRequest;
import com.gams.finanzas.dto.CategoriaResponse;
import com.gams.finanzas.entity.Categoria;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;
import com.gams.finanzas.exception.ConflictoException;
import com.gams.finanzas.exception.DatosInvalidosException;
import com.gams.finanzas.exception.RecursoNoEncontradoException;
import com.gams.finanzas.repository.CategoriaRepository;
import com.gams.finanzas.repository.MovimientoRecurrenteRepository;
import com.gams.finanzas.repository.MovimientoRepository;

@Service
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final MovimientoRepository movimientoRepository;
    private final MovimientoRecurrenteRepository recurrenteRepository;

    public CategoriaService(CategoriaRepository categoriaRepository, MovimientoRepository movimientoRepository,
            MovimientoRecurrenteRepository recurrenteRepository) {
        this.categoriaRepository = categoriaRepository;
        this.movimientoRepository = movimientoRepository;
        this.recurrenteRepository = recurrenteRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listar() {
        return categoriaRepository.findAllByOrderByTipoAscNombreAsc().stream()
                .map(CategoriaResponse::desde)
                .toList();
    }

    @Transactional
    public CategoriaResponse crear(CategoriaRequest datos) {
        String nombre = datos.nombre().trim();
        validarNombreNoReservado(nombre);
        if (categoriaRepository.existsByNombreIgnoreCaseAndTipo(nombre, datos.tipo())) {
            throw new ConflictoException("Ya existe la categoría \"" + nombre + "\" de tipo " + datos.tipo());
        }
        Categoria categoria = categoriaRepository.save(new Categoria(nombre, datos.tipo(), datos.icono(), datos.color()));
        return CategoriaResponse.desde(categoria);
    }

    @Transactional
    public CategoriaResponse actualizar(Long id, CategoriaRequest datos) {
        Categoria categoria = buscarEntidad(id);
        validarNoEsDelSistema(categoria);
        String nombre = datos.nombre().trim();
        validarNombreNoReservado(nombre);

        if (categoriaRepository.existsByNombreIgnoreCaseAndTipoAndIdNot(nombre, datos.tipo(), id)) {
            throw new ConflictoException("Ya existe la categoría \"" + nombre + "\" de tipo " + datos.tipo());
        }
        // Cambiar el tipo convertiría en ingresos los gastos ya registrados o programados (o al revés)
        if (categoria.getTipo() != datos.tipo() && estaEnUso(id)) {
            throw new ConflictoException(
                    "No se puede cambiar el tipo de una categoría que ya tiene movimientos o automáticos");
        }

        categoria.actualizar(nombre, datos.tipo());
        categoria.cambiarApariencia(datos.icono(), datos.color());
        return CategoriaResponse.desde(categoria);
    }

    @Transactional
    public void eliminar(Long id) {
        Categoria categoria = buscarEntidad(id);
        validarNoEsDelSistema(categoria);
        if (estaEnUso(id)) {
            throw new ConflictoException("No se puede eliminar una categoría que ya tiene movimientos o automáticos."
                    + " Desactívala: dejará de aparecer para movimientos nuevos y los que ya la usan se conservan.");
        }
        categoriaRepository.delete(categoria);
    }

    @Transactional
    public CategoriaResponse cambiarEstado(Long id, EstadoRegistro estado) {
        Categoria categoria = buscarEntidad(id);
        validarNoEsDelSistema(categoria);
        if (estado == EstadoRegistro.ACTIVO) {
            categoria.activar();
        } else {
            categoria.desactivar();
        }
        return CategoriaResponse.desde(categoria);
    }

    /**
     * Para registrar algo nuevo con una categoría: tiene que existir y estar activa. Si el registro ya tenía esa
     * categoría (se está editando otro dato), se acepta aunque esté inactiva.
     */
    @Transactional(readOnly = true)
    public Categoria buscarParaUsar(Long id, Categoria actual) {
        Categoria categoria = buscarEntidad(id);
        if (!categoria.estaActivo() && (actual == null || !actual.getId().equals(categoria.getId()))) {
            throw new DatosInvalidosException("La categoría \"" + categoria.getNombre()
                    + "\" está desactivada: elige otra");
        }
        return categoria;
    }

    /** En uso = algún usuario la tiene en un movimiento o en un automático (aunque aún no haya registrado nada). */
    private boolean estaEnUso(Long categoriaId) {
        return movimientoRepository.existsByCategoriaId(categoriaId)
                || recurrenteRepository.existsByCategoriaId(categoriaId);
    }

    /** Las categorías del sistema (saldo inicial, ahorro, retiro) sostienen reglas: no se renombran ni se borran. */
    private static void validarNoEsDelSistema(Categoria categoria) {
        if (categoria.esDelSistema()) {
            throw new ConflictoException("\"" + categoria.getNombre() + "\" es una categoría del sistema y no se puede modificar");
        }
    }

    private static void validarNombreNoReservado(String nombre) {
        if (Categoria.esNombreDelSistema(nombre)) {
            throw new ConflictoException("\"" + nombre + "\" es un nombre reservado del sistema");
        }
    }

    /** Usado también por MovimientoService para validar la categoría elegida. */
    @Transactional(readOnly = true)
    public Categoria buscarEntidad(Long id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La categoría " + id + " no existe"));
    }
}
