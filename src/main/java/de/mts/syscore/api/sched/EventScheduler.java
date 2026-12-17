package de.mts.syscore.api.sched;

import de.mts.syscore.api.key.Key;
import de.mts.syscore.api.ApiStatus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * Deterministic, generation-counted scheduler for delayed network events (breaker trips, lockouts, back-off
 * retries, ...). Pure Java: add-ons drive it from a single server tick hook, no per-BlockEntity ticking needed.
 *
 * <p>A <em>target</em> is {@code (nodePos, subId, kind)}; at most one pending event exists per target.
 * Re-scheduling or cancelling bumps the target's generation so stale heap entries are skipped when polled.
 * Due events are returned ordered by {@code (triggerTick, kind, nodePos, subId, sequence)}.
 *
 * @param <P> payload type carried by the events (may be {@link Void} when unused)
 */
@ApiStatus.Stable
public final class EventScheduler<P> {

    public record Target(long nodePos, int subId, Key kind) {
        public Target {
            Objects.requireNonNull(kind, "kind");
        }
    }

    public record ScheduledEvent<P>(long triggerTick, long sequence, Target target, int generation, P payload) {
        public long nodePos() {
            return target.nodePos();
        }

        public int subId() {
            return target.subId();
        }

        public Key kind() {
            return target.kind();
        }
    }

    private final PriorityQueue<ScheduledEvent<P>> heap = new PriorityQueue<>(
            Comparator.<ScheduledEvent<P>>comparingLong(ScheduledEvent::triggerTick)
                    .thenComparing(e -> e.target().kind())
                    .thenComparingLong(e -> e.target().nodePos())
                    .thenComparingInt(e -> e.target().subId())
                    .thenComparingLong(ScheduledEvent::sequence));
    private final Map<Target, Integer> generations = new HashMap<>();
    private final Map<Target, Long> deadlines = new HashMap<>();
    private long sequence;

    /** Schedules (or replaces) the pending event of the target. */
    public void schedule(long triggerTick, long nodePos, int subId, Key kind, P payload) {
        Target target = new Target(nodePos, subId, kind);
        int generation = generations.merge(target, 1, Integer::sum);
        deadlines.put(target, triggerTick);
        heap.add(new ScheduledEvent<>(triggerTick, sequence++, target, generation, payload));
    }

    /** Schedules only if no pending event exists or the new deadline is earlier. Returns true when scheduled. */
    public boolean scheduleIfEarlier(long triggerTick, long nodePos, int subId, Key kind, P payload) {
        Long existing = deadlines.get(new Target(nodePos, subId, kind));
        if (existing != null && existing <= triggerTick) {
            return false;
        }
        schedule(triggerTick, nodePos, subId, kind, payload);
        return true;
    }

    /** Schedules only if the target has no pending event. */
    public boolean scheduleIfAbsent(long triggerTick, long nodePos, int subId, Key kind, P payload) {
        if (deadlines.containsKey(new Target(nodePos, subId, kind))) {
            return false;
        }
        schedule(triggerTick, nodePos, subId, kind, payload);
        return true;
    }

    /** Schedules a retry using {@link Backoff#delayTicks(int, long, long)} relative to {@code nowTick}. */
    public long scheduleWithBackoff(long nowTick, int attempt, long baseTicks, long maxTicks,
                                    long nodePos, int subId, Key kind, P payload) {
        long trigger = nowTick + Backoff.delayTicks(attempt, baseTicks, maxTicks);
        schedule(trigger, nodePos, subId, kind, payload);
        return trigger;
    }

    /** Cancels the pending event of the target. Returns true if one was pending. */
    public boolean cancel(long nodePos, int subId, Key kind) {
        Target target = new Target(nodePos, subId, kind);
        if (deadlines.remove(target) == null) {
            return false;
        }
        generations.merge(target, 1, Integer::sum);
        return true;
    }

    /** Cancels every pending event of a node (e.g. block removed). Returns the number of cancelled events. */
    public int cancelAll(long nodePos) {
        List<Target> hit = new ArrayList<>();
        for (Target t : deadlines.keySet()) {
            if (t.nodePos() == nodePos) {
                hit.add(t);
            }
        }
        for (Target t : hit) {
            deadlines.remove(t);
            generations.merge(t, 1, Integer::sum);
        }
        return hit.size();
    }

    public boolean isScheduled(long nodePos, int subId, Key kind) {
        return deadlines.containsKey(new Target(nodePos, subId, kind));
    }

    /** Pending deadline of the target, or {@code -1} if none. */
    public long deadlineOf(long nodePos, int subId, Key kind) {
        return deadlines.getOrDefault(new Target(nodePos, subId, kind), -1L);
    }

    public int pendingCount() {
        return deadlines.size();
    }

    /** Removes and returns all events due at {@code nowTick}, in deterministic order. */
    public List<ScheduledEvent<P>> pollDue(long nowTick) {
        List<ScheduledEvent<P>> due = new ArrayList<>();
        while (!heap.isEmpty() && heap.peek().triggerTick() <= nowTick) {
            ScheduledEvent<P> event = heap.poll();
            Integer current = generations.get(event.target());
            if (current == null || current != event.generation() || !deadlines.containsKey(event.target())) {
                continue; // stale (re-scheduled or cancelled)
            }
            deadlines.remove(event.target());
            due.add(event);
        }
        return due;
    }

    public void clear() {
        heap.clear();
        generations.clear();
        deadlines.clear();
    }
}
