# A05: Skill leer-banco ⬜

**Objetivo:** devolver movimientos bancarios limpios de las dos cuentas (ARS y USD), clasificados.

**Lee antes:** `../03-DATOS.md` § 3.

**Entrada:** ruta del xlsx. **Salida:** lista de `MovimientoBanco` (fecha, concepto completo, referencia, débito/crédito, cuenta, moneda, tipo).

**Trampas que tiene que cubrir:**
- Encabezado en la fila 7; ignorar SALDO ANTERIOR, encabezados repetidos y SALDO TRANSPORTADO.
- **Filas partidas**: una fila sin fecha ni importes continúa el concepto de la anterior → unir.
- Clasificar débitos: pago a proveedor (5 formatos), impuesto, comisión, sueldos, plazo fijo, débito automático de servicio.
- Extraer del concepto: CUIT (TRF INMEDIATA), alias (PAGO PROVEEDORES), nombre truncado (TRANSF. ENVIADA / DEB. TRANSF), n° de cheque.
- Extraer de Referencia: `FC <nro>` u `OP-<n>`.
- Detectar la devolución "TRANSF. RECHAZADA … OP <n>" y vincularla con el débito original por número de operación.
- Hoja USD: otro formato (fecha texto `dd/mm/yy`, importe con signo).
- **Los créditos de clientes se descartan** (no son parte del problema), pero se cuentan en el log.

**Tests:** filas partidas unidas; cada formato de débito clasificado; caso C15 (rechazo vinculado); que el saldo final recalculado coincida con el del extracto (control cruzado).

**Terminada cuando:** tests verdes + `skills/leer-banco/SKILL.md`.
