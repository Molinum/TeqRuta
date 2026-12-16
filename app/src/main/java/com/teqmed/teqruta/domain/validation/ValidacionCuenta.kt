package com.teqmed.teqruta.domain.validation

/** Campos de los formularios de cuenta: registro, recuperar contraseña y perfil. */
enum class CampoCuenta { NOMBRE, EMAIL, PASSWORD_ACTUAL, PASSWORD, CONFIRMAR, CODIGO }

/**
 * Reglas de los formularios de cuenta. Devuelven el mensaje de error de cada campo inválido;
 * un mapa vacío significa que el formulario se puede enviar.
 */
object ValidacionCuenta {

    const val LARGO_MINIMO_PASSWORD = 6
    private val REGEX_CODIGO = Regex("^\\d{6}$")

    fun registro(nombre: String, email: String, password: String, confirmar: String): Map<CampoCuenta, String> =
        errores(
            CampoCuenta.NOMBRE to Validators.requerido(nombre, "Nombre"),
            CampoCuenta.EMAIL to Validators.correo(email),
            CampoCuenta.PASSWORD to passwordNueva(password),
            CampoCuenta.CONFIRMAR to coinciden(password, confirmar)
        )

    fun pedirCodigo(email: String): Map<CampoCuenta, String> = errores(CampoCuenta.EMAIL to Validators.correo(email))

    fun cambiarConCodigo(codigo: String, password: String, confirmar: String): Map<CampoCuenta, String> =
        errores(
            CampoCuenta.CODIGO to codigo(codigo),
            CampoCuenta.PASSWORD to passwordNueva(password),
            CampoCuenta.CONFIRMAR to coinciden(password, confirmar)
        )

    /** En el perfil la contraseña nueva es opcional: vacía, se conserva la actual. */
    fun perfil(
        nombre: String,
        email: String,
        passwordActual: String,
        passwordNueva: String,
        confirmar: String
    ): Map<CampoCuenta, String> = errores(
        CampoCuenta.NOMBRE to Validators.requerido(nombre, "Nombre"),
        CampoCuenta.EMAIL to Validators.correo(email),
        CampoCuenta.PASSWORD_ACTUAL to Validators.requerido(passwordActual, "Contraseña actual"),
        CampoCuenta.PASSWORD to if (passwordNueva.isEmpty()) ValidationResult.Valid else passwordNueva(passwordNueva),
        CampoCuenta.CONFIRMAR to coinciden(passwordNueva, confirmar)
    )

    fun passwordNueva(valor: String): ValidationResult =
        Validators.longitudMinima(valor, "La contraseña", LARGO_MINIMO_PASSWORD)

    fun coinciden(password: String, confirmar: String): ValidationResult =
        if (password == confirmar) ValidationResult.Valid else ValidationResult.Invalid("Las contraseñas no coinciden")

    fun codigo(valor: String): ValidationResult =
        if (REGEX_CODIGO.matches(valor.trim())) ValidationResult.Valid
        else ValidationResult.Invalid("El código tiene 6 dígitos")

    private fun errores(vararg resultados: Pair<CampoCuenta, ValidationResult>): Map<CampoCuenta, String> =
        resultados.mapNotNull { (campo, r) -> r.mensajeError?.let { campo to it } }.toMap()
}
