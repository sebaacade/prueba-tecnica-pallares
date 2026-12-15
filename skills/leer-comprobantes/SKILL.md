# Skill: leer-comprobantes

**Qué hace:** lee los PDF con texto de `facturas/`, **sin IA**.

**Recibe:** la carpeta de comprobantes.

**Devuelve:** `Comprobantes`:
- **leídos**: tipo, número, fecha, CUIT emisor y receptor, moneda, tipo de cambio, neto, IVA, otros tributos y total;
- **sin leer**, con el motivo: *escaneado* (imagen o PDF sin texto: lo intenta `leer-comprobante-escaneado`), *dañado* o *formato desconocido*.

**Reglas que aplica:**
- Reconoce los 3 formatos de los proveedores: AFIP, simple (números sin separador de miles) y moderno (números en formato inglés).
- **Nunca usa el nombre del archivo** para identificar el comprobante (R02): `papelera_del_sur_FA_dic.pdf` es de Transportes del Litoral.
- Un archivo puede tener varias hojas de un comprobante (el total está en la última) o **varios comprobantes**: las páginas se agrupan por número.
- Un remito o un "documento no válido como factura" se lee pero queda marcado como no fiscal.
- Un PDF dañado no se adivina (R20).

**Control de calidad:** en cada comprobante, neto + IVA + otros tributos = total. El único que no cierra es Servicios Informáticos FA 8951, y es un error de la propia factura.
