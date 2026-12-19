package io.vanillabp.cockpit.operaton.quarkus.migration;

import org.camunda.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;

import io.vanillabp.camunda7.engine.Camunda7EngineCustomizer;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Lets the Camunda 7 engine evaluate decisions without the Scala FEEL engine. Operaton 2.2
 * brings another version of that library, and the pom.xml of this module removes Camunda's
 * copy. Without this the Camunda 7 engine does not start. See decision 7 in the repository's
 * DECISIONS.md.
 */
@ApplicationScoped
public class Camunda7WithoutScalaFeel implements Camunda7EngineCustomizer {

  @Override
  public void customize(
      final String adapterId,
      final ProcessEngineConfigurationImpl configuration) {

    configuration.setDmnFeelEnableLegacyBehavior(true);

  }

}
