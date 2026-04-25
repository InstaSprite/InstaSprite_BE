package org.olaz.instasprite_be;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

class InstaSpriteBeApplicationTests {

	ApplicationModules modules = ApplicationModules.of(InstaSpriteBeApplication.class);

	@Test
	void verifyModulithStructure() {
		modules.verify();
	}

	@Test
	void createModuleDocumentation() {
		new Documenter(modules)
			.writeModulesAsPlantUml()
			.writeIndividualModulesAsPlantUml();
	}

}
