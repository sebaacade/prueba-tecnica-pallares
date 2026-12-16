# A05: Skill leer-banco ✅

**Objetivo:** devolver movimientos bancarios limpios de las dos cuentas (ARS y USD), clasificados.

**Lee antes:** `../03-DATOS.md` § 3.

**Entrada:** ruta del xlsx. **Salida:** lista de `MovimientoBanco` (fecha, concepto completo, referencia, débito/crédito, cuenta, moneda, tipo).

**Casos difíciles que tiene que cubrir:**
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

**Resultado (2026-12-15):** `LeerBancoSkill`. Lee 2.902 movimientos de las 2 cuentas, sin problemas; 85 son posibles pagos a proveedores. **El saldo de las 2 cuentas cierra al centavo** (saldo inicial + créditos − débitos = saldo final), lo que prueba que no se perdió ni se duplicó ninguna fila al unir las filas partidas y saltear los encabezados repetidos.
- Se verificó que ningún débito quedara sin clasificar, y que los débitos automáticos (Edenor, Telefónica) no sean proveedores del libro.
- Hallazgo: un "IMP. LEY 25413 S/DEBITOS" de $0 viene en la columna Crédito (fila 228); por eso los impuestos se clasifican por el concepto.
