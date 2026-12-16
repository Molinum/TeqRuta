# Las 5 pruebas clave

El proyecto tiene más pruebas (todas en `app/src/test` y `server/test_app.py`), pero estas cinco
cubren las decisiones más importantes y son las que conviene mostrar y explicar en la defensa.
Todas son pruebas unitarias con JUnit sobre lógica pura de Kotlin (sin Android, sin red y sin
base de datos), por eso corren en segundos:

Las cinco juntas, y solo ellas (la clase `PruebasClave` las agrupa en una suite de JUnit):

```
./gradlew testDebugUnitTest --tests "*PruebasClave"
```

El resultado queda en `app/build/reports/tests/testDebugUnitTest/index.html`. Todas las pruebas
de la app: `./gradlew testDebugUnitTest`. Solo una: `./gradlew testDebugUnitTest --tests "*CalculadoraCostoTest"`.

En Android Studio: abrir `app/src/test/java/com/teqmed/teqruta/PruebasClave.kt` y presionar el
triángulo verde junto a la clase.

## 1. El costo se paga por los km oficiales — `CalculadoraCostoTest`

`app/src/test/java/com/teqmed/teqruta/domain/calculo/CalculadoraCostoTest.kt`

**Qué protege:** la regla central del negocio. El costo de un traslado es
`km oficiales ÷ rendimiento × precio del litro + peaje`. Si el técnico declara más km de los
oficiales, igual se pagan los oficiales (`con desviacion se cobran igual los km oficiales`); si el
trayecto no tiene tramo oficial se usan los declarados y no se cobra peaje
(`no catalogado usa km declarados y no cobra peaje`).

**Por qué importa:** es la razón de existir de la app: que el costo no dependa de lo que anote el
técnico. Si alguien cambia la fórmula, esta prueba falla.

## 2. Una jornada sin alertas se valida sola — `PoliticaValidacionTest`

`app/src/test/java/com/teqmed/teqruta/domain/calculo/PoliticaValidacionTest.kt`

**Qué protege:** al cerrar la jornada, si ningún traslado tiene desviación ni es "no catalogado",
queda **Validada** automáticamente; basta un traslado con alerta para que quede **Cerrada** y la
revise el jefe (`un solo traslado con alerta deja la jornada para el jefe`). Además, solo los
traslados con alerta exigen motivo.

**Por qué importa:** así el jefe solo revisa lo que de verdad necesita revisión.

## 3. La sincronización nunca pisa un cambio sin enviar — `ReglasSincronizacionTest`

`app/src/test/java/com/teqmed/teqruta/data/sync/ReglasSincronizacionTest.kt`

**Qué protege:** las reglas que hacen funcionar el modo sin conexión:
- Lo que baja del servidor reemplaza la copia del teléfono, **salvo** que el teléfono tenga
  cambios propios aún sin enviar (`el servidor no pisa un cambio hecho sin conexion…`).
- Si el técnico modifica la jornada mientras se está enviando, sigue pendiente y se vuelve a
  enviar (`una jornada modificada mientras se enviaba sigue pendiente`).
- Una foto con ruta del teléfono todavía falta por subir.

**Por qué importa:** sin estas reglas, al volver la señal se podría perder un traslado registrado
sin conexión.

## 4. Cada rol responde distinto a la misma pregunta — `PerfilTest`

`app/src/test/java/com/teqmed/teqruta/domain/perfil/PerfilTest.kt`

**Qué protege:** los permisos de cada rol, implementados con herencia y polimorfismo. `Perfil` es
una clase abstracta y cada rol (técnico, jefe, gerencia, administrador) la extiende. La prueba
arma una lista de `Perfil` y les hace la misma pregunta (`puedeVer`, `puedeRevisar`): cada
subclase responde según su rol (`cada rol responde distinto a la misma pregunta`). También
verifica que el jefe solo revise jornadas cerradas de su equipo.

**Por qué importa:** es la regla de quién ve qué (RN-15), y muestra el polimorfismo en acción.

## 5. Los formularios de cuenta validan cada campo — `ValidacionCuentaTest`

`app/src/test/java/com/teqmed/teqruta/domain/validation/ValidacionCuentaTest.kt`

**Qué protege:** crear cuenta, recuperar contraseña y mi perfil. Cada campo inválido devuelve su
propio mensaje (nombre vacío, correo mal escrito, contraseña corta, contraseñas que no
coinciden); en el perfil la contraseña nueva es opcional pero la actual es obligatoria; el código
de recuperación tiene 6 dígitos.

**Por qué importa:** la validación está en `domain/`, separada de la pantalla: el ViewModel la
usa y el Composable solo muestra el mensaje. Por eso se puede probar sin abrir la app.

## Y en el servidor

`server/test_app.py` prueba la API sobre una base temporal (14 pruebas). Las más relevantes para
explicar: `test_cada_rol_solo_hace_lo_suyo` (permisos por rol con el token de sesión),
`test_el_jefe_valida_sin_poder_cambiar_lo_que_registro_el_tecnico` y
`test_el_servidor_calcula_el_costo_y_exige_motivo_si_hay_desviacion`.

```
cd server && .venv/bin/python -m unittest -v test_app
```
