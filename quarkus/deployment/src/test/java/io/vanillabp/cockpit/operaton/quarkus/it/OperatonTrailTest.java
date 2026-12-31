package io.vanillabp.cockpit.operaton.quarkus.it;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.operaton.bpm.engine.ProcessEngine;

import io.quarkus.test.QuarkusExtensionTest;
import io.vanillabp.cockpit.extension.test.support.CockpitServer;
import io.vanillabp.cockpit.extension.test.support.WhatVanillaBpLogged;
import io.vanillabp.integration.extension.spi.resolver.TaskDeliveryLogResolver;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;
import io.vanillabp.operaton.quarkus.runtime.OperatonQuarkusEngineRegistry;
import jakarta.inject.Inject;
import jakarta.transaction.UserTransaction;

/**
 * With DEBUG on <code>io.vanillabp.trail</code> a reader follows a report from the engine to the
 * cockpit on Quarkus: the event of the engine, the questions to it, and everything the
 * neutral half does. Nothing louder than DEBUG is written meanwhile, and no line holds a value of the
 * workflow aggregate, a text of the report or the reason of a deletion.
 */
@ExtendWith(SuppressOutputExtension.class)
@SuppressOutputExtension.SuppressBackgroundOutput
public class OperatonTrailTest {

  @RegisterExtension
  static final QuarkusExtensionTest extensionTest = TestApplication
      .forTestClass(OperatonTrailTest.class, "business-cockpit.yaml")
      .overrideConfigKey("quarkus.log.category.\"io.vanillabp\".level", "DEBUG")
      .overrideRuntimeConfigKey("vanillabp.cockpit.rest.base-url", CockpitServer.baseUrl());

  @Inject
  TestWorkflowService workflowService;

  @Inject
  OperatonQuarkusEngineRegistry engines;

  @Inject
  TaskDeliveryLogResolver deliveryLogs;

  @Inject
  UserTransaction transaction;

  private ProcessEngine engine() {

    return engines.engineFor("c7").getProcessEngine();

  }

  private void inATransaction(
      final Runnable work) throws Exception {

    transaction.begin();
    try {
      work.run();
      transaction.commit();
    } catch (final RuntimeException e) {
      transaction.rollback();
      throw e;
    }

  }

  private TestAggregate aStartedWorkflow() throws Exception {

    transaction.begin();
    final var aggregate = new TestAggregate();
    aggregate.setCustomer("Theodora Dix");
    final var started = workflowService.processes().startWorkflow(aggregate);
    transaction.commit();
    return started;

  }

  /** A customer, a title and the reason of a person. None of them may be in a line. */
  private static final List<String> WHAT_NOBODY_MAY_READ = List
      .of("Theodora Dix", "Approve the order", "she withdrew it");

  private WhatVanillaBpLogged log;

  @BeforeEach
  public void readTheLog() {

    CockpitServer.forgetRequests();
    log = WhatVanillaBpLogged.onQuarkus();

  }

  @AfterEach
  public void nothingIsLouderThanDebugAndNobodyIsNamed() {

    log.close();
    // the lines of the adapter are tested where they are written
    assertEquals(List.of(), log.louderThanDebugFrom("io.vanillabp.cockpit"));
    WHAT_NOBODY_MAY_READ
        .forEach(text -> assertFalse(log.everything().toString().contains(text), log.everything().toString()));

  }

  private static String about(
      final TestAggregate aggregate) {

    return "workflow.aggregate.id=%s".formatted(aggregate.getId());

  }

  private List<String> stepsOf(
      final TestAggregate aggregate,
      final String operation) {

    return log
        .trailAbout(about(aggregate))
        .stream()
        .filter(line -> line.contains("action=businesscockpit:%s".formatted(operation)))
        .map(line -> line.substring(0, line.indexOf(':')))
        .toList();

  }

  private void awaitReports(
      final TestAggregate aggregate,
      final String operation,
      final int howMany) {

    final var giveUpAt = System.currentTimeMillis() + 30000;
    while (stepsOf(aggregate, operation).stream().filter("ACCEPTED_BY_COCKPIT"::equals).count() < howMany) {
      assertTrue(
          System.currentTimeMillis() < giveUpAt, () -> "Not every report arrived: %s".formatted(log
              .trailAbout(about(aggregate))));
      sleep();
    }

  }

  @Test
  @DisplayName("The event of a user task is followed from the engine to the cockpit and back to the engine")
  public void theEventsOfAStart() throws Exception {

    final var aggregate = aStartedWorkflow();
    awaitReports(aggregate, "PUBLISH_USER_TASK_EVENT", 1);
    awaitReports(aggregate, "PUBLISH_WORKFLOW_EVENT", 1);

    assertEquals(
        List
            .of(
                "RECEIVED_FROM_BPMS", "ASKING_DETAILS_PROVIDER", "DETAILS_PROVIDER_ANSWERED", "REPORT_BUILT",
                "PLANNED_IN_OUTBOX", "HANDED_BACK_TO_BPMS",
                "DISPATCHED_FROM_OUTBOX", "SENDING_TO_COCKPIT", "ACCEPTED_BY_COCKPIT"),
        stepsOf(aggregate, "PUBLISH_USER_TASK_EVENT"));
    final var received = log.trailAbout("task listener event 'create' of 'Approve'").getFirst();
    List
        .of(
            about(aggregate), "adapter=c7", "workflow.module=c7-cockpit", "bpmn.process=CockpitProcess",
            "workflow.id=", "task.id=", "task.definition=")
        .forEach(value -> assertTrue(received.contains(value), "'%s' is missing in: %s".formatted(value, received)));
    assertEquals(
        "RECEIVED_FROM_BPMS", stepsOf(aggregate, "PUBLISH_WORKFLOW_EVENT").getFirst(),
        "the history event of the start");

  }

  @Test
  @DisplayName("A question of the application to the engine and its answer are in the trail")
  public void aQuestionToTheEngine() throws Exception {

    final var aggregate = aStartedWorkflow();
    awaitReports(aggregate, "PUBLISH_USER_TASK_EVENT", 1);
    awaitReports(aggregate, "PUBLISH_WORKFLOW_EVENT", 1);
    log.forget();

    inATransaction(() -> workflowService.businessCockpit().aggregateChanged(aggregate));
    awaitReports(aggregate, "PUBLISH_WORKFLOW_EVENT", 1);

    assertEquals(
        List
            .of(
                "CALLED_BY_APPLICATION", "CALLING_BPMS", "BPMS_ANSWERED",
                "CALLING_BPMS", "BPMS_ANSWERED", "ASKING_DETAILS_PROVIDER", "DETAILS_PROVIDER_ANSWERED",
                "REPORT_BUILT", "PLANNED_IN_OUTBOX",
                "DISPATCHED_FROM_OUTBOX", "SENDING_TO_COCKPIT", "ACCEPTED_BY_COCKPIT"),
        stepsOf(aggregate, "PUBLISH_WORKFLOW_EVENT"));
    assertTrue(
        log.trailAbout("BPMS_ANSWERED").getFirst().contains(workflowIdOf(aggregate)),
        log.trailAbout("BPMS_ANSWERED").getFirst());

    log.forget();
    final var userTaskId = userTaskIdOf(aggregate);
    inATransaction(() -> workflowService.businessCockpit().aggregateChanged(aggregate, userTaskId));
    awaitReports(aggregate, "PUBLISH_USER_TASK_EVENT", 1);
    inATransaction(() -> workflowService.businessCockpit().getUserTask(aggregate, userTaskId));
    assertEquals(
        List
            .of(
                "CALLED_BY_APPLICATION", "CALLING_BPMS", "BPMS_ANSWERED", "CALLING_BPMS", "BPMS_ANSWERED",
                "ASKING_DETAILS_PROVIDER", "DETAILS_PROVIDER_ANSWERED"),
        stepsOf(aggregate, "READ_USER_TASK"));

  }

  @Test
  @DisplayName("The end of a workflow is told to VanillaBP, whether it completes or somebody deletes it")
  public void theEndIsToldToVanillaBp() throws Exception {

    final var completed = aStartedWorkflow();
    assertNull(endWrittenDownFor(completed), "the workflow still runs");
    engine().getTaskService().complete(userTaskIdOf(completed));
    // the engine leaves the user task in a job of its own, and the workflow ends there
    awaited(() -> endWrittenDownFor(completed), "end of the completed workflow");
    assertTrue(stepsOf(completed, "PUBLISH_WORKFLOW_EVENT").contains("WORKFLOW_END_TOLD"));

    final var deleted = aStartedWorkflow();
    engine().getRuntimeService().deleteProcessInstance(workflowIdOf(deleted), "she withdrew it");
    awaited(() -> endWrittenDownFor(deleted), "end of the deleted workflow");
    awaitReports(deleted, "PUBLISH_WORKFLOW_EVENT", 2);

  }

  @Test
  @DisplayName("A suspension is followed for the workflow and for its open user task")
  public void aSuspension() throws Exception {

    final var aggregate = aStartedWorkflow();
    userTaskIdOf(aggregate);
    awaitReports(aggregate, "PUBLISH_USER_TASK_EVENT", 1);
    awaitReports(aggregate, "PUBLISH_WORKFLOW_EVENT", 1);
    log.forget();

    engine().getRuntimeService().suspendProcessInstanceById(workflowIdOf(aggregate));
    awaitReports(aggregate, "PUBLISH_USER_TASK_EVENT", 1);
    awaitReports(aggregate, "PUBLISH_WORKFLOW_EVENT", 1);

    for (final var operation : List.of("PUBLISH_USER_TASK_EVENT", "PUBLISH_WORKFLOW_EVENT")) {
      assertEquals(
          List
              .of(
                  "RECEIVED_FROM_BPMS", "REPORT_BUILT", "PLANNED_IN_OUTBOX", "HANDED_BACK_TO_BPMS",
                  "DISPATCHED_FROM_OUTBOX", "SENDING_TO_COCKPIT", "ACCEPTED_BY_COCKPIT"),
          stepsOf(aggregate, operation));
    }

  }

  private Instant endWrittenDownFor(
      final TestAggregate aggregate) {

    return awaited(
        () -> deliveryLogs
            .resolveFor(TestAggregate.class)
            .workflowStartOf("c7-cockpit", TestWorkflowService.BPMN_PROCESS_ID, String.valueOf(aggregate.getId()))
            .orElse(null),
        "row about the start")
        .taskClosedAt();

  }

  private String userTaskIdOf(
      final TestAggregate aggregate) {

    return awaited(
        () -> engine()
            .getTaskService()
            .createTaskQuery()
            .processInstanceBusinessKey(String.valueOf(aggregate.getId()))
            .singleResult(),
        "user task")
        .getId();

  }

  private String workflowIdOf(
      final TestAggregate aggregate) {

    return awaited(
        () -> engine()
            .getHistoryService()
            .createHistoricProcessInstanceQuery()
            .processInstanceBusinessKey(String.valueOf(aggregate.getId()))
            .singleResult(),
        "workflow")
        .getId();

  }

  private static <T> T awaited(
      final Supplier<T> query,
      final String what) {

    final var giveUpAt = System.currentTimeMillis() + 30000;
    while (System.currentTimeMillis() < giveUpAt) {
      final var found = query.get();
      if (found != null) {
        return found;
      }
      sleep();
    }
    throw new AssertionError("The %s never appeared".formatted(what));

  }

  private static void sleep() {

    try {
      Thread.sleep(50);
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while waiting", e);
    }

  }

}
