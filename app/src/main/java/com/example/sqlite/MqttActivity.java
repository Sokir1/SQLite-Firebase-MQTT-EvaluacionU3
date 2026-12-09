package com.example.sqlite;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;

/**
 * Unidad III: Pantalla de cliente MQTT (conexión al Bróker, envío de mensajes y recepción en vivo).
 *
 * Muestra tanto mensajes publicados manualmente como las alertas automáticas de stock crítico
 * generadas desde MovimientosActivity.
 */
public class MqttActivity extends ProtegidaActivity implements MqttManager.MqttListener {

    private MqttManager mqtt;
    private TextView lblEstado;
    private TextInputEditText txtBroker, txtTopico, txtMensaje;
    private ArrayAdapter<String> adapter;
    private final List<String> mensajes = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mqtt);

        mqtt = MqttManager.getInstance(this);

        lblEstado = findViewById(R.id.lblEstadoMqtt);
        txtBroker = findViewById(R.id.txtBrokerUrl);
        txtTopico = findViewById(R.id.txtTopicoMqtt);
        txtMensaje = findViewById(R.id.txtMensajeMqtt);
        ListView lista = findViewById(R.id.lstMensajesMqtt);

        MaterialButton btnConectar = findViewById(R.id.btnConectarMqtt);
        MaterialButton btnDesconectar = findViewById(R.id.btnDesconectarMqtt);
        MaterialButton btnEnviar = findViewById(R.id.btnEnviarMqtt);
        MaterialButton btnAlertaPrueba = findViewById(R.id.btnAlertaPruebaMqtt);
        MaterialButton btnLimpiar = findViewById(R.id.btnLimpiarMqtt);
        MaterialButton btnVolver = findViewById(R.id.btnVolverMqtt);

        txtBroker.setText(mqtt.getBrokerActual());
        txtTopico.setText(mqtt.getTopicoActual());

        mensajes.addAll(mqtt.getHistorialMensajes());
        if (mensajes.isEmpty()) {
            mensajes.add("Aún no se han recibido mensajes en el tópico suscrito.");
        }
        adapter = new ArrayAdapter<>(this, R.layout.item_lista_oscura, mensajes);
        lista.setAdapter(adapter);

        btnConectar.setOnClickListener(v -> mqtt.conectar(texto(txtBroker), texto(txtTopico)));
        btnDesconectar.setOnClickListener(v -> mqtt.desconectar());
        btnEnviar.setOnClickListener(v -> enviarMensajeManual());
        btnAlertaPrueba.setOnClickListener(v -> enviarAlertaPrueba());
        btnLimpiar.setOnClickListener(v -> {
            mqtt.limpiarHistorial();
            mensajes.clear();
            mensajes.add("Historial limpio. Esperando mensajes...");
            adapter.notifyDataSetChanged();
        });
        btnVolver.setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        mqtt.setListener(this);
        refrescarHistorial();
        if (mqtt.estaConectado()) {
            onEstadoCambio(true, "Conectado a " + mqtt.getBrokerActual()
                    + "\nSuscrito a: " + mqtt.getTopicoActual());
        } else {
            // Conexión automática al abrir la pantalla para facilitar la demostración en vivo
            mqtt.conectar(texto(txtBroker), texto(txtTopico));
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        mqtt.setListener(null);
    }

    private void enviarMensajeManual() {
        String msg = texto(txtMensaje);
        if (msg.isEmpty()) {
            txtMensaje.setError("Escribe un mensaje");
            return;
        }
        String topico = texto(txtTopico);
        String payload = "[" + sesion.getNombre() + "] " + msg;
        mqtt.publicar(topico, payload, (exito, detalle) -> {
            Toast.makeText(this, detalle, Toast.LENGTH_SHORT).show();
            if (exito) txtMensaje.setText("");
        });
    }

    private void enviarAlertaPrueba() {
        Producto demo = new Producto();
        demo.sku = "DEMO-001";
        demo.nombre = "Almendras Nonpareil";
        demo.stock = 2.0;
        demo.stockMinimo = 5.0;
        mqtt.publicarAlertaStockCritico(demo, "SALIDA", 3.0, "Prueba alerta stock crítico",
                (exito, detalle) -> Toast.makeText(this, detalle, Toast.LENGTH_SHORT).show());
    }

    private void refrescarHistorial() {
        List<String> actual = mqtt.getHistorialMensajes();
        if (!actual.isEmpty()) {
            mensajes.clear();
            mensajes.addAll(actual);
            adapter.notifyDataSetChanged();
        }
    }

    private String texto(TextInputEditText campo) {
        return campo.getText() == null ? "" : campo.getText().toString().trim();
    }

    @Override
    public void onEstadoCambio(boolean conectado, String detalle) {
        lblEstado.setText((conectado ? "● CONECTADO: " : "○ ") + detalle);
        lblEstado.setTextColor(conectado ? Color.parseColor("#A5D6A7") : Color.parseColor("#FFCC80"));
    }

    @Override
    public void onMensajeRecibido(String entradaFormateada) {
        if (mensajes.size() == 1 && mensajes.get(0).startsWith("Aún no se han recibido")
                || (mensajes.size() == 1 && mensajes.get(0).startsWith("Historial limpio"))) {
            mensajes.clear();
        }
        mensajes.add(0, entradaFormateada);
        adapter.notifyDataSetChanged();
    }
}
