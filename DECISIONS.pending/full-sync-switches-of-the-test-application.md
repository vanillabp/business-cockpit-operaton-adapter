# The test application allows the full sync only where the check reads it

**Status:** decided, 2026-12-20. It follows decision 18 of the Camunda 8 cockpit adapter
(`vanillabp/business-cockpit-camunda8-adapter`, its `DECISIONS.md`, "The test application sends
the BPMS only what a model reads"). No entry of this log is superseded. The entry gets its number
when it moves into `DECISIONS.md`.

A workflow whose aggregate holds nothing back shares every value with the BPMS. VanillaBP refuses
to start it unless the workflow says `allow-full-sync-with-bpms: true`. The check skips two cases:
an aggregate which holds a value back with `@NoSyncWithBPMS`, and a secondary process of a
workflow service. For a secondary process the permission is never read, because that process runs
on the workflow of the primary one.

The test applications are read as examples, and people copy them. So a line which has no effect
is either removed or explained:

- The lines on the secondary processes are removed. In the Spring Boot test application these
  were `MultiInstanceProcess`, `NoFormKeyProcess` and `ExpressionFormKeyProcess` of
  `TestWorkflowService`, and `CalledStepProcess` of `CaseCallingWorkflowService`. In the Quarkus
  test configurations it was `MultiInstanceProcess`.
- The line on `CockpitProcess` in the Spring Boot test application stays, as in Camunda 8.
  `TestAggregate` holds back `version`, so the line has no effect there today. But the permission
  is not inherited, and the workflow needs it once the aggregate no longer holds anything back.
- All other lines have an effect: their aggregates hold nothing back, and they belong to primary
  processes.

The `signers` list is still declared under `declared-aggregate-values` and sent to the BPMS, unlike
in Camunda 8. Here a multi-instance task reads it through `camunda:collection="${signers}"`.

The reasoning is written where a reader meets it, so no source cites a number for it:

- `spring-boot/src/test/java/io/vanillabp/cockpit/operaton/springboot/test/TestAggregate.java`,
  class javadoc
- `quarkus/deployment/src/test/java/io/vanillabp/cockpit/operaton/quarkus/it/TestAggregate.java`,
  class javadoc

