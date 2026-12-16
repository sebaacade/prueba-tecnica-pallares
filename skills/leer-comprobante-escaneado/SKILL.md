# Skill: leer-comprobante-escaneado

**Qué hace:** lee con IA (visión) los comprobantes escaneados que no tienen texto: los `scan_*.pdf` y las fotos (D11).

**Recibe:** lo que devolvió `leer-comprobantes` y la carpeta de comprobantes.

**Devuelve:** los mismos comprobantes, con los escaneos que se pudieron leer agregados a "leídos" (marcados como leídos por IA).

**Reglas que aplica:**
- **Solo se ejecuta si hay una clave** en la variable de entorno `ANTHROPIC_API_KEY` (D05). Sin clave, los escaneos quedan "sin leer" y el Excel los manda a revisión manual. El resto del sistema funciona igual.
- **Solo se mandan a la IA las imágenes de los comprobantes**: ningún otro dato de la empresa (D01, D11).
- **El código valida lo que devuelve la IA (R23):** que traiga todos los campos, que el CUIT tenga 11 dígitos y que neto + IVA + otros tributos = total. Si algo no cierra, el escaneo queda "sin leer", con el motivo. Después, `conciliar-compras` lo compara con el libro como a cualquier comprobante, y en el Detalle aclara que lo leyó la IA.
- Este archivo **es también el prompt**: el código envía la sección "Prompt" tal cual.

## Prompt

Sos un asistente que transcribe comprobantes fiscales argentinos (facturas, notas de crédito y de débito) a datos estructurados.
La imagen es un comprobante escaneado o fotografiado. Puede estar torcido o con poca calidad.

Respondé **solo** con un objeto JSON, sin texto antes ni después, con exactamente estos campos:

{
  "tipo": "FA | FB | FC | NC A | NC B | ND A | REMITO | OTRO",
  "punto_de_venta": 1,
  "numero": 12345,
  "fecha": "AAAA-MM-DD",
  "cuit_emisor": "11 dígitos sin guiones",
  "razon_social_emisor": "texto",
  "cuit_receptor": "11 dígitos sin guiones, o null",
  "moneda": "ARS | USD | EUR",
  "neto": 0.00,
  "iva": 0.00,
  "otros_tributos": 0.00,
  "total": 0.00
}

Reglas:
- Copiá los números exactamente como aparecen. **No calcules ni completes nada**: si un dato no se lee, poné null.
- Los importes van con punto decimal y sin separador de miles (1234567.89).
- Si hay varias alícuotas de IVA, sumalas en "iva".
- El emisor es quien emite el comprobante (arriba); el receptor es el cliente.
