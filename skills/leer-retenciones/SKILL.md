# Skill: leer-retenciones

**Qué hace:** lee `retenciones_practicadas.csv`.

**Recibe:** la ruta del archivo.

**Devuelve:** una lista de `Retencion` (fecha, certificado, CUIT, impuesto, base imponible, alícuota, importe y comprobante).

**Reglas que aplica:**
- El archivo está en **ISO-8859-1 (Latin-1)**, no en UTF-8; separado por `;`; números con coma decimal y punto de miles.
- Si el comprobante viene vacío, queda vacío: **no se adivina**. Lo resuelve `conciliar-pagos` con la regla R07.
- No verifica el cálculo de la retención: eso es la regla R06, en `conciliar-pagos`.
