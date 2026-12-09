# Pruebas para la presentación

La pauta 3.4 pide mostrar pruebas de unidad, integración, usabilidad y rendimiento. El proyecto cubre esos cuatro tipos:

| Tipo | Pruebas | Evidencia que se puede mostrar |
|---|---|---|
| Unidad | `ProductoUnitTest`, `DBHelperUnitTest`, `ProveedorUnitTest` | Límites de stock, conversión kg/gramos, hash de credenciales, formato de RUT y teléfono. |
| Integración | `BodegaIntegracionTest`, `InventarioDatabaseTest` | Operaciones reales contra SQLite: productos, movimientos, ventas, usuarios, códigos de barras, sucursales y migraciones. |
| Usabilidad | `ProductoUsabilidadTest`, `UbicacionUiTest` | Creación y edición desde formularios, validación visible, stock bloqueado al editar y permisos según rol. |
| Rendimiento | `RendimientoInventarioTest` | Búsqueda de inventario con 200 productos; registra el promedio de 10 consultas y exige menos de 2 segundos. |

## Ejecutar

En Android Studio, ejecutar las pruebas unitarias desde `app/src/test` y las pruebas del dispositivo desde `app/src/androidTest`. Para las instrumentadas se requiere un emulador o teléfono conectado.

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat connectedDebugAndroidTest
```

Para la captura de rendimiento, buscar `RendimientoInventarioTest` en los resultados de instrumentación. El promedio también aparece en Logcat con la etiqueta `RendimientoInventario`.
