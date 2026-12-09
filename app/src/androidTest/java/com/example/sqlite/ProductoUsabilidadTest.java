package com.example.sqlite;

import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ProductoUsabilidadTest {

    private Context context;
    private DBHelper db;
    private SessionManager session;
    private Usuario sessionAnterior;
    private String sku;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        sku = "UI-" + Long.toHexString(System.nanoTime()).toUpperCase();
        db = new DBHelper(context);
        session = new SessionManager(context);
        sessionAnterior = leerSesion(session);
        Usuario admin = db.autenticar("admin", "admin123");
        assertNotNull("La prueba requiere el usuario inicial admin", admin);
        session.iniciar(admin);
    }

    @After
    public void tearDown() {
        try (DBHelper helper = new DBHelper(context)) {
            helper.getWritableDatabase().delete("PRODUCTO", "sku_codigo=?", new String[]{sku});
        }
        if (sessionAnterior == null) session.cerrar();
        else session.iniciar(sessionAnterior);
        db.close();
    }

    @Test
    public void formularioPermiteCrearYEditarProductoSinModificarStockEnEdicion() {
        try (ActivityScenario<ProductoActivity> scenario = ActivityScenario.launch(ProductoActivity.class)) {
            onView(withId(R.id.lblTitulo)).check(matches(withText("Nuevo producto")));
            onView(withId(R.id.txtNombre)).check(matches(isDisplayed()));
            onView(withId(R.id.btnGuardar)).perform(scrollTo()).check(matches(isDisplayed()));
            scenario.onActivity(activity -> {
                MaterialAutoCompleteTextView categoria = activity.findViewById(R.id.cmbCategoria);
                assertFalse("El formulario debe ofrecer una categoría activa por defecto",
                        TextUtils.isEmpty(categoria.getText()));
            });

            completarFormulario("Producto de prueba UI", "2,5", "1", "4500");
            onView(withId(R.id.btnGuardar)).perform(scrollTo(), click());
        }

        Producto creado = buscarPorSku();
        assertNotNull("El producto ingresado desde el formulario debe guardarse", creado);
        assertEquals(2.5, creado.stock, 0.00001);
        long id = creado.idProducto;

        Intent editar = new Intent(context, ProductoActivity.class);
        editar.putExtra(ProductoActivity.EXTRA_ID, id);
        try (ActivityScenario<ProductoActivity> scenario = ActivityScenario.launch(editar)) {
            onView(withId(R.id.lblTitulo)).check(matches(withText("Editar producto")));
            onView(withId(R.id.txtStock)).check(matches(not(isEnabled())));
            onView(withId(R.id.txtNombre)).perform(scrollTo(), replaceText("Producto editado UI"), closeSoftKeyboard());
            onView(withId(R.id.btnGuardar)).perform(scrollTo(), click());
        }

        Producto actualizado = buscarPorSku();
        assertNotNull(actualizado);
        assertEquals("Producto editado UI", actualizado.nombre);
        assertEquals("La edición del producto no puede cambiar stock", 2.5, actualizado.stock, 0.00001);
    }

    @Test
    public void formularioRechazaStockNegativoYPermaneceAbierto() {
        try (ActivityScenario<ProductoActivity> scenario = ActivityScenario.launch(ProductoActivity.class)) {
            completarFormulario("Producto inválido UI", "-1", "0", "1000");
            onView(withId(R.id.btnGuardar)).perform(scrollTo(), click());
            onView(withId(R.id.lblTitulo)).check(matches(withText("Nuevo producto")));
            onView(withId(R.id.txtNombre)).check(matches(isDisplayed()));
            scenario.onActivity(activity -> assertFalse("El formulario debe permanecer abierto", activity.isFinishing()));
        }
        assertNull("No se debe insertar un producto con stock negativo", buscarPorSku());
    }

    private void completarFormulario(String nombre, String stock, String minimo, String precio) {
        onView(withId(R.id.txtSku)).perform(scrollTo(), replaceText(sku), closeSoftKeyboard());
        onView(withId(R.id.txtNombre)).perform(scrollTo(), replaceText(nombre), closeSoftKeyboard());
        onView(withId(R.id.txtStock)).perform(scrollTo(), replaceText(stock), closeSoftKeyboard());
        onView(withId(R.id.txtStockMin)).perform(scrollTo(), replaceText(minimo), closeSoftKeyboard());
        onView(withId(R.id.txtPrecio)).perform(scrollTo(), replaceText(precio), closeSoftKeyboard());
    }

    private Producto buscarPorSku() {
        try (DBHelper helper = new DBHelper(context)) {
            List<Producto> encontrados = helper.listarProductos(sku);
            for (Producto producto : encontrados) if (sku.equals(producto.sku)) return producto;
            return null;
        }
    }

    private static Usuario leerSesion(SessionManager session) {
        if (!session.estaLogueado()) return null;
        Usuario usuario = new Usuario();
        usuario.idUsuario = session.getIdUsuario();
        usuario.username = session.getUsername();
        usuario.nombreCompleto = session.getNombre();
        usuario.idRol = session.getIdRol();
        usuario.nombreRol = session.getNombreRol();
        usuario.activo = true;
        return usuario;
    }
}
