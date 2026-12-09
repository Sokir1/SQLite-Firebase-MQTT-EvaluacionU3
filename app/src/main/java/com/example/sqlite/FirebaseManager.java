package com.example.sqlite;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Unidad III: Capa de conexión y replicación hacia Firebase Realtime Database.
 *
 * Mantiene SQLite como almacenamiento local y replica hacia la nube las tres
 * entidades principales solicitadas: Categorías, Productos y Movimientos.
 */
public class FirebaseManager {

    private static final String TAG = "FirebaseManager";
    private static final String PREFS = "firebase_u3_prefs";
    private static final String KEY_URL = "firebase_db_url";

    // Nodos principales en Firebase Realtime Database
    public static final String NODO_CATEGORIAS = "categorias";
    public static final String NODO_PRODUCTOS = "productos";
    public static final String NODO_MOVIMIENTOS = "movimientos";

    // Si google-services.json no trae firebase_url, se puede fijar aquí o desde FirebaseActivity
    public static final String DEFAULT_DATABASE_URL = "";

    public interface OperacionCallback {
        void onExito(String mensaje);
        void onError(String error);
    }

    public interface ListaCallback {
        void onDatos(List<String> items);
        void onError(String error);
    }

    /** Devuelve la URL personalizada guardada en preferencias (o vacío para usar google-services.json). */
    public static String obtenerUrlConfigurada(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return prefs.getString(KEY_URL, DEFAULT_DATABASE_URL).trim();
    }

    /** Guarda una URL personalizada de Realtime Database (ej: https://mi-proyecto-default-rtdb.firebaseio.com). */
    public static void guardarUrlConfigurada(Context ctx, String url) {
        String limpia = url == null ? "" : url.trim();
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_URL, limpia)
                .apply();
    }

    /** Obtiene la referencia raíz de Firebase Realtime Database. */
    public static DatabaseReference obtenerReferenciaRaiz(Context ctx) {
        String urlPersonalizada = obtenerUrlConfigurada(ctx);
        FirebaseDatabase db = urlPersonalizada.isEmpty()
                ? FirebaseDatabase.getInstance()
                : FirebaseDatabase.getInstance(urlPersonalizada);
        return db.getReference();
    }

    /** Reemplaza caracteres inválidos en claves de Firebase Realtime Database (. # $ [ ] /). */
    public static String normalizarClave(String texto) {
        if (texto == null || texto.trim().isEmpty()) return "sin_clave";
        return texto.trim()
                .replace(".", "_")
                .replace("#", "_")
                .replace("$", "_")
                .replace("[", "_")
                .replace("]", "_")
                .replace("/", "_");
    }

    public static String fechaActualIso() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
    }

    /** Construye el mapa JSON para guardar una Categoría en Firebase. */
    public static Map<String, Object> crearMapaCategoria(String nombre, String descripcion, boolean activa) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("nombre", nombre == null ? "" : nombre.trim());
        data.put("descripcion", descripcion == null ? "" : descripcion.trim());
        data.put("activa", activa);
        data.put("actualizadoEn", fechaActualIso());
        return data;
    }

    /** Construye el mapa JSON para guardar un Producto en Firebase. */
    public static Map<String, Object> crearMapaProducto(Producto p) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("idProducto", p.idProducto);
        data.put("sku", p.sku == null ? "" : p.sku);
        data.put("nombre", p.nombre == null ? "" : p.nombre);
        data.put("descripcion", p.descripcion == null ? "" : p.descripcion);
        data.put("categoria", p.categoria == null ? "" : p.categoria);
        data.put("stockKg", p.stock);
        data.put("stockMinimoKg", p.stockMinimo);
        data.put("stockBajo", p.stockBajo());
        data.put("precioKg", p.precioKg);
        data.put("codigoBarras", p.codigoBarras == null ? "" : p.codigoBarras);
        data.put("activo", p.activo);
        data.put("actualizadoEn", fechaActualIso());
        return data;
    }

    /** Construye el mapa JSON para guardar un Movimiento en Firebase. */
    public static Map<String, Object> crearMapaMovimiento(
            Producto p, String tipo, double cantidadKg, String motivo, String usuario, String proveedor) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("idProducto", p.idProducto);
        data.put("sku", p.sku == null ? "" : p.sku);
        data.put("producto", p.nombre == null ? "" : p.nombre);
        data.put("tipo", tipo == null ? "" : tipo);
        data.put("cantidadKg", cantidadKg);
        data.put("stockResultanteKg", p.stock);
        data.put("stockMinimoKg", p.stockMinimo);
        data.put("stockCritico", p.stockBajo());
        data.put("motivo", motivo == null ? "" : motivo.trim());
        data.put("usuario", usuario == null ? "" : usuario);
        data.put("proveedor", proveedor == null || proveedor.isEmpty() ? "—" : proveedor);
        data.put("fecha", fechaActualIso());
        return data;
    }

    /** Replica una Categoría al nodo /categorias/<nombre_normalizado>. */
    public static void guardarCategoria(Context ctx, String nombre, String descripcion,
                                        boolean activa, OperacionCallback cb) {
        try {
            String clave = normalizarClave(nombre);
            Map<String, Object> datos = crearMapaCategoria(nombre, descripcion, activa);
            obtenerReferenciaRaiz(ctx)
                    .child(NODO_CATEGORIAS)
                    .child(clave)
                    .setValue(datos)
                    .addOnSuccessListener(v -> {
                        if (cb != null) cb.onExito("Categoría replicada en Firebase.");
                    })
                    .addOnFailureListener(e -> {
                        Log.w(TAG, "Error replicando categoría: " + e.getMessage());
                        if (cb != null) cb.onError("Error Firebase: " + e.getMessage());
                    });
        } catch (Exception e) {
            Log.w(TAG, "Firebase no disponible para categoría: " + e.getMessage());
            if (cb != null) cb.onError("Firebase no configurado: " + e.getMessage());
        }
    }

    /** Replica un Producto al nodo /productos/<id_o_sku>. */
    public static void guardarProducto(Context ctx, Producto p, OperacionCallback cb) {
        try {
            String clave = p.idProducto > 0
                    ? "prod_" + p.idProducto
                    : normalizarClave(p.sku != null && !p.sku.isEmpty() ? p.sku : p.nombre);
            Map<String, Object> datos = crearMapaProducto(p);
            obtenerReferenciaRaiz(ctx)
                    .child(NODO_PRODUCTOS)
                    .child(clave)
                    .setValue(datos)
                    .addOnSuccessListener(v -> {
                        if (cb != null) cb.onExito("Producto replicado en Firebase.");
                    })
                    .addOnFailureListener(e -> {
                        Log.w(TAG, "Error replicando producto: " + e.getMessage());
                        if (cb != null) cb.onError("Error Firebase: " + e.getMessage());
                    });
        } catch (Exception e) {
            Log.w(TAG, "Firebase no disponible para producto: " + e.getMessage());
            if (cb != null) cb.onError("Firebase no configurado: " + e.getMessage());
        }
    }

    /** Replica un Movimiento al nodo /movimientos/<pushId> y actualiza el stock del Producto. */
    public static void guardarMovimiento(Context ctx, Producto productoActualizado, String tipo,
                                         double cantidadKg, String motivo, String usuario,
                                         String proveedor, OperacionCallback cb) {
        try {
            DatabaseReference raiz = obtenerReferenciaRaiz(ctx);
            Map<String, Object> movData = crearMapaMovimiento(
                    productoActualizado, tipo, cantidadKg, motivo, usuario, proveedor);

            // Actualiza también el producto en /productos para reflejar el nuevo stock en vivo
            if (productoActualizado.idProducto > 0) {
                raiz.child(NODO_PRODUCTOS)
                        .child("prod_" + productoActualizado.idProducto)
                        .setValue(crearMapaProducto(productoActualizado));
            }

            raiz.child(NODO_MOVIMIENTOS)
                    .push()
                    .setValue(movData)
                    .addOnSuccessListener(v -> {
                        if (cb != null) cb.onExito("Movimiento replicado en Firebase.");
                    })
                    .addOnFailureListener(e -> {
                        Log.w(TAG, "Error replicando movimiento: " + e.getMessage());
                        if (cb != null) cb.onError("Error Firebase: " + e.getMessage());
                    });
        } catch (Exception e) {
            Log.w(TAG, "Firebase no disponible para movimiento: " + e.getMessage());
            if (cb != null) cb.onError("Firebase no configurado: " + e.getMessage());
        }
    }

    /** Consulta una lista desde Firebase (/categorias, /productos o /movimientos) al presionar un botón. */
    public static void consultarNodo(Context ctx, String nodo, ListaCallback cb) {
        try {
            obtenerReferenciaRaiz(ctx)
                    .child(nodo)
                    .addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot snapshot) {
                            List<String> resultado = new ArrayList<>();
                            for (DataSnapshot hijo : snapshot.getChildren()) {
                                resultado.add(formatearRegistro(nodo, hijo));
                            }
                            if (cb != null) cb.onDatos(resultado);
                        }

                        @Override
                        public void onCancelled(@NonNull DatabaseError error) {
                            if (cb != null) cb.onError("Error al leer Firebase: " + error.getMessage());
                        }
                    });
        } catch (Exception e) {
            if (cb != null) cb.onError("Firebase no configurado: " + e.getMessage());
        }
    }

    /** Sube en lote las categorías, productos y movimientos actuales de SQLite hacia Firebase. */
    public static void sincronizarTodoDesdeSqlite(Context ctx, DBHelper db, OperacionCallback cb) {
        try {
            DatabaseReference raiz = obtenerReferenciaRaiz(ctx);
            Map<String, Object> lote = new LinkedHashMap<>();

            List<Categoria> cats = db.listarCategorias(false);
            for (Categoria c : cats) {
                lote.put(NODO_CATEGORIAS + "/" + normalizarClave(c.nombreCategoria),
                        crearMapaCategoria(c.nombreCategoria, c.descripcion, c.activo));
            }

            List<Producto> prods = db.listarProductos("");
            for (Producto p : prods) {
                p.activo = true;
                lote.put(NODO_PRODUCTOS + "/prod_" + p.idProducto, crearMapaProducto(p));
            }

            List<Movimiento> entradas = db.listarMovimientos("ENTRADA");
            List<Movimiento> salidas = db.listarMovimientos("SALIDA");
            int idx = 1;
            for (Movimiento m : entradas) {
                lote.put(NODO_MOVIMIENTOS + "/sync_e_" + (idx++), crearMapaMovimientoResumen(m));
            }
            for (Movimiento m : salidas) {
                lote.put(NODO_MOVIMIENTOS + "/sync_s_" + (idx++), crearMapaMovimientoResumen(m));
            }

            int totalMovs = entradas.size() + salidas.size();
            raiz.updateChildren(lote)
                    .addOnSuccessListener(v -> {
                        if (cb != null) {
                            cb.onExito("Sincronizados " + cats.size() + " categorías, "
                                    + prods.size() + " productos y " + totalMovs + " movimientos.");
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (cb != null) cb.onError("Error al sincronizar: " + e.getMessage());
                    });
        } catch (Exception e) {
            if (cb != null) cb.onError("No se pudo sincronizar: " + e.getMessage());
        }
    }

    private static Map<String, Object> crearMapaMovimientoResumen(Movimiento m) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("sku", m.sku == null ? "" : m.sku);
        data.put("producto", m.producto == null ? "" : m.producto);
        data.put("tipo", m.tipo == null ? "" : m.tipo);
        data.put("cantidadKg", m.cantidad);
        data.put("usuario", m.usuario == null ? "" : m.usuario);
        data.put("motivo", m.motivo == null ? "" : m.motivo);
        data.put("proveedor", m.proveedor == null ? "—" : m.proveedor);
        data.put("fecha", m.fecha == null ? fechaActualIso() : m.fecha);
        return data;
    }

    private static String formatearRegistro(String nodo, DataSnapshot hijo) {
        if (NODO_CATEGORIAS.equals(nodo)) {
            String nombre = valorTexto(hijo, "nombre", hijo.getKey());
            String desc = valorTexto(hijo, "descripcion", "(sin descripción)");
            Boolean activa = hijo.child("activa").getValue(Boolean.class);
            String estado = (activa == null || activa) ? "Activa" : "Inactiva";
            return nombre + "  •  " + estado + "\n" + desc;
        }
        if (NODO_PRODUCTOS.equals(nodo)) {
            String sku = valorTexto(hijo, "sku", "—");
            String nombre = valorTexto(hijo, "nombre", hijo.getKey());
            String cat = valorTexto(hijo, "categoria", "—");
            Object stock = hijo.child("stockKg").getValue();
            Object min = hijo.child("stockMinimoKg").getValue();
            Boolean bajo = hijo.child("stockBajo").getValue(Boolean.class);
            String alerta = Boolean.TRUE.equals(bajo) ? "  ⚠ STOCK BAJO" : "";
            return nombre + " (" + sku + ")" + alerta
                    + "\nCategoría: " + cat + "  •  Stock: " + stock + " kg (mín: " + min + " kg)";
        }
        // Movimientos
        String tipo = valorTexto(hijo, "tipo", "MOV");
        String prod = valorTexto(hijo, "producto", "—");
        Object cant = hijo.child("cantidadKg").getValue();
        String motivo = valorTexto(hijo, "motivo", "—");
        String fecha = valorTexto(hijo, "fecha", "");
        Boolean critico = hijo.child("stockCritico").getValue(Boolean.class);
        String tag = Boolean.TRUE.equals(critico) ? "  ⚠ STOCK CRÍTICO" : "";
        return tipo + " · " + cant + " kg · " + prod + tag
                + "\n" + motivo + (fecha.isEmpty() ? "" : "  •  " + fecha);
    }

    private static String valorTexto(DataSnapshot snap, String campo, String fallback) {
        Object v = snap.child(campo).getValue();
        if (v == null) return fallback;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? fallback : s;
    }
}
