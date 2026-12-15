package ar.com.distribuidoraandina.conciliacion.skill;

/**
 * Contrato común de todas las skills (D09).
 *
 * <p>Una skill hace una sola cosa: recibe una entrada y devuelve una salida.
 * Cada implementación es un {@code @Component} de Spring, tiene su test JUnit
 * y su contrato documentado en {@code skills/<nombre>/SKILL.md} (D10).
 *
 * @param <E> tipo de entrada
 * @param <S> tipo de salida
 */
public interface Skill<E, S> {

	/**
	 * Nombre de la skill en kebab-case (por ejemplo, "leer-banco").
	 * Es también el nombre de su carpeta en {@code skills/}.
	 */
	String nombre();

	/** Ejecuta la skill. */
	S ejecutar(E entrada);
}
