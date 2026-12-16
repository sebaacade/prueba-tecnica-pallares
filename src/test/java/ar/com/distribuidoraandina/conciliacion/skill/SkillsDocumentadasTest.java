package ar.com.distribuidoraandina.conciliacion.skill;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Docs as code (D10): toda skill tiene que tener su contrato en
 * {@code skills/<nombre>/SKILL.md}. Si alguien agrega una skill sin documentarla,
 * este test falla y el build se rompe.
 */
@SpringBootTest(properties = "conciliacion.ejecutar=false")
class SkillsDocumentadasTest {

	// ObjectProvider en vez de List: así el test también funciona cuando todavía no hay skills.
	@Autowired
	private ObjectProvider<Skill<?, ?>> proveedorDeSkills;

	private List<Skill<?, ?>> skills;

	@BeforeEach
	void cargarSkills() {
		skills = proveedorDeSkills.orderedStream().toList();
	}

	@Test
	void cadaSkillTieneSuSkillMd() {
		assertThat(skills).allSatisfy(skill ->
				assertThat(Path.of("skills", skill.nombre(), "SKILL.md"))
						.as("Falta el contrato de la skill '%s'", skill.nombre())
						.exists());
	}

	@Test
	void elNombreDeCadaSkillEstaEnKebabCase() {
		assertThat(skills).allSatisfy(skill ->
				assertThat(skill.nombre())
						.as("El nombre de la skill tiene que ser kebab-case, por ejemplo 'leer-banco'")
						.matches("[a-z]+(-[a-z]+)*"));
	}

	@Test
	void laCarpetaSkillsTieneSuIndice() {
		assertThat(Files.exists(Path.of("skills", "README.md"))).isTrue();
	}
}
