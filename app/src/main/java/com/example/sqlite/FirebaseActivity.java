package com.example.sqlite;

import android.database.sqlite.SQLiteConstraintException;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Unidad III: Pantalla de gestión y demostración de Firebase Realtime Database.
 *
 * Permite:
 * 1. Enviar una categoría desde el formulario a Firebase (y replicarla en SQLite).
 * 2. Sincronizar en un toque todas las categorías, productos y movimientos de SQLite hacia Firebase.
 * 3. Consultar y mostrar en una lista los datos almacenados en Firebase al presionar un botón.
 */
public class FirebaseActivity extends ProtegidaActivity {

    private static final String[] NODOS = {
            FirebaseManager.NODO_CATEGORIAS,
            FirebaseManager.NODO_PRODUCTOS,
            FirebaseManager.NODO_MOVIMIENTOS
    };

    private TextView lblEstado;
    private TextInputEditText txtUrl, txtNombre, txtDesc;
    private Spinner spNodo;
    private ArrayAdapter<String> adapter;
    private final List<String> itemsFirebase = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_firebase);

        lblEstado = findViewById(R.id.lblEstadoFirebase);
        txtUrl = findViewById(R.id.txtUrlFirebase);
        txtNombre = findViewById(R.id.txtFbNombreCategoria);
        txtDesc = findViewById(R.id.txtFbDescCategoria);
        spNodo = findViewById(R.id.spNodoFirebase);
        ListView lista = findViewById(R.id.lstDatosFirebase);

        MaterialButton btnGuardarUrl = findViewById(R.id.btnGuardarUrlFirebase);
        MaterialButton btnEnviar = findViewById(R.id.btnEnviarFirebase);
        MaterialButton btnSync = findViewById(R.id.btnSincronizarTodo);
        MaterialButton btnCargar = findViewById(R.id.btnCargarFirebase);
        MaterialButton btnVolver = findViewById(R.id.btnVolverFirebase);

        txtUrl.setText(FirebaseManager.obtenerUrlConfigurada(this));

        ArrayAdapter<String> spAdapter = new ArrayAdapter<>(
                this,
                R.layout.item_spinner_oscuro,
                Arrays.asList("Categorías (/categorias)", "Productos (/productos)", "Movimientos (/movimientos)")
        );
        spAdapter.setDropDownViewResource(R.layout.item_lista_oscura);
        spNodo.setAdapter(spAdapter);

        adapter = new ArrayAdapter<>(this, R.layout.item_lista_oscura, itemsFirebase);
        lista.setAdapter(adapter);

        btnGuardarUrl.setOnClickListener(v -> {
            String url = txtUrl.getText() == null ? "" : txtUrl.getText().toString().trim();
            FirebaseManager.guardarUrlConfigurada(this, url);
            lblEstado.setText(url.isEmpty()
                    ? "Usando URL por defecto de google-services.json"
                    : "URL configurada: " + url);
            Toast.makeText(this, "Configuración de Firebase guardada.", Toast.LENGTH_SHORT).show();
        });

        btnEnviar.setOnClickListener(v -> enviarFormulario());
        btnSync.setOnClickListener(v -> sincronizarTodo());
        btnCargar.setOnClickListener(v -> cargarListaFirebase());
        btnVolver.setOnClickListener(v -> finish());
    }

    private void enviarFormulario() {
        String nombre = txtNombre.getText() == null ? "" : txtNombre.getText().toString().trim();
        String desc = txtDesc.getText() == null ? "" : txtDesc.getText().toString().trim();

        if (nombre.isEmpty()) {
            txtNombre.setError("Ingrese un nombre");
            return;
        }

        // También se registra en SQLite si no existe todavía, manteniendo ambas bases alineadas
        try (DBHelper db = new DBHelper(this)) {
            db.insertarCategoria(nombre, desc);
        } catch (SQLiteConstraintException ignored) {
            // Si ya existía en SQLite, igual se actualiza/envía a Firebase
        } catch (Exception e) {
            Toast.makeText(this, "Aviso SQLite: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }

        lblEstado.setText("Enviando '" + nombre + "' a Firebase...");
        FirebaseManager.guardarCategoria(this, nombre, desc, true, new FirebaseManager.OperacionCallback() {
            @Override
            public void onExito(String mensaje) {
                lblEstado.setText("OK: " + mensaje);
                txtNombre.setText("");
                txtDesc.setText("");
                Toast.makeText(FirebaseActivity.this, mensaje, Toast.LENGTH_SHORT).show();
                spNodo.setSelection(0);
                cargarListaFirebase();
            }

            @Override
            public void onError(String error) {
                lblEstado.setText(error);
                Toast.makeText(FirebaseActivity.this, error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void sincronizarTodo() {
        lblEstado.setText("Sincronizando SQLite → Firebase...");
        try (DBHelper db = new DBHelper(this)) {
            FirebaseManager.sincronizarTodoDesdeSqlite(this, db, new FirebaseManager.OperacionCallback() {
                @Override
                public void onExito(String mensaje) {
                    lblEstado.setText("OK: " + mensaje);
                    Toast.makeText(FirebaseActivity.this, mensaje, Toast.LENGTH_LONG).show();
                    cargarListaFirebase();
                }

                @Override
                public void onError(String error) {
                    lblEstado.setText(error);
                    Toast.makeText(FirebaseActivity.this, error, Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    private void cargarListaFirebase() {
        String nodo = NODOS[spNodo.getSelectedItemPosition()];
        lblEstado.setText("Consultando /" + nodo + " en Firebase...");
        FirebaseManager.consultarNodo(this, nodo, new FirebaseManager.ListaCallback() {
            @Override
            public void onDatos(List<String> items) {
                itemsFirebase.clear();
                if (items.isEmpty()) {
                    itemsFirebase.add("No hay registros en /" + nodo + " todavía.");
                } else {
                    itemsFirebase.addAll(items);
                }
                adapter.notifyDataSetChanged();
                lblEstado.setText("Recibidos " + items.size() + " registros desde /" + nodo);
                Toast.makeText(FirebaseActivity.this,
                        "Cargados " + items.size() + " registros desde /" + nodo,
                        Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String error) {
                lblEstado.setText(error);
                Toast.makeText(FirebaseActivity.this, error, Toast.LENGTH_LONG).show();
            }
        });
    }
}
