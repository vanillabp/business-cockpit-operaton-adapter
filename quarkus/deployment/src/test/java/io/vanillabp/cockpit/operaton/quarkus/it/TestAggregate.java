package io.vanillabp.cockpit.operaton.quarkus.it;

import java.util.List;

/**
 * The business case of the test: what the workflow is about.
 * <p>
 * {@code signers} is sent to the BPMS because a model reads it: the multi-instance task of
 * {@code MultiInstanceProcess} loops over that list. Only a boolean and a text mean the same in
 * every expression language. So a list is only sent after it is declared under
 * {@code declared-aggregate-values}. The configuration of this test application declares it for
 * every workflow.
 * <p>
 * Nothing of this aggregate is held back from the BPMS, so it shares everything. VanillaBP refuses
 * to start such a workflow unless it says {@code allow-full-sync-with-bpms: true}. That is why the
 * configuration has this line for {@code CockpitProcess}. The secondary processes of
 * {@link TestWorkflowService} carry no such line, because VanillaBP never reads the permission for
 * a secondary process: it runs on the workflow of the primary one.
 */
public class TestAggregate {

  private Long id;

  private String customer;

  private String note;

  private List<String> signers;

  public Long getId() {

    return id;

  }

  public void setId(
      final Long id) {

    this.id = id;

  }

  public String getCustomer() {

    return customer;

  }

  public void setCustomer(
      final String customer) {

    this.customer = customer;

  }

  public List<String> getSigners() {

    return signers;

  }

  public void setSigners(
      final List<String> signers) {

    this.signers = signers;

  }

  public String getNote() {

    return note;

  }

  public void setNote(
      final String note) {

    this.note = note;

  }

}
