package com.example.sqlite;

import org.junit.Test;

import static org.junit.Assert.*;

public class ProductoUnitTest {

    @Test
    public void stockBajoDetectaLimiteExactoYPorDebajo() {
        Producto p = new Producto();
        p.stockMinimo = 5.0;

        p.stock = 4.999;
        assertTrue(p.stockBajo());

        p.stock = 5.0; // en el límite también cuenta como stock bajo (<=)
        assertTrue(p.stockBajo());

        p.stock = 5.001;
        assertFalse(p.stockBajo());
    }

    @Test
    public void formatoKgMuestraEnterosSinDecimalesYDecimalesConComa() {
        assertEquals("0", Producto.formatoKg(0.0));
        assertEquals("10", Producto.formatoKg(10.0));
        assertEquals("18,5", Producto.formatoKg(18.5));
        assertEquals("2,125", Producto.formatoKg(2.125));
        assertEquals("0,25", Producto.formatoKg(0.250));
    }

    @Test
    public void formatoPrecioUsaMonedaChilenaSinDecimales() {
        assertEquals("$0", Producto.formatoPrecio(0));
        assertEquals("$5.200", Producto.formatoPrecio(5200));
        assertEquals("$14.500", Producto.formatoPrecio(14500));
        assertEquals("$1.250.000", Producto.formatoPrecio(1250000));
    }
}