package de.mts.syscore.core.power;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Zero-Tick generation-counted priority queue for delayed breaker trips, load shedding,
 * transformer thermal lockouts, and converter overload lockouts (ported from Syscore-unfinished-).
 */
public final class ScheduledGridEventQueue {

    public enum EventKind {
        BREAKER_TRIP,
        LVD_SHED_P4,
        LVD_SHED_P3,
        TRANSFORMER_LOCKOUT,
        CONVERTER_LOCKOUT,
        GIS_GAS_LOCKOUT
    }

    public record TargetKey(long nodePos, int subId, EventKind kind) {
    }

    public record GridEvent(long triggerTick, long nodePos, int subId, EventKind kind, int generation)
            implements Comparable<GridEvent> {
        @Override
        public int compareTo(GridEvent o) {
            int cmp = Long.compare(this.triggerTick, o.triggerTick);
            if (cmp != 0) return cmp;
            cmp = Integer.compare(this.kind.ordinal(), o.kind.ordinal());
            if (cmp != 0) return cmp;
            return Long.compare(this.nodePos, o.nodePos);
        }
    }

    private final PriorityQueue<GridEvent> heap = new PriorityQueue<>();
    private final Map<TargetKey, Integer> generations = new HashMap<>();
    private final Map<TargetKey, Long> activeDeadlines = new HashMap<>();

    public void scheduleIfAbsent(long triggerTick, long nodePos, int subId, EventKind kind) {
        TargetKey key = new TargetKey(nodePos, subId, kind);
        Long existing = activeDeadlines.get(key);
        if (existing != null && existing <= triggerTick) {
            return;
        }
        int gen = generations.getOrDefault(key, 0) + 1;
        generations.put(key, gen);
        activeDeadlines.put(key, triggerTick);
        heap.add(new GridEvent(triggerTick, nodePos, subId, kind, gen));
    }

    public void cancel(long nodePos, int subId, EventKind kind) {
        TargetKey key = new TargetKey(nodePos, subId, kind);
        if (activeDeadlines.remove(key) != null) {
            generations.put(key, generations.getOrDefault(key, 0) + 1);
        }
    }

    public void cancelAllAtNode(long nodePos) {
        List<TargetKey> toRemove = new ArrayList<>();
        for (TargetKey key : activeDeadlines.keySet()) {
            if (key.nodePos() == nodePos) {
                toRemove.add(key);
            }
        }
        for (TargetKey key : toRemove) {
            activeDeadlines.remove(key);
            generations.put(key, generations.getOrDefault(key, 0) + 1);
        }
    }

    public boolean hasActiveEvent(long nodePos, EventKind kind) {
        for (TargetKey key : activeDeadlines.keySet()) {
            if (key.nodePos() == nodePos && key.kind() == kind) {
                return true;
            }
        }
        return false;
    }

    public boolean isEmpty() {
        return activeDeadlines.isEmpty();
    }

    public long nextTriggerTick() {
        while (!heap.isEmpty()) {
            GridEvent head = heap.peek();
            TargetKey key = new TargetKey(head.nodePos(), head.subId(), head.kind());
            Integer currentGen = generations.get(key);
            if (currentGen == null || currentGen != head.generation()) {
                heap.poll();
            } else {
                return head.triggerTick();
            }
        }
        return Long.MAX_VALUE;
    }

    public List<GridEvent> pollDueEvents(long currentTick) {
        List<GridEvent> due = new ArrayList<>();
        while (!heap.isEmpty()) {
            GridEvent head = heap.peek();
            if (head.triggerTick() > currentTick) {
                break;
            }
            heap.poll();
            TargetKey key = new TargetKey(head.nodePos(), head.subId(), head.kind());
            Integer currentGen = generations.get(key);
            if (currentGen != null && currentGen == head.generation() && activeDeadlines.remove(key) != null) {
                due.add(head);
            }
        }
        return due;
    }
}
