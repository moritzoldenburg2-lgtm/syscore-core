package de.mts.syscore.api;

import de.mts.syscore.api.key.Key;
import de.mts.syscore.api.multiblock.MultiblockBlueprintRegistry;
import de.mts.syscore.api.power.VoltageTier;
import de.mts.syscore.api.sched.EventScheduler;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ApiFreezeTest {

    @Test
    void kernelIsFreeOfMinecraftImports() throws IOException {
        Path root = Path.of("src/main/java/de/mts/syscore/core");
        try (Stream<Path> files = Files.walk(root)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String src = Files.readString(p);
                assertFalse(src.contains("import net.minecraft.") || src.contains("import net.neoforged."), p.toString());
            }
        }
    }

    @Test
    void voltageTierHasSevenConstants() {
        assertEquals(7, VoltageTier.values().length);
    }

    @Test
    void openTypesAreIdempotentAndExtensible() {
        MaterialForm a = MaterialForm.register(Key.core("foam"));
        assertSame(a, MaterialForm.register(Key.core("foam")));
        assertTrue(MaterialForm.values().contains(a));
        assertSame(MaterialForm.DUST, MaterialForm.valueOf("dust"));
    }

    @Test
    void schedulerIsDeterministicAndCancellable() {
        EventScheduler<String> s = new EventScheduler<>();
        Key k = Key.core("trip");
        s.schedule(10, 1L, 0, k, "b");
        s.schedule(5, 2L, 0, k, "a");
        s.schedule(20, 3L, 0, k, "c");
        assertTrue(s.cancel(3L, 0, k));
        List<EventScheduler.ScheduledEvent<String>> due = s.pollDue(10);
        assertEquals(List.of("a", "b"), due.stream().map(EventScheduler.ScheduledEvent::payload).toList());
        assertEquals(0, s.pendingCount());
    }

    @Test
    void blueprintRegistryFreezes() {
        MultiblockBlueprintRegistry r = new MultiblockBlueprintRegistry();
        r.freeze();
        assertTrue(r.isFrozen());
        assertTrue(r.all().isEmpty());
    }
}
