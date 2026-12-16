"""Pruebas de la API. Usan una base de datos temporal con los datos de ejemplo.

Uso:  .venv/bin/python -m unittest -v test_app
"""
import contextlib
import io
import os
import re
import tempfile
import unittest
import uuid

TEMPORAL = tempfile.mkdtemp()
os.environ["TEQRUTA_DB"] = os.path.join(TEMPORAL, "test.db")
os.environ["TEQRUTA_FOTOS"] = os.path.join(TEMPORAL, "fotos")

import app as api  # noqa: E402  (la ruta de la base se fija antes de importar)

CLAVE = {"X-API-Key": api.API_KEY}


class ApiTest(unittest.TestCase):

    def setUp(self):
        api.init_db(reset=True)
        self.cliente = api.app.test_client()
        self.sesion = self.iniciar_sesion("tecnico@teqmed.cl", "tecnico123")
        catalogo = self.cliente.get("/api/catalogos", headers=self.sesion).get_json()
        self.tecnico = next(u for u in catalogo["usuarios"] if u["email"] == "tecnico@teqmed.cl")
        self.vehiculo = catalogo["vehiculos"][0]
        sede = next(d for d in catalogo["destinos"] if d["tipo"] == "SEDE")
        self.tramo = next(t for t in catalogo["tramos"] if t["origenId"] == sede["id"])

    def iniciar_sesion(self, email, password):
        """Encabezados de una sesión abierta con ese usuario."""
        r = self.cliente.post("/api/login", json={"email": email, "password": password}, headers=CLAVE)
        return CLAVE | {"Authorization": f"Bearer {r.get_json()['token']}"}

    def jornada(self, traslados=(), vehiculo=None, tecnico=None):
        return {
            "uuid": str(uuid.uuid4()), "tecnicoId": (tecnico or self.tecnico)["id"],
            "vehiculoId": (vehiculo or self.vehiculo)["id"], "inicio": 1_000, "kmInicial": 1_000,
            "estado": "ABIERTA", "traslados": list(traslados),
        }

    def traslado(self, km_recorridos, motivo=None):
        return {
            "uuid": str(uuid.uuid4()), "orden": 1, "origenId": self.tramo["origenId"],
            "destinoId": self.tramo["destinoId"], "horaSalida": api.ahora_ms(), "horaLlegada": api.ahora_ms(),
            "kmInicio": 1_000, "kmFin": 1_000 + km_recorridos, "motivoTipo": motivo,
        }

    def subir(self, jornada, sesion=None):
        return self.cliente.put(f"/api/jornadas/{jornada['uuid']}", json=jornada, headers=sesion or self.sesion)

    def test_login_correcto_devuelve_el_usuario_y_un_token(self):
        r = self.cliente.post("/api/login", json={"email": "tecnico@teqmed.cl", "password": "tecnico123"},
                              headers=CLAVE)
        self.assertEqual(r.status_code, 200)
        self.assertEqual(r.get_json()["usuario"]["rol"], "TECNICO")
        self.assertTrue(r.get_json()["token"])

    def test_login_con_clave_incorrecta_es_rechazado(self):
        r = self.cliente.post("/api/login", json={"email": "tecnico@teqmed.cl", "password": "otra"},
                              headers=CLAVE)
        self.assertEqual(r.status_code, 401)

    def test_sin_clave_de_api_o_sin_sesion_no_se_puede_leer(self):
        self.assertEqual(self.cliente.get("/api/catalogos").status_code, 401)
        self.assertEqual(self.cliente.get("/api/catalogos", headers=CLAVE).status_code, 401)

    def test_cada_rol_solo_hace_lo_suyo(self):
        # Un técnico no administra el catálogo ni registra jornadas de otro técnico
        self.assertEqual(self.cliente.post("/api/tarifas", json={}, headers=self.sesion).status_code, 403)
        catalogo = self.cliente.get("/api/catalogos", headers=self.sesion).get_json()
        otro_tecnico = next(u for u in catalogo["usuarios"] if u["email"] == "tecnico2@teqmed.cl")
        self.assertEqual(self.subir(self.jornada(tecnico=otro_tecnico)).status_code, 403)
        # Gerencia solo lee
        gerencia = self.iniciar_sesion("gerencia@teqmed.cl", "gerencia123")
        self.assertEqual(self.subir(self.jornada(), sesion=gerencia).status_code, 403)

    def test_el_jefe_valida_sin_poder_cambiar_lo_que_registro_el_tecnico(self):
        jornada = self.jornada([self.traslado(int(self.tramo["kmOficial"]) + 30, motivo="RUTA_ALTERNATIVA")])
        jornada |= {"estado": "CERRADA", "fin": api.ahora_ms(), "kmFinal": 1_100}
        self.assertEqual(self.subir(jornada).status_code, 200)
        # El técnico no puede validarse a sí mismo
        self.assertEqual(self.subir(jornada | {"estado": "VALIDADA"}).status_code, 403)

        jefe = self.iniciar_sesion("jefe@teqmed.cl", "jefe123")
        revisada = self.subir(jornada | {"estado": "VALIDADA", "kmFinal": 9_999}, sesion=jefe).get_json()
        self.assertEqual(revisada["estado"], "VALIDADA")
        self.assertEqual(revisada["kmFinal"], 1_100)

    def test_las_contrasenas_se_guardan_con_sal(self):
        with api.app.app_context():
            guardados = [r["passwordHash"] for r in api.db().execute(
                "SELECT passwordHash FROM usuarios WHERE email IN ('tecnico@teqmed.cl', 'tecnico2@teqmed.cl')")]
        # Misma contraseña ("tecnico123"), hashes distintos, y ninguno es el SHA-256 simple
        self.assertNotEqual(guardados[0], guardados[1])
        self.assertTrue(all(":" in h for h in guardados))

    def test_una_cuenta_registrada_espera_la_aprobacion_del_administrador(self):
        datos = {"nombre": "Nueva Técnica", "email": "nueva@teqmed.cl", "password": "secreta1"}
        self.assertEqual(self.cliente.post("/api/registro", json=datos, headers=CLAVE).status_code, 201)
        self.assertEqual(self.cliente.post("/api/registro", json=datos, headers=CLAVE).status_code, 409)
        login = {"email": "nueva@teqmed.cl", "password": "secreta1"}
        self.assertEqual(self.cliente.post("/api/login", json=login, headers=CLAVE).status_code, 403)

        admin = self.iniciar_sesion("admin@teqmed.cl", "admin123")
        usuarios = self.cliente.get("/api/catalogos", headers=admin).get_json()["usuarios"]
        nueva = next(u for u in usuarios if u["email"] == "nueva@teqmed.cl")
        jefe = next(u for u in usuarios if u["rol"] == "JEFE")
        aprobada = nueva | {"jefeId": jefe["id"], "activo": True, "password": ""}
        self.assertEqual(self.cliente.post("/api/usuarios", json=aprobada, headers=admin).status_code, 200)
        self.assertEqual(self.cliente.post("/api/login", json=login, headers=CLAVE).status_code, 200)

    def test_recuperar_la_contrasena_con_el_codigo_enviado(self):
        consola = io.StringIO()
        with contextlib.redirect_stdout(consola):
            self.cliente.post("/api/recuperar", json={"email": "tecnico@teqmed.cl"}, headers=CLAVE)
        codigo = re.search(r"es (\d{6})", consola.getvalue()).group(1)
        cambio = {"email": "tecnico@teqmed.cl", "codigo": "000000" if codigo != "000000" else "111111",
                  "password": "nueva123"}
        # Un código equivocado no sirve; el correcto cambia la contraseña y cierra las sesiones abiertas
        self.assertEqual(self.cliente.post("/api/recuperar/confirmar", json=cambio, headers=CLAVE).status_code, 400)
        cambio["codigo"] = codigo
        self.assertEqual(self.cliente.post("/api/recuperar/confirmar", json=cambio, headers=CLAVE).status_code, 200)
        self.assertEqual(self.cliente.get("/api/catalogos", headers=self.sesion).status_code, 401)
        self.iniciar_sesion("tecnico@teqmed.cl", "nueva123")

    def test_modificar_el_perfil_exige_la_contrasena_actual(self):
        cambio = {"nombre": "Diego R.", "email": "diego@teqmed.cl", "passwordActual": "otra"}
        self.assertEqual(self.cliente.put("/api/perfil", json=cambio, headers=self.sesion).status_code, 403)
        cambio["passwordActual"] = "tecnico123"
        r = self.cliente.put("/api/perfil", json=cambio, headers=self.sesion)
        self.assertEqual(r.get_json()["email"], "diego@teqmed.cl")

    def test_las_listas_desplegables_vienen_de_la_api(self):
        opciones = self.cliente.get("/api/catalogos", headers=self.sesion).get_json()["opciones"]
        combustibles = [o["codigo"] for o in opciones if o["grupo"] == "COMBUSTIBLE"]
        self.assertEqual(combustibles, ["BENCINA_93", "BENCINA_95", "BENCINA_97", "DIESEL"])
        self.assertEqual({o["grupo"] for o in opciones},
                         {"ROL", "TIPO_DESTINO", "TIPO_VEHICULO", "COMBUSTIBLE", "MOTIVO_DESVIO"})

    def test_un_vehiculo_no_puede_estar_en_dos_jornadas_abiertas(self):
        self.assertEqual(self.subir(self.jornada()).status_code, 200)
        catalogo = self.cliente.get("/api/catalogos", headers=self.sesion).get_json()
        otro_tecnico = next(u for u in catalogo["usuarios"] if u["email"] == "tecnico2@teqmed.cl")
        otra_sesion = self.iniciar_sesion("tecnico2@teqmed.cl", "tecnico123")
        self.assertEqual(self.subir(self.jornada(tecnico=otro_tecnico), sesion=otra_sesion).status_code, 409)

    def test_el_servidor_calcula_el_costo_y_exige_motivo_si_hay_desviacion(self):
        km_desviados = int(self.tramo["kmOficial"] * 1.5) + 3
        sin_motivo = self.subir(self.jornada([self.traslado(km_desviados)]))
        self.assertEqual(sin_motivo.status_code, 400)

        con_motivo = self.subir(self.jornada([self.traslado(km_desviados, motivo="RUTA_ALTERNATIVA")]))
        traslado = con_motivo.get_json()["traslados"][0]
        self.assertEqual(traslado["marca"], "DESVIACION")
        self.assertGreater(traslado["costo"], 0)

    def test_el_costo_usa_la_tarifa_del_combustible_del_vehiculo(self):
        catalogo = self.cliente.get("/api/catalogos", headers=self.sesion).get_json()
        diesel = next(t for t in catalogo["tarifas"] if t["combustible"] == self.vehiculo["combustible"])
        respuesta = self.subir(self.jornada([self.traslado(int(self.tramo["kmOficial"]))]))
        self.assertEqual(respuesta.get_json()["traslados"][0]["precioLitroUsado"], diesel["precioLitro"])

    def test_una_foto_subida_se_puede_descargar_y_otro_archivo_es_rechazado(self):
        jpeg = b"\xff\xd8\xff\xe0" + b"0" * 100
        nombre = self.cliente.post("/api/fotos", data=jpeg, headers=self.sesion).get_json()["nombre"]
        self.assertEqual(self.cliente.get(f"/api/fotos/{nombre}", headers=self.sesion).data, jpeg)
        self.assertEqual(self.cliente.post("/api/fotos", data=b"no es una foto", headers=self.sesion).status_code, 400)


if __name__ == "__main__":
    unittest.main()
