package com.teqmed.teqruta.domain.perfil

import com.teqmed.teqruta.domain.model.EstadoJornada
import com.teqmed.teqruta.domain.model.Rol

/** Lo mínimo que un perfil necesita saber de una jornada para decidir qué puede hacer con ella. */
data class JornadaVista(
    val tecnicoId: Long,
    /** Jefe a cargo del técnico de la jornada. */
    val jefeDelTecnico: Long?,
    val estado: EstadoJornada
)

/**
 * Lo que cada rol puede hacer en la app (RN-15). Cada rol es una subclase que responde a su
 * manera las mismas preguntas; quien usa un [Perfil] no pregunta qué rol es, solo llama a
 * [puedeVer], [puedeRevisar], etc. (polimorfismo).
 */
abstract class Perfil(val usuarioId: Long) {

    abstract val rol: Rol

    /** Qué puede hacer este perfil, para mostrarlo en Mi perfil. */
    abstract val permisos: List<String>

    /** ¿Puede ver esta jornada? */
    abstract fun puedeVer(jornada: JornadaVista): Boolean

    /** ¿Puede validarla o rechazarla? Por defecto nadie; solo el jefe lo redefine. */
    open fun puedeRevisar(jornada: JornadaVista): Boolean = false

    /** ¿Ve los costos, km oficiales y desviaciones de la jornada? */
    open fun veCostos(jornada: JornadaVista): Boolean = puedeVer(jornada)

    companion object {
        /** Crea el perfil que corresponde al rol del usuario. */
        fun de(rol: Rol, usuarioId: Long): Perfil = when (rol) {
            Rol.TECNICO -> PerfilTecnico(usuarioId)
            Rol.JEFE -> PerfilJefe(usuarioId)
            Rol.GERENCIA -> PerfilGerencia(usuarioId)
            Rol.ADMIN -> PerfilAdministrador(usuarioId)
        }
    }
}

/** Registra sus propias jornadas y solo ve esas. */
class PerfilTecnico(usuarioId: Long) : Perfil(usuarioId) {
    override val rol = Rol.TECNICO
    override val permisos = listOf(
        "Iniciar y cerrar tus jornadas",
        "Registrar salidas y llegadas con el odómetro",
        "Ver tu historial de jornadas"
    )

    override fun puedeVer(jornada: JornadaVista) = jornada.tecnicoId == usuarioId

    /** El técnico ve sus km y su desviación, pero no los costos que paga la empresa. */
    override fun veCostos(jornada: JornadaVista) = false
}

/** Ve las jornadas de los técnicos a su cargo y valida o rechaza las cerradas. */
class PerfilJefe(usuarioId: Long) : Perfil(usuarioId) {
    override val rol = Rol.JEFE
    override val permisos = listOf(
        "Ver las jornadas de los técnicos a tu cargo",
        "Validar o rechazar las jornadas cerradas"
    )

    override fun puedeVer(jornada: JornadaVista) = jornada.jefeDelTecnico == usuarioId

    /** Una jornada Validada o Rechazada ya no se puede cambiar (RN-10). */
    override fun puedeRevisar(jornada: JornadaVista) = puedeVer(jornada) && jornada.estado == EstadoJornada.CERRADA
}

/** Ve los costos de todas las jornadas validadas, para los reportes (RN-12). */
class PerfilGerencia(usuarioId: Long) : Perfil(usuarioId) {
    override val rol = Rol.GERENCIA
    override val permisos = listOf("Ver el reporte mensual de costos de traslado")

    override fun puedeVer(jornada: JornadaVista) = jornada.estado == EstadoJornada.VALIDADA
}

/** Administra el catálogo y los usuarios; no trabaja con jornadas. */
class PerfilAdministrador(usuarioId: Long) : Perfil(usuarioId) {
    override val rol = Rol.ADMIN
    override val permisos = listOf(
        "Administrar destinos, vehículos, tramos y tarifas",
        "Crear usuarios y aprobar las cuentas nuevas"
    )

    override fun puedeVer(jornada: JornadaVista) = false
}
