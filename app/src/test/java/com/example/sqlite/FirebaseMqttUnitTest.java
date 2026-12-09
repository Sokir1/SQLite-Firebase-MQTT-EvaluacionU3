package com.example.sqlite;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Pruebas unitarias para la integración de Unidad III (Firebase Realtime Database y MQTT).
 */
public class FirebaseMqttUnitTest {

    @Test
    public void normalizarClave_reemplazaCaracteresInvalidosFirebase() {
        assertEquals("Frutos_Secos_A_B_C_D_E",
                FirebaseManager.normalizarClave("Frutos.Secos#A$B[C]D/E"));
        assertEquals("sin_clave", FirebaseManager.normalizarClave("   "));
    }

    @Test
    public void crearMapaCategoria_incluyeCamposEsperados() {
        Map<String, Object> mapa = FirebaseManager.crearMapaCategoria("Semillas", "Chía y linaza", true);
        assertEquals("Semillas", mapa.get("nombre"));
        assertEquals("Chía y linaza", mapa.get("descripcion"));
        assertEquals(true, mapa.get("activa"));
        assertTrue(mapa.containsKey("actualizadoEn"));
    }

    @Test
    public void crearMapaProducto_marcaStockBajoCorrectamente() {
        Producto p = new Producto();
        p.idProducto = 7;
        p.sku = "ALM-001";
        p.nombre = "Almendras";
        p.categoria = "Frutos Secos";
        p.stock = 4.0;
        p.stockMinimo = 5.0;
        p.precioKg = 9500;
        p.activo = true;

        Map<String, Object> mapa = FirebaseManager.crearMapaProducto(p);
        assertEquals("ALM-001", mapa.get("sku"));
        assertEquals(true, mapa.get("stockBajo"));

        p.stock = 10.0;
        Map<String, Object> mapaNormal = FirebaseManager.crearMapaProducto(p);
        assertEquals(false, mapaNormal.get("stockBajo"));
    }

    @Test
    public void crearMapaMovimiento_detectaStockCritico() {
        Producto p = new Producto();
        p.idProducto = 3;
        p.sku = "NUE-002";
        p.nombre = "Nueces";
        p.stock = 3.0;
        p.stockMinimo = 5.0;

        Map<String, Object> mov = FirebaseManager.crearMapaMovimiento(
                p, "SALIDA", 2.0, "Venta mostrador", "admin", "—");
        assertEquals("SALIDA", mov.get("tipo"));
        assertEquals(2.0, mov.get("cantidadKg"));
        assertEquals(true, mov.get("stockCritico"));
        assertFalse(String.valueOf(mov.get("fecha")).isEmpty());
    }

    @Test
    public void construirMensajeAlertaStock_contieneDatosClavesParaSuscriptor() {
        Producto p = new Producto();
        p.sku = "PAS-010";
        p.nombre = "Pasas Rubias";
        p.stock = 2.5;
        p.stockMinimo = 5.0;

        String alerta = MqttManager.construirMensajeAlertaStock(p, "SALIDA", 3.0, "Venta #42");
        assertTrue(alerta.contains("[ALERTA STOCK CRITICO]"));
        assertTrue(alerta.contains("Pasas Rubias"));
        assertTrue(alerta.contains("PAS-010"));
        assertTrue(alerta.contains("2,5 kg"));
        assertTrue(alerta.contains("5 kg"));
        assertTrue(alerta.contains("Venta #42"));
    }
}
