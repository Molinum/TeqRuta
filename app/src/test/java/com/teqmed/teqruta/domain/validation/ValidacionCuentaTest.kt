package com.teqmed.teqruta.domain.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidacionCuentaTest {

    @Test
    fun `el registro marca cada campo con su error`() {
        val errores = ValidacionCuenta.registro(nombre = "", email = "correo@", password = "123", confirmar = "124")
        assertEquals(
            setOf(CampoCuenta.NOMBRE, CampoCuenta.EMAIL, CampoCuenta.PASSWORD, CampoCuenta.CONFIRMAR),
            errores.keys
        )
        assertEquals("Las contraseñas no coinciden", errores[CampoCuenta.CONFIRMAR])
        assertTrue(ValidacionCuenta.registro("Ana", "ana@teqmed.cl", "secreta1", "secreta1").isEmpty())
    }

    @Test
    fun `en el perfil la contrasena nueva es opcional pero la actual no`() {
        assertTrue(ValidacionCuenta.perfil("Ana", "ana@teqmed.cl", "actual1", "", "").isEmpty())
        assertEquals(
            setOf(CampoCuenta.PASSWORD_ACTUAL),
            ValidacionCuenta.perfil("Ana", "ana@teqmed.cl", "", "", "").keys
        )
    }

    @Test
    fun `el codigo de recuperacion tiene 6 digitos`() {
        assertTrue(ValidacionCuenta.codigo("123456").esValido)
        assertTrue(!ValidacionCuenta.codigo("12345").esValido)
        assertTrue(!ValidacionCuenta.codigo("12a456").esValido)
    }
}
