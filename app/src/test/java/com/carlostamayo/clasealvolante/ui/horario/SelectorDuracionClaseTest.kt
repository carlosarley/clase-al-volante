package com.carlostamayo.clasealvolante.ui.horario

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SelectorDuracionClaseTest {

    @Test
    fun acepta_minutos_dentro_del_rango() {
        assertEquals(30, validarDuracion("30"))
        assertEquals(75, validarDuracion(" 75 "))
        assertEquals(120, validarDuracion("120"))
    }

    @Test
    fun rechaza_vacio_texto_y_fuera_de_rango() {
        assertNull(validarDuracion(""))
        assertNull(validarDuracion("abc"))
        assertNull(validarDuracion("29"))
        assertNull(validarDuracion("121"))
    }

    @Test
    fun las_etiquetas_se_leen_en_horas_cuando_pasan_de_60() {
        assertEquals("30 min", etiquetaDuracion(30))
        assertEquals("1 h", etiquetaDuracion(60))
        assertEquals("1 h 30", etiquetaDuracion(90))
    }
}
