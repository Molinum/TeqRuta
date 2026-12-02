package com.teqmed.teqruta.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teqmed.teqruta.data.local.entity.TarifaCombustible
import com.teqmed.teqruta.data.local.entity.Vehiculo
import com.teqmed.teqruta.data.repository.AdminRepository
import com.teqmed.teqruta.data.repository.PrecioOficialRepository
import com.teqmed.teqruta.domain.combustible.PrecioOficial
import com.teqmed.teqruta.domain.combustible.TipoCombustible
import com.teqmed.teqruta.domain.validation.Validators
import com.teqmed.teqruta.ui.util.formatearFecha
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

enum class CampoTarifa { COMBUSTIBLE, PRECIO, VIGENCIA }

data class TarifaForm(
    val combustible: TipoCombustible? = null,
    val precio: String = "",
    val vigenteDesde: String = "",
    val errores: Map<CampoTarifa, String> = emptyMap(),
    val errorGeneral: String? = null,
    val guardando: Boolean = false
)

/** Consulta del precio de referencia a la API de la CNE; puede no estar disponible. */
sealed interface PrecioOficialState {
    data object Cargando : PrecioOficialState
    data class Disponible(val precios: List<PrecioOficial>) : PrecioOficialState
    data class NoDisponible(val mensaje: String) : PrecioOficialState
}

/** Situación de un combustible: la tarifa que rige hoy y el precio de referencia de la CNE. */
data class ResumenCombustible(
    val tipo: TipoCombustible,
    val vigente: TarifaCombustible?,
    val referencia: PrecioOficial?,
    /** Vehículos activos que usan este combustible: sus traslados se costean con esta tarifa. */
    val vehiculos: Int
) {
    /** Cuánto se aleja la tarifa vigente del precio de referencia (0,05 = 5% más cara). */
    val diferencia: Double?
        get() = if (vigente != null && referencia != null) {
            (vigente.precioLitro - referencia.precioLitro) / referencia.precioLitro
        } else {
            null
        }
}

/** Resumen de cada combustible a la fecha [ahora]; las tarifas posteriores están programadas. */
fun resumirCombustibles(
    tarifas: List<TarifaCombustible>,
    vehiculos: List<Vehiculo>,
    referencias: List<PrecioOficial>,
    ahora: Long
): List<ResumenCombustible> = TipoCombustible.entries.map { tipo ->
    ResumenCombustible(
        tipo = tipo,
        vigente = tarifas.filter { it.combustible == tipo && it.vigenteDesde <= ahora }.maxByOrNull { it.vigenteDesde },
        referencia = referencias.find { it.tipo == tipo },
        vehiculos = vehiculos.count { it.activo && it.combustible == tipo }
    )
}

data class TarifaState(
    val combustibles: List<ResumenCombustible> = emptyList(),
    /** Historial de precios de todos los combustibles, del más reciente al más antiguo. */
    val tarifas: List<TarifaCombustible> = emptyList(),
    /** Tarifas que rigen hoy (una por combustible); las posteriores a hoy están programadas. */
    val vigenteIds: Set<Long> = emptySet(),
    val form: TarifaForm? = null,
    val oficial: PrecioOficialState = PrecioOficialState.Cargando
)

/**
 * Tarifas de combustible por litro con fecha de vigencia (RF-ADM-05), una por combustible. El
 * precio de referencia de la CNE (RF-EFT-02) ayuda al administrador a mantenerlas al día.
 */
class TarifaViewModel(
    private val adminRepository: AdminRepository,
    private val precioOficialRepository: PrecioOficialRepository
) : ViewModel() {

    private val form = MutableStateFlow<TarifaForm?>(null)
    private val oficial = MutableStateFlow<PrecioOficialState>(PrecioOficialState.Cargando)

    val estado: StateFlow<TarifaState> = combine(
        adminRepository.observarTarifas(), adminRepository.observarVehiculos(), form, oficial
    ) { tarifas, vehiculos, formActual, precioOficial ->
        val referencias = (precioOficial as? PrecioOficialState.Disponible)?.precios.orEmpty()
        val combustibles = resumirCombustibles(tarifas, vehiculos, referencias, System.currentTimeMillis())
        TarifaState(
            combustibles = combustibles,
            tarifas = tarifas,
            vigenteIds = combustibles.mapNotNull { it.vigente?.id }.toSet(),
            form = formActual,
            oficial = precioOficial
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TarifaState())

    init {
        consultarPrecioOficial()
    }

    /** Pide el precio de referencia a la CNE; el repositorio lo reutiliza de memoria si es reciente. */
    fun consultarPrecioOficial(forzar: Boolean = false) {
        oficial.value = PrecioOficialState.Cargando
        viewModelScope.launch {
            oficial.value = precioOficialRepository.obtener(forzar).fold(
                onSuccess = { precios ->
                    if (precios.isEmpty()) PrecioOficialState.NoDisponible("La CNE no tiene precios vigentes para la región")
                    else PrecioOficialState.Disponible(precios)
                },
                onFailure = { PrecioOficialState.NoDisponible(it.message ?: "No se pudo consultar la CNE") }
            )
        }
    }

    fun nuevo() {
        form.value = TarifaForm(vigenteDesde = formatearFecha(System.currentTimeMillis()))
    }

    /**
     * Abre el formulario para el combustible del precio de referencia, con ese precio ya cargado;
     * el administrador puede ajustarlo antes de guardar.
     */
    fun usarPrecioOficial(precio: PrecioOficial) {
        form.value = TarifaForm(
            combustible = precio.tipo,
            precio = precio.precioLitro.roundToLong().toString(),
            vigenteDesde = formatearFecha(System.currentTimeMillis())
        )
    }

    fun cerrarForm() { form.value = null }

    fun onCombustibleChange(v: TipoCombustible) =
        form.update { f -> f?.copy(combustible = v, errores = f.errores - CampoTarifa.COMBUSTIBLE) }

    fun onPrecioChange(v: String) =
        form.update { f -> f?.copy(precio = v, errores = f.errores - CampoTarifa.PRECIO) }

    fun onVigenciaChange(v: String) =
        form.update { f -> f?.copy(vigenteDesde = v, errores = f.errores - CampoTarifa.VIGENCIA) }

    fun guardar() {
        val f = form.value ?: return
        if (f.guardando) return
        // La vigencia se compara con la última tarifa del mismo combustible
        val ultima = estado.value.tarifas.firstOrNull { it.combustible == f.combustible }
        val errores = buildMap {
            agregar(CampoTarifa.COMBUSTIBLE, Validators.seleccion(f.combustible, "un combustible"))
            agregar(CampoTarifa.PRECIO, Validators.decimalPositivo(f.precio, "El precio"))
            agregar(
                CampoTarifa.VIGENCIA,
                Validators.fechaNoAnterior(
                    f.vigenteDesde, ultima?.vigenteDesde,
                    "la tarifa anterior (${ultima?.let { formatearFecha(it.vigenteDesde) }})"
                )
            )
        }
        if (errores.isNotEmpty()) {
            form.update { it?.copy(errores = errores) }
            return
        }
        viewModelScope.launch {
            form.update { it?.copy(guardando = true, errorGeneral = null) }
            adminRepository.registrarTarifa(
                TarifaCombustible(
                    precioLitro = Validators.parsearDecimal(f.precio) ?: 0.0,
                    vigenteDesde = Validators.parsearFecha(f.vigenteDesde) ?: System.currentTimeMillis(),
                    combustible = f.combustible ?: TipoCombustible.DIESEL
                )
            )
                .onSuccess { form.value = null }
                .onFailure { e -> form.update { it?.copy(guardando = false, errorGeneral = e.message) } }
        }
    }
}
