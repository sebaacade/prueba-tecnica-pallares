# Skill: conciliar-compras

**Qué hace:** responde la **pregunta 1**: ¿el libro de compras coincide con los comprobantes? En las dos direcciones (R01).

**Recibe:** el libro y los comprobantes leídos (PDF y, si hay clave, escaneos leídos por IA).

**Devuelve:** `ResultadoCompras`:
- para cada registro del libro, "¿Coincide con el comprobante?" y el detalle de cada diferencia;
- los comprobantes que no están en el libro, clasificados: falta registrarlo (R21), es de otro mes (R22), está a nombre de otra empresa, es un remito o es una copia;
- los comprobantes sin registrar que pueden estar pagados (los usa `conciliar-pagos`);
- los casos "Para revisar".

**Reglas que aplica:**
- Busca el comprobante por **CUIT del emisor + número** (R02), nunca por el nombre del archivo. Si no aparece, prueba con otro punto de venta e informa la diferencia.
- Compara CUIT (R17), tipo, fecha, neto, IVA, percepciones y total (R04). Diferencias menores a la tolerancia son centavos (R10).
- Factura B o C con IVA computado (R18). Comprobante de otro período (R22). Registro duplicado (R19).
- Moneda extranjera: el tipo de cambio tiene que ser el de la factura o el BNA vendedor del día (o el día hábil anterior); sin cotización, no se puede verificar (R16).
- Si la factura del proveedor no suma (neto + IVA ≠ total), lo avisa.
- Sin comprobante: lo dice, y aclara si puede ser un escaneo sin leer o un archivo dañado (R20).
