# TeqRuta — Estado actual y próximos pasos

Documento para retomar el proyecto sin contexto previo. Resume hacia dónde va el proyecto, qué
está hecho, por qué se tomaron las decisiones importantes y qué sigue.

Última actualización: 02-12-2026.

## 1. Objetivo actual

Entrega de la **Evaluación Final Transversal (EFT)** de DSY1105. Lo que pidió el docente para esta
entrega:

- Una **API REST** propia, y que la app **lea y escriba solo a través de ella**. La base local Room
  se deja de lado por ahora. La tecnología del servidor es libre (se usa Flask + SQLite).
- **Pruebas unitarias** (pidió alrededor de cinco).

Ambas cosas están cumplidas (ver §2). El trabajo que queda es mejorar lo que ya existe (§4).

El caso completo está en [`Caso_DSY1105_TeqRuta .pdf`](Caso_DSY1105_TeqRuta%20.pdf) y los
requisitos funcionales en [`TeqRuta_requisitos.md`](TeqRuta_requisitos.md).
[`TeqRuta_notas.md`](TeqRuta_notas.md) es el plan de la EP2 y quedó como registro histórico: varias
de sus decisiones (todo en Room, sin HTTP, Spring Boot) ya no aplican.

## 2. Qué está hecho

- **App Android** (Kotlin, Jetpack Compose, MVVM) con los cuatro perfiles completos: técnico,
  jefe de servicio, gerencia y administrador. El detalle de funcionalidades está en el
  [README](../README.md#funcionalidades-implementadas).
- **API REST** en [`server/`](../server/README.md) (Flask + SQLite): login, catálogo, mantenedores,
  jornadas con sus traslados y fotos del odómetro. Valida las reglas de negocio y recalcula los
  costos (RF-EFT-04).
- **La app usa solo la API**: todos los repositorios pasan por `data/remote/DatosRemotos.kt`. Las
  fotos se reducen, se suben al servidor y se borran del teléfono.
- **Pruebas:** 41 pruebas unitarias de la app (reglas de negocio en `domain/`) y 6 de la API
  (`server/test_app.py`). Cómo ejecutarlas: [README](../README.md#pruebas).

Requisitos EFT del caso (§7 de los requisitos):

| Requisito | Estado |
|---|---|
| RF-EFT-01 Sincronización automática sin conexión | Ya no aplica: por indicación del docente la app trabaja solo con la API |
| RF-EFT-02 Precio del combustible desde la API de la CNE | Hecho: referencia por combustible en la pantalla de tarifas |
| RF-EFT-03 Distancias oficiales con OpenRouteService | Pendiente (opcional) |
| RF-EFT-04 Cálculo oficial de costos en el servidor | Hecho |
| RF-EFT-05 Exportar el reporte de costos (CSV/PDF) | Pendiente (opcional) |

## 3. Decisiones y por qué

- **Room queda en el proyecto sin usarse** (`data/local/`): el docente pidió dejarlo de lado "por
  ahora". Se conservan las entidades (también sirven como modelos de la API), los DAOs y la base por
  si después se vuelve a pedir trabajo sin conexión. La sincronización anterior se eliminó; está en
  el historial de git (PR #18).
- **El servidor recalcula los costos** con su propio catálogo: el costo que vale es el del servidor,
  centralizado y auditable. La app calcula una vez solo para saber si debe pedir el motivo de una
  desviación antes de enviar.
- **Cada cambio envía la jornada completa** (`PUT /api/jornadas/<uuid>`): una sola ruta para crear y
  actualizar, idempotente. El uuid lo genera la app; los ids los asigna el servidor y los traslados
  conservan su id entre escrituras.
- **Las pantallas no conocen la API**: los ViewModels solo hablan con repositorios, por eso el cambio
  de Room a la API no tocó la interfaz.
- **ngrok** para usar la app desde un teléfono real sin publicar el servidor. Desde el emulador no
  hace falta (`10.0.2.2` es el computador).
- **Una tarifa por combustible:** cada vehículo indica qué combustible usa (la Hilux y la NP300
  diésel, el Swift bencina 93) y sus traslados se costean con la tarifa de ese combustible. Así el
  precio de referencia de la CNE, que viene por combustible, alimenta de verdad el cálculo de costos.
  La CNE se consulta desde la app (la pauta pide que la API externa no pase por los microservicios
  propios) y solo como referencia: la tarifa la confirma el administrador.
- **Fotos reducidas a 1280 px (~200 KB)**: legibles y livianas; con el plan gratis de ngrok (1 GB al
  mes) alcanza de sobra.

## 4. Próximos pasos (en orden de prioridad)

### 4.1 Asegurar los endpoints

Hoy la única protección es una clave compartida (`X-API-Key`) que va dentro del APK. Con ella
cualquiera puede leer las jornadas de otro usuario (cambiando `usuarioId`), modificar cualquier
jornada o usar los endpoints de administración. Plan acordado:

1. **Token de sesión por usuario.** `POST /login` devuelve un token aleatorio
   (`secrets.token_urlsafe`) guardado en una tabla `sesiones` con el usuario y una expiración
   (~12 h). La app lo envía en cada llamada como `Authorization: Bearer <token>` y el servidor
   obtiene el usuario desde el token en vez de confiar en `usuarioId`. Si expira, la app vuelve al
   login.
2. **Permisos por rol en el servidor:** solo ADMIN usa los mantenedores; el técnico solo crea y
   modifica sus propias jornadas y no puede validarlas; el jefe solo valida o rechaza jornadas
   Cerradas de su equipo; gerencia solo lee.
3. **Contraseñas con sal:** `werkzeug.security.generate_password_hash` en vez de SHA-256 simple. La
   app envía la contraseña al crear o editar un usuario y el servidor genera el hash.
4. Agregar pruebas de la API para cada regla (sin token, token de otro usuario, rol sin permiso).

Fuera de alcance por ahora: JWT, OAuth, certificate pinning.

### 4.2 Probar en un teléfono real

El flujo cámara → reducción → subida → el jefe ve la foto en el detalle no se ha probado en un
dispositivo (el código de reducción solo corre en Android).

### 4.3 Pendientes de la app

- Filtros del jefe por técnico y rango de fechas (RF-JEF-06).
- Explicar y volver a pedir los permisos de cámara y ubicación si se rechazan (RF-TEC-15).
- Opcionales del caso: RF-EFT-02, RF-EFT-03 y RF-EFT-05 (§2).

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
