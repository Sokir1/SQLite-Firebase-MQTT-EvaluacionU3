package com.example.sqlite;

import android.content.Context;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withHint;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4.class)
public class UbicacionUiTest {

    private Context ctx;
    private Empresa empresaOriginal;
    private Usuario admin;

    @Before
    public void setUp() {
        ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        try (DBHelper db = new DBHelper(ctx)) {
            empresaOriginal = db.obtenerEmpresa();
            admin = db.autenticar("admin", "admin123");
        }
        // Inicia sesión como ADMIN para pasar ProtegidaActivity
        new SessionManager(ctx).iniciar(admin);
    }

    @After
    public void tearDown() {
        // Restaura las coordenadas originales tras las pruebas
        if (empresaOriginal != null) {
            try (DBHelper db = new DBHelper(ctx)) {
                db.actualizarEmpresa(empresaOriginal.nombre, empresaOriginal.latitud, empresaOriginal.longitud);
            }
        }
        new SessionManager(ctx).iniciar(admin);
    }

    @Test
    public void muestraDatosDeEmpresaYBotonesPrincipalesParaAdmin() throws InterruptedException {
        try (ActivityScenario<UbicacionActivity> scenario = ActivityScenario.launch(UbicacionActivity.class)) {
            Thread.sleep(400); // espera carga asíncrona desde SQLite en ExecutorService

            onView(withId(R.id.tvEmpresa)).check(matches(isDisplayed()));
            onView(withId(R.id.tvEmpresa)).check(matches(withText(containsString("Lat:"))));
            onView(withId(R.id.btnVerEmpresa)).check(matches(isDisplayed()));
            onView(withId(R.id.btnMiUbicacion)).check(matches(isDisplayed()));
            onView(withId(R.id.btnComoLlegar)).check(matches(isDisplayed()));
            onView(withId(R.id.btnEditarEmpresa)).perform(scrollTo()).check(matches(isDisplayed()));
        }
    }

    @Test
    public void bodegueroNoVeBotonEditarUbicacion() throws InterruptedException {
        Usuario bodeguero = new Usuario();
        bodeguero.idUsuario = admin.idUsuario;
        bodeguero.username = admin.username;
        bodeguero.nombreCompleto = "Bodeguero Prueba";
        bodeguero.idRol = 2;
        bodeguero.nombreRol = "BODEGUERO";
        bodeguero.activo = true;
        new SessionManager(ctx).iniciar(bodeguero);

        try (ActivityScenario<UbicacionActivity> scenario = ActivityScenario.launch(UbicacionActivity.class)) {
            Thread.sleep(400);
            onView(withId(R.id.btnEditarEmpresa)).check(matches(not(isDisplayed())));
        }
    }

    @Test
    public void adminRechazaCoordenadasInvalidasYGuardaCoordenadasValidas() throws InterruptedException {
        try (ActivityScenario<UbicacionActivity> scenario = ActivityScenario.launch(UbicacionActivity.class)) {
            Thread.sleep(400);

            onView(withId(R.id.btnEditarEmpresa)).perform(scrollTo(), click());

            // 1. Intento con latitud fuera de rango (95): el diálogo NO debe cerrarse
            onView(withHint("Nombre")).inRoot(isDialog()).perform(replaceText("Bodega Ovalle"), closeSoftKeyboard());
            onView(withHint("Latitud (ej: -29.9027)")).inRoot(isDialog()).perform(replaceText("95"), closeSoftKeyboard());
            onView(withHint("Longitud (ej: -71.2519)")).inRoot(isDialog()).perform(replaceText("-71.2"), closeSoftKeyboard());
            onView(withText("Guardar")).inRoot(isDialog()).perform(click());

            // Sigue abierto el diálogo porque falló la validación
            onView(withText("Ubicación de la empresa")).inRoot(isDialog()).check(matches(isDisplayed()));

            // 2. Coordenadas válidas (Ovalle): debe guardar y refrescar tvEmpresa
            onView(withHint("Latitud (ej: -29.9027)")).inRoot(isDialog()).perform(replaceText("-30.6011"), closeSoftKeyboard());
            onView(withHint("Longitud (ej: -71.2519)")).inRoot(isDialog()).perform(replaceText("-71.1999"), closeSoftKeyboard());
            onView(withText("Guardar")).inRoot(isDialog()).perform(click());

            Thread.sleep(400);
            onView(withId(R.id.tvEmpresa)).check(matches(withText(containsString("Bodega Ovalle"))));
            onView(withId(R.id.tvEmpresa)).check(matches(withText(containsString("-30.6011"))));

            try (DBHelper db = new DBHelper(ctx)) {
                Empresa guardada = db.obtenerEmpresa();
                assertEquals("Bodega Ovalle", guardada.nombre);
                assertEquals(-30.6011, guardada.latitud, 0.0001);
            }
        }
    }
}