package com.example.sqlite;

import android.content.Context;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Carga datos aislados y registra el tiempo de respuesta del filtro del inventario. */
@RunWith(AndroidJUnit4.class)
public class RendimientoInventarioTest {

    private static final String TAG = "RendimientoInventario";
    private static final int PRODUCTOS = 200;
    private static final int REPETICIONES = 10;
    private static final double LIMITE_PROMEDIO_MS = 2000.0;

    private Context context;
    private DBHelper db;
    private String nombreDb;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        nombreDb = "test_rendimiento_" + System.nanoTime() + ".db";
        db = new DBHelper(context, nombreDb);
    }

    @After
    public void tearDown() {
        db.close();
        context.deleteDatabase(nombreDb);
    }

    @Test
    public void busquedaFiltradaRespondeConCargaDeDoscientosProductos() {
        for (int i = 0; i < PRODUCTOS; i++) {
            Producto producto = new Producto();
            producto.sku = String.format(Locale.ROOT, "PERF-%04d", i);
            producto.nombre = "Carga " + producto.sku;
            producto.descripcion = "Producto generado para la prueba de rendimiento";
            producto.categoria = "Semillas";
            producto.stock = 4.5;
            producto.stockMinimo = 1.0;
            producto.precioKg = 1200;
            db.insertarProducto(producto);
        }

        // Calienta la consulta antes de medir para reducir el efecto de la primera lectura.
        assertEquals(100, db.listarProductos("PERF-01").size());
        long inicio = System.nanoTime();
        for (int i = 0; i < REPETICIONES; i++) {
            assertEquals(100, db.listarProductos("PERF-01").size());
        }
        double promedioMs = (System.nanoTime() - inicio) / 1_000_000.0 / REPETICIONES;

        Log.i(TAG, String.format(Locale.ROOT,
                "Carga: %d productos; consultas: %d; promedio de búsqueda: %.2f ms",
                PRODUCTOS, REPETICIONES, promedioMs));
        assertTrue("La búsqueda promedió " + promedioMs + " ms; el límite es "
                + LIMITE_PROMEDIO_MS + " ms", promedioMs < LIMITE_PROMEDIO_MS);
    }
}
