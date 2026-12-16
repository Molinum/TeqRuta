package com.teqmed.teqruta.domain.perfil

import com.teqmed.teqruta.domain.model.EstadoJornada
import com.teqmed.teqruta.domain.model.Rol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfilTest {

    // Jornada cerrada del técnico 10, cuyo jefe es el 20
    private val cerrada = JornadaVista(tecnicoId = 10, jefeDelTecnico = 20, estado = EstadoJornada.CERRADA)

    @Test
    fun `cada rol responde distinto a la misma pregunta`() {
        // Misma llamada, cuatro respuestas: el tipo real del perfil decide (polimorfismo)
        val perfiles: List<Perfil> = listOf(
            Perfil.de(Rol.TECNICO, 10),
            Perfil.de(Rol.JEFE, 20),
            Perfil.de(Rol.GERENCIA, 30),
            Perfil.de(Rol.ADMIN, 40)
        )
        assertEquals(listOf(true, true, false, false), perfiles.map { it.puedeVer(cerrada) })
        assertEquals(listOf(false, true, false, false), perfiles.map { it.puedeRevisar(cerrada) })
    }

    @Test
    fun `el jefe solo revisa jornadas cerradas de su equipo`() {
        val jefe = PerfilJefe(20)
        assertTrue(jefe.puedeRevisar(cerrada))
        assertFalse(jefe.puedeRevisar(cerrada.copy(estado = EstadoJornada.VALIDADA)))
        assertFalse(PerfilJefe(99).puedeRevisar(cerrada))
    }

    @Test
    fun `el tecnico ve su jornada pero no los costos y gerencia solo ve las validadas`() {
        val tecnico = PerfilTecnico(10)
        assertTrue(tecnico.puedeVer(cerrada))
        assertFalse(tecnico.veCostos(cerrada))
        assertFalse(PerfilTecnico(11).puedeVer(cerrada))

        val gerencia = PerfilGerencia(30)
        assertFalse(gerencia.puedeVer(cerrada))
        assertTrue(gerencia.veCostos(cerrada.copy(estado = EstadoJornada.VALIDADA)))
    }
}
