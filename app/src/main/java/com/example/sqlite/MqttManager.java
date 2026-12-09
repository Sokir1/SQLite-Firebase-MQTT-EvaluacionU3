package com.example.sqlite;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Unidad III: Cliente MQTT (Eclipse Paho MQTT v3 en hilo de fondo, compatible con Android 11+).
 *
 * Permite:
 * 1. Conectarse a un Bróker MQTT público o privado y suscribirse a un tópico.
 * 2. Publicar mensajes manuales desde MqttActivity y recibir mensajes en tiempo real.
 * 3. Publicar automáticamente una alerta cuando un movimiento deja un producto en stock crítico.
 */
public class MqttManager {

    private static final String TAG = "MqttManager";
    private static final String PREFS = "mqtt_u3_prefs";
    private static final String KEY_BROKER = "mqtt_broker_url";
    private static final String KEY_TOPIC = "mqtt_topic";

    // Configuración por defecto del Bróker MQTT y Tópico de alertas de bodega
    public static final String DEFAULT_BROKER_URL = "tcp://broker.hivemq.com:1883";
    public static final String DEFAULT_TOPIC = "santotomas/bodega/leander/alertas";

    public interface MqttListener {
        void onEstadoCambio(boolean conectado, String detalle);
        void onMensajeRecibido(String entradaFormateada);
    }

    public interface PublishCallback {
        void onResultado(boolean exito, String detalle);
    }

    private static MqttManager instancia;

    private final Context appContext;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<String> historialMensajes = Collections.synchronizedList(new ArrayList<>());

    private MqttClient cliente;
    private String brokerActual;
    private String topicoActual;
    private volatile MqttListener listener;

    private MqttManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.brokerActual = obtenerBrokerGuardado(appContext);
        this.topicoActual = obtenerTopicoGuardado(appContext);
    }

    public static synchronized MqttManager getInstance(Context context) {
        if (instancia == null) {
            instancia = new MqttManager(context);
        }
        return instancia;
    }

    public static String obtenerBrokerGuardado(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return p.getString(KEY_BROKER, DEFAULT_BROKER_URL);
    }

    public static String obtenerTopicoGuardado(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return p.getString(KEY_TOPIC, DEFAULT_TOPIC);
    }

    public static void guardarConfiguracion(Context ctx, String brokerUrl, String topic) {
        String b = (brokerUrl == null || brokerUrl.trim().isEmpty()) ? DEFAULT_BROKER_URL : brokerUrl.trim();
        String t = (topic == null || topic.trim().isEmpty()) ? DEFAULT_TOPIC : topic.trim();
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_BROKER, b)
                .putString(KEY_TOPIC, t)
                .apply();
    }

    /** Construye el mensaje estándar de alerta de stock crítico para publicar en MQTT. */
    public static String construirMensajeAlertaStock(
            Producto p, String tipoMovimiento, double cantidadKg, String motivo) {
        String nombre = p.nombre == null ? "Producto" : p.nombre;
        String sku = (p.sku == null || p.sku.isEmpty()) ? "SIN-SKU" : p.sku;
        String mov = tipoMovimiento == null ? "MOVIMIENTO" : tipoMovimiento;
        String mot = (motivo == null || motivo.trim().isEmpty()) ? "Sin motivo" : motivo.trim();
        return "[ALERTA STOCK CRITICO] " + nombre + " (" + sku + ") | Stock actual: "
                + Producto.formatoKg(p.stock) + " kg | Stock minimo: "
                + Producto.formatoKg(p.stockMinimo) + " kg | " + mov + ": "
                + Producto.formatoKg(cantidadKg) + " kg (" + mot + ")";
    }

    public void setListener(MqttListener listener) {
        this.listener = listener;
    }

    public boolean estaConectado() {
        return cliente != null && cliente.isConnected();
    }

    public String getBrokerActual() {
        return brokerActual;
    }

    public String getTopicoActual() {
        return topicoActual;
    }

    public List<String> getHistorialMensajes() {
        synchronized (historialMensajes) {
            return new ArrayList<>(historialMensajes);
        }
    }

    public void limpiarHistorial() {
        historialMensajes.clear();
    }

    /** Conecta al Bróker MQTT y se suscribe automáticamente al tópico indicado. */
    public void conectar(String brokerUrl, String topic) {
        final String url = (brokerUrl == null || brokerUrl.trim().isEmpty())
                ? DEFAULT_BROKER_URL : brokerUrl.trim();
        final String topico = (topic == null || topic.trim().isEmpty())
                ? DEFAULT_TOPIC : topic.trim();

        guardarConfiguracion(appContext, url, topico);
        this.brokerActual = url;
        this.topicoActual = topico;

        notificarEstado(false, "Conectando a " + url + " ...");

        executor.execute(() -> {
            try {
                conectarInterno(url, topico);
                notificarEstado(true, "Conectado a " + url + "\nSuscrito a: " + topico);
            } catch (Exception e) {
                Log.e(TAG, "Error conectando MQTT", e);
                notificarEstado(false, "Error al conectar: " + e.getMessage());
            }
        });
    }

    /** Desconecta del Bróker MQTT limpiamente. */
    public void desconectar() {
        executor.execute(() -> {
            try {
                if (cliente != null) {
                    if (cliente.isConnected()) cliente.disconnect();
                    cliente.close();
                    cliente = null;
                }
                notificarEstado(false, "Desconectado del bróker.");
            } catch (Exception e) {
                notificarEstado(false, "Error al desconectar: " + e.getMessage());
            }
        });
    }

    /** Publica un mensaje en el tópico indicado (conecta automáticamente si estaba desconectado). */
    public void publicar(String topic, String contenido, PublishCallback callback) {
        final String destino = (topic == null || topic.trim().isEmpty()) ? topicoActual : topic.trim();
        final String texto = contenido == null ? "" : contenido.trim();
        if (texto.isEmpty()) {
            notificarPublicacion(callback, false, "El mensaje no puede estar vacío.");
            return;
        }

        executor.execute(() -> {
            try {
                if (cliente == null || !cliente.isConnected()) {
                    conectarInterno(brokerActual, destino);
                    notificarEstado(true, "Conectado a " + brokerActual + "\nSuscrito a: " + topicoActual);
                }
                MqttMessage msg = new MqttMessage(texto.getBytes(StandardCharsets.UTF_8));
                msg.setQos(1);
                msg.setRetained(false);
                cliente.publish(destino, msg);
                notificarPublicacion(callback, true, "Mensaje enviado a " + destino);
            } catch (Exception e) {
                Log.e(TAG, "Error publicando MQTT", e);
                notificarPublicacion(callback, false, "Error MQTT: " + e.getMessage());
            }
        });
    }

    /** Publica una alerta automática cuando un producto alcanza o baja del stock mínimo. */
    public void publicarAlertaStockCritico(
            Producto p, String tipoMovimiento, double cantidadKg, String motivo, PublishCallback callback) {
        String payload = construirMensajeAlertaStock(p, tipoMovimiento, cantidadKg, motivo);
        publicar(topicoActual, payload, callback);
    }

    private void conectarInterno(String url, String topico) throws Exception {
        if (cliente != null) {
            try {
                if (cliente.isConnected()) cliente.disconnect();
                cliente.close();
            } catch (Exception ignored) {
            }
            cliente = null;
        }

        String clientId = "BodegaAndroid-" + UUID.randomUUID().toString().substring(0, 8);
        MqttClient nuevoCliente = new MqttClient(url, clientId, new MemoryPersistence());

        MqttConnectOptions opciones = new MqttConnectOptions();
        opciones.setCleanSession(true);
        opciones.setAutomaticReconnect(true);
        opciones.setConnectionTimeout(10);
        opciones.setKeepAliveInterval(30);

        nuevoCliente.setCallback(new MqttCallbackExtended() {
            @Override
            public void connectComplete(boolean reconnect, String serverURI) {
                try {
                    nuevoCliente.subscribe(topico, 1);
                    notificarEstado(true, (reconnect ? "Reconectado a " : "Conectado a ")
                            + serverURI + "\nSuscrito a: " + topico);
                } catch (Exception e) {
                    notificarEstado(false, "Error al suscribir: " + e.getMessage());
                }
            }

            @Override
            public void connectionLost(Throwable cause) {
                String msg = cause == null ? "Conexión perdida" : cause.getMessage();
                notificarEstado(false, "Conexión perdida: " + msg);
            }

            @Override
            public void messageArrived(String topicRecibido, MqttMessage message) {
                String cuerpo = new String(message.getPayload(), StandardCharsets.UTF_8);
                String hora = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
                String entrada = "[" + hora + "] " + topicRecibido + "\n" + cuerpo;
                historialMensajes.add(0, entrada);
                if (historialMensajes.size() > 100) {
                    historialMensajes.remove(historialMensajes.size() - 1);
                }
                MqttListener l = listener;
                if (l != null) {
                    mainHandler.post(() -> l.onMensajeRecibido(entrada));
                }
            }

            @Override
            public void deliveryComplete(IMqttDeliveryToken token) {
                // Entrega confirmada por el bróker
            }
        });

        nuevoCliente.connect(opciones);
        nuevoCliente.subscribe(topico, 1);
        this.cliente = nuevoCliente;
        this.brokerActual = url;
        this.topicoActual = topico;
    }

    private void notificarEstado(boolean conectado, String detalle) {
        MqttListener l = listener;
        if (l != null) {
            mainHandler.post(() -> l.onEstadoCambio(conectado, detalle));
        }
    }

    private void notificarPublicacion(PublishCallback cb, boolean exito, String detalle) {
        if (cb != null) {
            mainHandler.post(() -> cb.onResultado(exito, detalle));
        }
    }
}
