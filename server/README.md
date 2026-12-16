# Servidor TeqRuta (Flask + SQLite)

API REST con la base de datos de TeqRuta: el catálogo (usuarios, vehículos, destinos, tramos,
tarifas) y las jornadas de todos los técnicos. **La app lee y escribe todos sus datos a través de
esta API**, así que el servidor tiene que estar corriendo para usarla.

## Levantarlo

```bash
cd server
./run.sh             # API en http://localhost:5000
./run.sh --ngrok     # además abre un túnel ngrok y muestra la URL pública
./run.sh --reset     # borra teqruta.db y la recrea con los datos de ejemplo
```

En **Windows**: `run.bat` (doble clic o desde una terminal en la carpeta `server`); `run.bat --reset`
recrea la base. Para usar ngrok en Windows, ejecutar `ngrok http 5000` en otra terminal.

La primera vez crea un entorno virtual (`.venv`), instala Flask y crea `teqruta.db` con datos de
ejemplo (usuarios, vehículos, destinos, tramos, tarifa y 6 jornadas en distintos estados).
Para `--ngrok` necesitas ngrok instalado y tu token configurado una vez:
`ngrok config add-authtoken <token>`.

## Conectar la app

La dirección del servidor es **una** constante en
`app/src/main/java/com/teqmed/teqruta/data/remote/ApiConfig.kt`:

```kotlin
const val API_URL = "http://10.0.2.2:5000"   // valor por defecto
```

| Dónde corre la app | `API_URL` |
|---|---|
| Emulador con Flask local (por defecto) | `http://10.0.2.2:5000` |
| Emulador si `10.0.2.2` no responde | `http://localhost:5000` y ejecutar `adb reverse tcp:5000 tcp:5000` |
| Teléfono o emulador con ngrok | `https://xxxx.ngrok-free.app` (la URL que muestra `run.sh --ngrok`) |

Después de cambiarla hay que volver a compilar y ejecutar la app. La URL de ngrok gratis cambia
cada vez que lo reinicias.

`API_KEY` (misma constante, por defecto `teqruta-dev-key`) debe coincidir con la variable de entorno
`TEQRUTA_API_KEY` del servidor. La URL de ngrok es pública: la clave evita que cualquiera que la
conozca lea o escriba datos. Para cambiarla: `TEQRUTA_API_KEY=otra-clave ./run.sh`.

## Cómo la usa la app

- **Sesión y permisos:** `POST /login` devuelve un token aleatorio (dura 30 días, para que un
  técnico pueda trabajar varios días sin conexión) y la app lo envía en cada llamada como
  `Authorization: Bearer <token>`. El servidor sabe quién llama por el token, no por lo que diga la
  app: solo ADMIN usa los mantenedores; el técnico registra solo sus jornadas y no puede validarlas;
  el jefe solo cambia el estado y el comentario de jornadas Cerradas de su equipo; gerencia solo lee.
- **Contraseñas:** con sal (`generate_password_hash` de Werkzeug). La app envía la contraseña y el
  servidor genera el hash; el hash nunca sale del servidor.
- **Cuentas:** `POST /registro` crea un técnico inactivo y sin jefe; el administrador lo aprueba
  asignándole un jefe y activándolo. `POST /recuperar` genera un código de 6 dígitos (15 minutos,
  5 intentos); **no hay servidor de correo, así que el "correo" se imprime en la consola del
  servidor**. Responde igual exista o no el correo.
- **Lecturas:** la app sincroniza su base local con `GET /catalogos` y `GET /jornadas?desde=`, que
  devuelve solo lo cambiado desde la última vez. Cada usuario recibe solo las jornadas que puede
  ver: el técnico las suyas, el jefe las de su equipo y gerencia solo las validadas (RN-15, RN-12).
- **Fotos del odómetro:** la app las reduce, las sube a `POST /fotos` (quedan en la carpeta
  `server/fotos/`) y guarda en la jornada el nombre que devuelve el servidor.
- **Escrituras:** cada acción del técnico o del jefe envía la jornada completa con sus traslados
  (`PUT /jornadas/<uuid>`); los cambios del administrador van a su endpoint. El servidor valida,
  asigna los ids y responde con el resultado, que es lo que muestra la app.
- **Cálculo de costos:** el servidor recalcula cada traslado con su propio catálogo (tramo y tarifa
  del combustible que usa el vehículo, vigentes a la fecha de salida), así el costo queda
  centralizado y auditable (RF-EFT-04). Una jornada validada automáticamente que el servidor marque
  con alertas vuelve al jefe.
- **Bases existentes:** al iniciar, el servidor pone al día una base anterior sin perder datos:
  agrega la columna de combustible, las tablas de sesiones y códigos, y convierte cada contraseña
  antigua (SHA-256) al formato con sal la próxima vez que su usuario inicia sesión. Para partir de
  cero con los datos de ejemplo: `--reset`.
- **Reglas del servidor:** un técnico tiene a lo más una jornada abierta y un vehículo está en una
  sola (RN-06), una jornada Validada o Rechazada no se puede modificar (RN-10), rechazar exige
  comentario y un traslado con alerta exige motivo.
- **Sin conexión** la app sigue funcionando con su base local y envía lo pendiente al volver la
  red (`PUT /jornadas/<uuid>` es idempotente: reenviar la misma jornada no la duplica).

## Endpoints

Todos bajo `/api`, con el encabezado `X-API-Key` (salvo `health`). La columna *Sesión* indica si
además exigen `Authorization: Bearer <token>` y qué roles pueden usarlos.

| Método y ruta | Sesión | Uso |
|---|---|---|
| `GET /health` | — | Comprobar que el servidor responde |
| `POST /login` | — | Validar correo y contraseña; devuelve `{usuario, token}` (401 si no coinciden, 403 si está desactivado o pendiente) |
| `POST /logout` | cualquiera | Invalidar el token |
| `POST /registro` | — | Crear cuenta de técnico pendiente de aprobación |
| `POST /recuperar` | — | Generar y "enviar" el código de recuperación |
| `POST /recuperar/confirmar` | — | Cambiar la contraseña con el código; cierra las sesiones abiertas |
| `PUT /perfil` | cualquiera | Cambiar nombre, correo o contraseña (exige la contraseña actual) |
| `GET /catalogos` | cualquiera | Usuarios, vehículos, destinos, tramos, tarifas y las opciones de las listas desplegables (roles, tipos, combustibles y motivos) |
| `POST /destinos`, `/vehiculos`, `/usuarios` | ADMIN | Crear (sin `id`) o editar (con `id`) |
| `POST /tramos` | ADMIN | Crear un tramo o una nueva versión (cierra la anterior) |
| `POST /tarifas` | ADMIN | Registrar una nueva tarifa de un combustible (`BENCINA_93`, `BENCINA_95`, `BENCINA_97` o `DIESEL`) |
| `POST /fotos` | TECNICO | Subir una foto JPEG del odómetro (máx. 5 MB); devuelve su nombre |
| `GET /fotos/<nombre>` | cualquiera | Descargar una foto |
| `GET /vehiculos/<id>/ultimo-km` | TECNICO | Km final de la última jornada del vehículo |
| `GET /jornadas?desde=` | cualquiera | Jornadas visibles para el usuario de la sesión, modificadas después de `desde` |
| `PUT /jornadas/<uuid>` | TECNICO, JEFE | Crear o actualizar una jornada (técnico) o validarla/rechazarla (jefe). Idempotente |

Los nombres de tablas, columnas y campos JSON coinciden con las clases de
`app/src/main/java/com/teqmed/teqruta/data/local/entity`; el esquema está en `schema.sql`.

## Pruebas

```bash
.venv/bin/python -m unittest -v test_app
```

14 pruebas de la API sobre una base temporal: login y token, listas desplegables desde la API, clave de API y sesión obligatorias,
permisos por rol, el jefe no puede cambiar lo registrado por el técnico, contraseñas con sal,
registro y aprobación, recuperación con código, perfil, un vehículo en una sola jornada abierta,
cálculo de costo con motivo obligatorio y tarifa por combustible, y subida y descarga de fotos.

## Limitaciones conocidas

- Sin HTTPS propio (ngrok sí lo usa), sin límite de intentos de login y con el correo de
  recuperación simulado en la consola. Está pensado para una demostración, no para producción.
- Servidor de desarrollo de Flask (un solo proceso), suficiente para la demo.
