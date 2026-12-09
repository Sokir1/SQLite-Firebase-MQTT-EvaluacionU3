package com.example.sqlite;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;

// Lista de productos deshabilitados (baja lógica). Al tocar uno se puede volver a habilitar.
// Solo el ADMIN puede deshabilitar productos, por eso solo él accede a esta pantalla.
public class ProductosDeshabilitadosActivity extends ProtegidaActivity {

    private TextInputEditText txtBuscar;
    private TextView lblVacio;
    private ProductoAdapter adapter;
    private final List<Producto> productos = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_productos_deshabilitados);

        if (!sesion.esAdmin()) {
            Toast.makeText(this, "Solo el administrador puede habilitar productos.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        txtBuscar = findViewById(R.id.txtBuscarDes);
        lblVacio = findViewById(R.id.lblVacioDes);
        ListView lista = findViewById(R.id.lstDeshabilitados);

        adapter = new ProductoAdapter(this, productos);
        lista.setAdapter(adapter);
        lista.setOnItemClickListener((parent, view, position, id) -> confirmarHabilitar(productos.get(position)));

        txtBuscar.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { cargar(); }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (txtBuscar != null) cargar();
    }

    private void cargar() {
        DBHelper helper = new DBHelper(this);
        try {
            productos.clear();
            productos.addAll(helper.listarProductosDeshabilitados(txtBuscar.getText().toString()));
            adapter.notifyDataSetChanged();
            lblVacio.setVisibility(productos.isEmpty() ? View.VISIBLE : View.GONE);
        } catch (Exception e) {
            Toast.makeText(this, "Error al leer: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        } finally {
            helper.close();
        }
    }

    private void confirmarHabilitar(Producto p) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Habilitar producto")
                .setMessage("«" + p.nombre + "» volverá a aparecer en el inventario con su stock e historial. ¿Continuar?")
                .setPositiveButton("Habilitar", (d, w) -> habilitar(p))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void habilitar(Producto p) {
        DBHelper helper = new DBHelper(this);
        try {
            if (helper.habilitarProducto(p.idProducto)) {
                Toast.makeText(this, "Producto habilitado.", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "El producto ya estaba habilitado.", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Error al habilitar: " + e.getMessage(), Toast.LENGTH_LONG).show();
        } finally {
            helper.close();
        }
        cargar();
    }

    // Reutiliza item_producto.xml; el aviso de la derecha indica que está deshabilitado
    private static class ProductoAdapter extends ArrayAdapter<Producto> {
        ProductoAdapter(Context ctx, List<Producto> data) {
            super(ctx, 0, data);
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(getContext()).inflate(R.layout.item_producto, parent, false);
            Producto p = getItem(position);

            ((TextView) v.findViewById(R.id.itemNombre)).setText(p.nombre);
            ((TextView) v.findViewById(R.id.itemDetalle)).setText(
                    p.sku + " · " + p.categoria + "  •  " + Producto.formatoPrecio(p.precioKg) + "/kg");

            TextView stock = v.findViewById(R.id.itemStock);
            stock.setText(Producto.formatoKg(p.stock) + " kg");
            stock.setTextColor(getContext().getColor(R.color.primary));

            TextView aviso = v.findViewById(R.id.itemAlerta);
            aviso.setText("DESHABILITADO");
            aviso.setVisibility(View.VISIBLE);
            return v;
        }
    }
}
