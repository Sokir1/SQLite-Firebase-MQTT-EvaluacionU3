package com.example.sqlite;

import org.junit.Test;

import static org.junit.Assert.*;

public class ProveedorUnitTest {

    @Test
    public void normalizarRutQuitaPuntosEspaciosYNormalizaDv() {
        assertEquals("12345678-K", Proveedor.normalizarRut("12.345.678-k"));
        assertEquals("12345678-5", Proveedor.normalizarRut("123456785"));
        assertEquals("12345678-K", Proveedor.normalizarRut(" 12.345.678 - k "));
    }

    @Test
    public void normalizarRutRechazaFormatosInvalidos() {
        assertNull(Proveedor.normalizarRut(null));
        assertNull(Proveedor.normalizarRut(""));
        assertNull(Proveedor.normalizarRut("123-4"));
        assertNull(Proveedor.normalizarRut("12.345.678-XX"));
    }

    @Test
    public void telefonoValidoAceptaFormatosChilenosYRechazaDatosIncompletos() {
        assertTrue(Proveedor.telefonoValido("+56 9 1234 5678"));
        assertTrue(Proveedor.telefonoValido("2-2555-1234"));
        assertFalse(Proveedor.telefonoValido(null));
        assertFalse(Proveedor.telefonoValido("1234567"));
        assertFalse(Proveedor.telefonoValido("llamar al proveedor"));
    }
}
