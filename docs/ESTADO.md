# TeqRuta — Estado actual y próximos pasos

Documento para retomar el proyecto sin contexto previo. Resume hacia dónde va el proyecto, qué
está hecho, por qué se tomaron las decisiones importantes y qué sigue.

Última actualización: 16-12-2026.

## 1. Objetivo actual

Entrega de la **Evaluación Final Transversal (EFT)** de DSY1105. Las pautas están en
[`EFT_DSY1105_Encargo_ Estudiante.pdf`](EFT_DSY1105_Encargo_%20Estudiante.pdf) y
[`Ev. Parcial 4_Encargo_Estudiante_ DSY1105.pdf`](Ev.%20Parcial%204_Encargo_Estudiante_%20DSY1105.pdf).
Indicaciones del docente que mandan sobre la pauta:

- Debe funcionar de punta a punta desde la API, **incluidas las listas desplegables**: todas se
  llenan con el catálogo de la API (las opciones fijas están en la tabla `opciones` del servidor).
- Deben correr las 5 pruebas unitarias: `./gradlew testDebugUnitTest --tests "*PruebasClave"`.
- Mostrar el APK firmado: `apk/TeqRuta-release.apk`, firmado con `keystore/teqruta-release.jks`.

- La tecnología del servidor es libre (se usa Flask + SQLite en vez de Spring Boot).
- Bastan **5 pruebas unitarias importantes** que se puedan explicar: ver
  [`PRUEBAS_CLAVE.md`](PRUEBAS_CLAVE.md).
- Trello no se evalúa en esta entrega.

El caso completo está en [`Caso_DSY1105_TeqRuta .pdf`](Caso_DSY1105_TeqRuta%20.pdf) y los
requisitos funcionales en [`TeqRuta_requisitos.md`](TeqRuta_requisitos.md).
[`TeqRuta_notas.md`](TeqRuta_notas.md) es el plan de la EP2 y quedó como registro histórico.

## 2. Qué está hecho

- **App Android** (Kotlin, Jetpack Compose, MVVM) con los cuatro perfiles completos: técnico,
  jefe de servicio, gerencia y administrador. Detalle en el
  [README](../README.md#funcionalidades-implementadas).
- **Cuenta:** login, crear cuenta (pendiente de aprobación), recuperar contraseña con código y mi
  perfil.
- **Dos almacenamientos sincronizados:** Room en el teléfono (lo que usan las pantallas, funciona sin
  conexión) y SQLite en el servidor (la versión oficial). `data/sync/Sincronizador.kt` los mantiene
  iguales.
- **API REST** en [`server/`](../server/README.md) (Flask + SQLite) con token de sesión por usuario,
  permisos por rol y contraseñas con sal. Valida las reglas de negocio y recalcula los costos.
- **Herencia y polimorfismo:** `domain/perfil/Perfil.kt` (clase abstracta y una subclase por rol) y
  `FormularioCuentaViewModel` (base de los tres formularios de cuenta).
- **API externa:** precio de combustibles de la CNE con Retrofit, en la pantalla de tarifas.
- **Recursos nativos:** GPS y cámara.
- **APK firmado:** `apk/TeqRuta-release.apk` con la llave de `keystore/`.
- **Pruebas:** las 5 clave (`PruebasClave`), el resto de la app (`./gradlew testDebugUnitTest`) y la API (`server/test_app.py`, 14).

Requisitos EFT del caso (§7 de los requisitos):

| Requisito | Estado |
|---|---|
| RF-EFT-01 Sincronización automática sin conexión | Hecho: Room + `Sincronizador` |
| RF-EFT-02 Precio del combustible desde la API de la CNE | Hecho: referencia por combustible en la pantalla de tarifas |
| RF-EFT-03 Distancias oficiales con OpenRouteService | Pendiente (opcional) |
| RF-EFT-04 Cálculo oficial de costos en el servidor | Hecho |
| RF-EFT-05 Exportar el reporte de costos (CSV/PDF) | Pendiente (opcional) |

## 3. Decisiones y por qué

- **Offline-first:** las pantallas solo hablan con Room (`DatosLocales`); cada escritura queda
  marcada como pendiente y el sincronizador la envía. El técnico trabaja en terreno y puede quedarse
  sin señal; no debe perder un traslado por eso.
- **El servidor manda, salvo sobre lo no enviado** (`ReglasSincronizacion`): lo que baja del
  servidor reemplaza la copia local, excepto una jornada con cambios pendientes. Una jornada que
  cambió mientras se enviaba queda pendiente y se reenvía.
- **Ids locales y uuid global:** en el teléfono cada jornada y traslado tiene su id de Room; entre
  teléfono y servidor se reconocen por el uuid que genera la app. Así se puede crear una jornada sin
  conexión. El catálogo usa los ids del servidor (es solo una copia).
- **Necesitan conexión** el login, las operaciones de cuenta y los mantenedores: las contraseñas y
  el catálogo son del servidor. La sesión queda guardada, así que la app abre sin red.
- **Token de sesión de 30 días** (no JWT): un token aleatorio guardado en la tabla `sesiones`. Es
  largo para que un técnico pueda trabajar varios días sin conexión y aún enviar lo pendiente.
- **El jefe solo cambia estado y comentario:** aunque la app envíe la jornada completa, el servidor
  ignora el resto, así un jefe no puede alterar los km del técnico.
- **Cuentas nuevas pendientes de aprobación:** cualquiera podría registrarse; el administrador le
  asigna un jefe y la activa. Mientras tanto el login responde "pendiente de aprobación".
- **Correo de recuperación simulado:** no hay servidor de correo; el código se imprime en la consola
  del servidor. Se guarda solo su hash, vence en 15 minutos y admite 5 intentos.
- **El servidor recalcula los costos** con su catálogo: el costo que vale es el del servidor. La app
  calcula una vez para pedir el motivo de una desviación y mostrar el resultado sin conexión.
- **Una tarifa por combustible:** cada vehículo indica qué combustible usa; la CNE se consulta desde
  la app (la pauta pide que la API externa no pase por los microservicios propios) y solo como
  referencia: la tarifa la confirma el administrador.
- **Fotos reducidas a 1280 px (~200 KB):** quedan en el teléfono hasta sincronizar y luego se borran.

## 4. Próximos pasos

- Probar en un teléfono real el flujo completo sin conexión: modo avión → iniciar jornada y
  registrar traslados con fotos → quitar el modo avión → ver que el contador de pendientes baja y
  el jefe recibe la jornada.
- Filtros del jefe por técnico y rango de fechas (RF-JEF-06).
- Explicar y volver a pedir los permisos de cámara y ubicación si se rechazan (RF-TEC-15).
- Opcionales del caso: RF-EFT-03 y RF-EFT-05.

## 5. Cómo retomar en otro computador

1. Clonar el repositorio y levantar el servidor: `cd server && ./run.sh` (necesita Python 3; la
   primera vez crea `.venv` e instala Flask).
2. Abrir el proyecto en Android Studio y ejecutar en un emulador: la app ya apunta a
   `http://10.0.2.2:5000`.
3. Para un teléfono: `ngrok config add-authtoken <token>` una vez, `./run.sh --ngrok`, y poner la URL
   en `API_URL` de `app/src/main/java/com/teqmed/teqruta/data/remote/ApiConfig.kt`. **No subir ese
   cambio**: la URL es personal y el repositorio debe quedar con `10.0.2.2`.
4. Usuarios de prueba en el [README](../README.md#usuarios-de-prueba).

## 6. Forma de trabajo

- Una rama por tema (`feat/...`, `docs/...`) y un PR **siempre hacia `main`**. Si un PR depende de
  otro, mergear el primero y cambiar la base del segundo a `main` antes de mergearlo (el PR #19 se
  mergeó por error en la rama de #18 y hubo que reenviar sus commits en el #20).
- Commits en español con [Conventional Commits](https://www.conventionalcommits.org/es/):
  `feat(server): ...`, `fix(app): ...`, `test(server): ...`, `docs: ...`.
- Antes de cada PR: `./gradlew assembleDebug testDebugUnitTest` y las pruebas del servidor.
