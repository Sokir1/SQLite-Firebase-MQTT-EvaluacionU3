package com.example.sqlite;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class BodegaIntegracionTest {

    private Context ctx;
    private DBHelper db;
    private String dbName;

    @Before
    public void setUp() {
        ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        dbName = "test_bodega_" + System.nanoTime() + ".db";
        db = new DBHelper(ctx, dbName);
    }

    @After
    public void tearDown() {
        db.close();
        ctx.deleteDatabase(dbName);
    }

    private Producto crearProducto(String sku, double stock, double stockMinimo) {
        Producto p = new Producto();
        p.sku = sku;
        p.nombre = "Producto " + sku;
        p.descripcion = "Prueba integración";
        p.categoria = "Frutos secos";
        p.stock = stock;
        p.stockMinimo = stockMinimo;
        p.precioKg = 5000;
        db.insertarProducto(p);
        return p;
    }

    private long obtenerIdRol(String nombreRol) {
        for (Rol r : db.listarRoles()) {
            if (nombreRol.equals(r.nombreRol)) return r.idRol;
        }
        fail("No se encontró el rol: " + nombreRol);
        return -1;
    }

    // ---- Autenticación, Roles y Usuarios (RF-01 / RF-27) ----

    @Test
    public void autenticacionValidaRechazaClaveErroneaYUsuarioDesactivado() {
        Usuario admin = db.autenticar("admin", "admin123");
        assertNotNull(admin);
        assertEquals("ADMIN", admin.nombreRol);
        assertTrue(db.usuarioActivo(admin.idUsuario));

        assertNull(db.autenticar("admin", "clave_mala"));
        assertNull(db.autenticar("inexistente", "admin123"));

        long rolBodeguero = obtenerIdRol("BODEGUERO");
        db.insertarUsuario("bodega1", "pass123", "Juan Pérez", rolBodeguero, true);
        Usuario u = db.autenticar("bodega1", "pass123");
        assertNotNull(u);

        db.actualizarUsuario(u.idUsuario, "bodega1", "Juan Pérez", rolBodeguero, false, null);
        assertFalse(db.usuarioActivo(u.idUsuario));
        assertNull(db.autenticar("bodega1", "pass123"));
    }

    @Test
    public void actualizarUsuarioConYSinCambioDeContrasena() {
        long rolId = db.listarRoles().get(0).idRol;
        db.insertarUsuario("operador", "inicial1", "Operador Uno", rolId, true);
        Usuario u = db.autenticar("operador", "inicial1");
        assertNotNull(u);

        db.actualizarUsuario(u.idUsuario, "operador", "Operador Editado", rolId, true, null);
        Usuario sinCambio = db.autenticar("operador", "inicial1");
        assertNotNull(sinCambio);
        assertEquals("Operador Editado", sinCambio.nombreCompleto);

        db.actualizarUsuario(u.idUsuario, "operador", "Operador Editado", rolId, true, "nueva99");
        assertNull(db.autenticar("operador", "inicial1"));
        assertNotNull(db.autenticar("operador", "nueva99"));
    }

    @Test(expected = SQLiteConstraintException.class)
    public void rolesRechazanNombreDuplicado() {
        db.insertarRol("SUPERVISOR", "Supervisa bodega");
        db.insertarRol("SUPERVISOR", "Duplicado");
    }

    // ---- Categorías inactivas (RF-09 / RF-10) ----

    @Test
    public void categoriaDesactivadaNoSePuedeAsignarAProducto() {
        db.insertarCategoria("Temporal", "Prueba");
        Categoria cat = null;
        for (Categoria c : db.listarCategorias(false)) {
            if ("Temporal".equals(c.nombreCategoria)) {
                cat = c;
                break;
            }
        }
        assertNotNull(cat);

        db.actualizarCategoria(cat.idCategoria, "Temporal", "Deshabilitada", false);
        assertFalse(db.listarNombresCategoriasActivas().contains("Temporal"));

        Producto p = new Producto();
        p.sku = "CAT-INACT";
        p.nombre = "Producto inválido";
        p.categoria = "Temporal";
        p.stock = 1;
        p.stockMinimo = 0;
        p.precioKg = 1000;

        try {
            db.insertarProducto(p);
            fail("Debió rechazar categoría inactiva");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
            assertTrue(expected.getMessage().contains("categoría"));
        }
    }

    // ---- Proveedores y trazabilidad de Entradas ----

    @Test
    public void crudProveedoresYListadoDeEntradasAsociadas() {
        db.insertarProveedor("76999888-1", "Agrícola Limarí", "+56 9 5555 1111", "Ovalle");
        Proveedor prov = null;
        for (Proveedor pr : db.listarProveedores()) {
            if ("76999888-1".equals(pr.rutEmpresa)) {
                prov = pr;
                break;
            }
        }
        assertNotNull(prov);

        assertTrue(db.actualizarProveedor(prov.idProveedor, "76999888-1",
                "Agrícola Limarí SpA", "+56 9 5555 2222", "Ovalle Centro"));

        Producto p = crearProducto("PROV-1", 5.0, 2.0);
        long idAdmin = db.autenticar("admin", "admin123").idUsuario;

        db.registrarMovimiento(p.idProducto, idAdmin, prov.idProveedor, "ENTRADA", 3.5, "Compra mayorista");
        List<String> entradas = db.listarEntradasDeProveedor(prov.idProveedor, 10);

        assertEquals(1, entradas.size());
        assertTrue(entradas.get(0).contains("Producto PROV-1"));

        try {
            db.insertarProveedor("76999888-1", "Otro", "+56 9 0000 0000", "");
            fail("Debió rechazar RUT duplicado");
        } catch (SQLiteConstraintException expected) {
            // OK
        }
    }

    // ---- Reglas estrictas de Ventas / Salidas y Filtros de Movimientos ----

    @Test
    public void reglasDeSalidaYFiltradoDeMovimientos() {
        Producto p = crearProducto("VENTA-1", 10.0, 2.0);
        long idAdmin = db.autenticar("admin", "admin123").idUsuario;
        long idProv = db.listarProveedores().get(0).idProveedor;

        try {
            db.registrarMovimiento(p.idProducto, idAdmin, idProv, "SALIDA", 1.0, "Venta mostrador");
            fail("Una salida no puede llevar proveedor");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
            assertTrue(expected.getMessage().contains("Proveedor"));
        }

        try {
            db.registrarMovimiento(p.idProducto, idAdmin, null, "SALIDA", 0.0, "Venta");
            fail("Cantidad 0 debe rechazarse");
        } catch (IllegalArgumentException expected) { /* OK */ }

        try {
            db.registrarMovimiento(p.idProducto, idAdmin, null, "SALIDA", 1.0, "   ");
            fail("Motivo vacío debe rechazarse");
        } catch (IllegalArgumentException expected) { /* OK */ }

        long rolId = db.listarRoles().get(0).idRol;
        db.insertarUsuario("inactivo", "1234", "Ex Bodeguero", rolId, false);
        long idInactivo = -1;
        for (Usuario u : db.listarUsuarios()) {
            if ("inactivo".equals(u.username)) {
                idInactivo = u.idUsuario;
                break;
            }
        }
        assertTrue(idInactivo > 0);

        try {
            db.registrarMovimiento(p.idProducto, idInactivo, null, "SALIDA", 1.0, "Venta");
            fail("Usuario inactivo no puede registrar movimientos");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
            assertTrue(expected.getMessage().contains("Usuario inactivo"));
        }

        db.registrarMovimiento(p.idProducto, idAdmin, idProv, "ENTRADA", 2.0, "Reposición");
        db.registrarMovimiento(p.idProducto, idAdmin, null, "SALIDA", 4.5, "Venta cliente");

        assertEquals(1, db.listarMovimientos("ENTRADA").size());
        assertEquals(1, db.listarMovimientos("SALIDA").size());
        assertEquals(2, db.listarMovimientos(null).size());
        assertEquals(7.5, db.obtenerProducto(p.idProducto).stock, 0.00001);
    }

    // ---- Filtros de Stock Normal/Bajo y Rehabilitación de Productos ----

    @Test
    public void filtrosDeStockYRehabilitacionDeProducto() {
        int totalInicial = db.contarProductos();
        int bajoInicial = db.contarStockBajo();
        int deshabInicial = db.contarProductosDeshabilitados();

        Producto normal = crearProducto("STK-NORM", 20.0, 5.0);
        Producto bajo = crearProducto("STK-BAJO", 2.0, 5.0);

        assertEquals(totalInicial + 2, db.contarProductos());
        assertEquals(bajoInicial + 1, db.contarStockBajo());
        assertEquals(1, db.listarProductosStock("STK-", "NORMAL").size());
        assertEquals(1, db.listarProductosStock("STK-", "BAJO").size());
        assertEquals(2, db.listarProductosStock("STK-", "TODOS").size());

        assertTrue(db.eliminarProducto(bajo.idProducto));
        assertEquals(deshabInicial + 1, db.contarProductosDeshabilitados());
        assertEquals(1, db.listarProductosDeshabilitados("STK-BAJO").size());
        assertEquals(bajoInicial, db.contarStockBajo());

        assertTrue(db.habilitarProducto(bajo.idProducto));
        assertEquals(deshabInicial, db.contarProductosDeshabilitados());
        assertEquals(bajoInicial + 1, db.contarStockBajo());
        assertNotNull(db.obtenerProducto(normal.idProducto));
    }
}