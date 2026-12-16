package com.teqmed.teqruta

import com.teqmed.teqruta.data.sync.ReglasSincronizacionTest
import com.teqmed.teqruta.domain.calculo.CalculadoraCostoTest
import com.teqmed.teqruta.domain.calculo.PoliticaValidacionTest
import com.teqmed.teqruta.domain.perfil.PerfilTest
import com.teqmed.teqruta.domain.validation.ValidacionCuentaTest
import org.junit.runner.RunWith
import org.junit.runners.Suite

/**
 * Las 5 pruebas clave del proyecto (ver docs/PRUEBAS_CLAVE.md). Se ejecutan solas con:
 *
 *     ./gradlew testDebugUnitTest --tests "*PruebasClave"
 */
@RunWith(Suite::class)
@Suite.SuiteClasses(
    CalculadoraCostoTest::class,
    PoliticaValidacionTest::class,
    ReglasSincronizacionTest::class,
    PerfilTest::class,
    ValidacionCuentaTest::class
)
class PruebasClave
