package com.example.sqlite;

import org.junit.Test;

import static org.junit.Assert.*;

public class DBHelperUnitTest {

    // ---- Conversión de kilogramos a gramos (DBHelper.gramos) ----

    @Test
    public void gramosConvierteValoresValidosYLimites() {
        assertEquals(0L, DBHelper.gramos(0.0));
        assertEquals(1L, DBHelper.gramos(0.001));
        assertEquals(1500L, DBHelper.gramos(1.5));
        assertEquals(2125L, DBHelper.gramos(2.125));
        assertEquals(1_000_000_000_000L, DBHelper.gramos(1_000_000_000.0));
    }

    @Test(expected = IllegalArgumentException.class)
    public void gramosRechazaNegativos() {
        DBHelper.gramos(-0.001);
    }

    @Test(expected = IllegalArgumentException.class)
    public void gramosRechazaMasDeTresDecimales() {
        DBHelper.gramos(1.2345);
    }

    @Test(expected = IllegalArgumentException.class)
    public void gramosRechazaNaN() {
        DBHelper.gramos(Double.NaN);
    }

    @Test(expected = IllegalArgumentException.class)
    public void gramosRechazaInfinito() {
        DBHelper.gramos(Double.POSITIVE_INFINITY);
    }

    @Test(expected = IllegalArgumentException.class)
    public void gramosRechazaExcesoDeRango() {
        DBHelper.gramos(1_000_000_000.001);
    }

    // ---- Hash SHA-256 de credenciales (DBHelper.hash) ----

    @Test
    public void hashEsDeterministaYFormatoSha256Hex() {
        String h1 = DBHelper.hash("admin", "admin123");
        String h2 = DBHelper.hash("admin", "admin123");

        assertEquals(h1, h2);
        assertEquals(64, h1.length());
        assertTrue(h1.matches("[0-9a-f]{64}"));
        assertFalse(h1.contains("admin123"));
    }

    @Test
    public void hashNormalizaMayusculasYEspaciosDelUsuario() {
        String base = DBHelper.hash("admin", "claveSegura");
        assertEquals(base, DBHelper.hash("ADMIN", "claveSegura"));
        assertEquals(base, DBHelper.hash("  AdMiN  ", "claveSegura"));
    }

    @Test
    public void hashDistingueContrasenasYUsuarios() {
        String hAdmin = DBHelper.hash("admin", "1234");
        String hAdminOtraClave = DBHelper.hash("admin", "1235");
        String hBodeguero = DBHelper.hash("bodeguero", "1234");

        assertNotEquals(hAdmin, hAdminOtraClave);
        assertNotEquals(hAdmin, hBodeguero);
    }
}