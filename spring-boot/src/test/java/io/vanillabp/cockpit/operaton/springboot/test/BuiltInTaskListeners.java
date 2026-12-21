package io.vanillabp.cockpit.operaton.springboot.test;

import java.util.List;

import org.operaton.bpm.engine.delegate.TaskListener;
import org.operaton.bpm.engine.impl.task.TaskDefinition;

/**
 * Reads the built-in listeners of a user task for one event.
 * <p>
 * The engine answers <code>null</code> for an event without any built-in listener. This class
 * turns that into an empty list, so a test can check the listeners without a null check of its
 * own. The engine's older method gives a map of all events, but it is deprecated in some forks of
 * Operaton, and those forks are generated from these tests.
 */
final class BuiltInTaskListeners {

  private BuiltInTaskListeners() {
  }

  /**
   * @param taskDefinition The definition of a deployed user task
   * @param eventName One of the event names of {@link TaskListener}, for example
   *          {@link TaskListener#EVENTNAME_CREATE}
   * @return The built-in listeners for that event in the order the engine runs them, or an empty
   *         list if there are none
   */
  static List<TaskListener> forEvent(
      final TaskDefinition taskDefinition,
      final String eventName) {

    final var listeners = taskDefinition.getBuiltinTaskListenersForEvent(eventName);
    return listeners == null ? List.of() : listeners;

  }

}
