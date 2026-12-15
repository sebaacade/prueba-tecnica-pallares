# Skill: leer-libro

**Qué hace:** lee `libro_compras.xlsx` y devuelve sus 4 hojas con los datos normalizados.

**Recibe:** la ruta del archivo. El mes de cierre sale de la configuración (`conciliacion.mes-de-cierre`).

**Devuelve:** `LibroCompras` con:
- **facturas** del mes (hoja con el nombre del mes, por ejemplo "Noviembre");
- **saldos anteriores** (hoja "Pendientes <mes anterior>"); el saldo se calcula como total − pagado a cuenta;
- **proveedores** (padrón);
- **cotizaciones** del dólar;
- **total informado** por el propio libro, para control;
- **problemas**: filas que no se pudieron interpretar. Nunca se descartan en silencio.

**Reglas que aplica:**
- Encuentra el encabezado por su texto ("Fecha", "CUIT"), no por número de fila, y las columnas por nombre, no por posición.
- Ignora subtotales y filas vacías; guarda el "TOTAL" para el control cruzado.
- Normaliza fechas (fecha real, texto ISO, texto dd/mm; si es ambiguo, elige la interpretación dentro del período), montos (texto con `$`, paréntesis = negativo), tipos (`FA` = `Factura A`), números (`5-16795` = `00005-00016795`) y CUITs (con o sin guiones).
- **No corrige ni completa datos**: un CUIT vacío queda vacío. Cada normalización deja un **aviso** que después se muestra en el Detalle del Excel.
- **No deduplica**: un registro duplicado se lee dos veces y lo detecta `conciliar-compras` (R19).

**Control de calidad:** la suma de los totales leídos tiene que ser igual al "TOTAL" del libro (146.389.011,45 en noviembre).
