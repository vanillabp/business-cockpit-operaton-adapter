package io.vanillabp.coverage;

import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import io.vanillabp.integration.test.utils.PublishedPom;
import io.vanillabp.integration.test.utils.PublishedPoms;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * Checks that a tool which only compiles our source stays off the classpath of the applications
 * which use our artifacts.
 * <p>
 * Lombok and the annotation processors of Quarkus and Spring Boot are used while javac runs.
 * Once the class file exists, they have nothing left to do. An application asked for the
 * cockpit, not for them. Every jar it did not ask for is one more thing to ship and to answer a
 * CVE report about. The scope for such a tool is {@code provided}: it puts the jar on our own
 * compile path and hands it to nobody. The section "What a POM hands an application" of the
 * AGENTS.md of this repository says the same in words. This test turns it into a gate.
 * <p>
 * A second check reads how the build is put together, from the source POMs whatever file the
 * repository publishes. Each module gets the BOM of its own platform through its parents, and
 * no module gets both. Where a module gets both, the first import wins for every library the
 * two have in common, and the module builds with versions the other platform chose. See
 * decision 22 in the Camunda 7 extension's DECISIONS.md.
 * <p>
 * The check itself is in {@link PublishedPoms} in the module 'test-utils' of the platform. Every
 * VanillaBP repository can make this mistake, and they all make it in the same way. So the rule
 * lives in one place and each repository calls it. A copy per repository drifts, and the check
 * is only worth something if it still runs in two years. This test is the caller. It names the
 * file this repository publishes and the tools of this build.
 * <p>
 * This repository publishes flattened POMs: the flatten plugin writes each module's
 * {@code .flattened-pom.xml} in the phase {@code process-resources}, and that file is what an
 * application reads. So the first check reads that file too. The test lives in the module which
 * already gates this repository as a whole, because it asks about the repository and not about
 * one module.
 * <p>
 * A third check is about the addresses in the POM of this module. Maven appends the name of
 * each module to the url and the scm addresses it inherits, and such an address opens nothing.
 * This module inherits them through two parents, like the published modules of both platforms.
 * So if the root POM stops switching the appending off, this module shows it too.
 */
@ExtendWith(SuppressOutputExtension.class)
public class PublishedPomsTest {

  /** The one address every artifact of this repository names, whichever module it is. */
  private static final String REPOSITORY = "https://github.com/vanillabp/business-cockpit-operaton-adapter";

  /**
   * The tools of this build, each as {@code groupId:artifactId}. When this repository starts to
   * use a new tool, add it here, because nothing else knows that it is a tool.
   */
  private static final Set<String> TOOLS_OF_THIS_BUILD = Set
      .of(
          "org.projectlombok:lombok",
          "io.quarkus:quarkus-extension-processor");

  @Test
  @DisplayName("no POM of this repository hands an application a tool of the build")
  public void noPomHandsAnApplicationAToolOfTheBuild() {

    PublishedPoms
        .ofTheRepositoryUnderTest(PublishedPoms.THE_FLATTENED_POM)
        .handAnApplicationNoToolOfTheBuild(TOOLS_OF_THIS_BUILD);

  }

  @Test
  @DisplayName("no module of this repository gets the BOMs of both platforms")
  public void noModuleGetsTheBomsOfBothPlatforms() {

    PublishedPoms
        .ofTheRepositoryUnderTest(PublishedPoms.THE_FLATTENED_POM)
        .onlyOnePlatformBomPerModule();

  }

  @Test
  @DisplayName("the published POM of this module names an address which opens")
  public void thePublishedPomNamesAnAddressWhichOpens() {

    PublishedPom
        .ofTheModuleUnderTest()
        .pointsAt(REPOSITORY);

  }

}
