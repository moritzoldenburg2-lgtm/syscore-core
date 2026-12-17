package de.mts.syscore.api;

import de.mts.syscore.api.key.Key;
import de.mts.syscore.api.power.GridTopologyService;
import de.mts.syscore.api.power.VoltageTier;
import de.mts.syscore.api.tier.IPowerTier;
import de.mts.syscore.api.tier.PowerTiers;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class TierAndTopologyTest {

    @Test
    void coreTiersPt1ToPt8() {
        assertTrue(PowerTiers.values().size() >= 8);
        assertEquals(1, PowerTiers.PT1.tierLevel());
        assertEquals("PT1", PowerTiers.PT1.code());
        assertEquals(15_000L, PowerTiers.PT1.nominalWatts());
        assertEquals(VoltageTier.AC_230V, PowerTiers.PT1.defaultVoltage());
        assertEquals(VoltageTier.EHV_380KV, PowerTiers.PT8.defaultVoltage());
        assertEquals(1_000_000_000L, PowerTiers.PT8.nominalWatts());
        for (IPowerTier t : new IPowerTier[]{PowerTiers.PT2, PowerTiers.PT5, PowerTiers.PT8}) {
            assertTrue(t.isHeavyVariant(), t.code());
        }
        for (IPowerTier t : new IPowerTier[]{PowerTiers.PT1, PowerTiers.PT3, PowerTiers.PT4, PowerTiers.PT6, PowerTiers.PT7}) {
            assertFalse(t.isHeavyVariant(), t.code());
        }
        assertSame(PowerTiers.PT3, PowerTiers.byCode("PT3").orElseThrow());
        assertSame(PowerTiers.PT4, PowerTiers.byLevel(4).orElseThrow());
    }

    @Test
    void addonTiersStartAtPt9() {
        IPowerTier core = PowerTiers.PT1;
        IPowerTier fake = new IPowerTier() {
            public int tierLevel() { return 1; }
            public String code() { return "X"; }
            public int coreTechTier() { return 1; }
            public boolean isHeavyVariant() { return false; }
            public long nominalWatts() { return 1; }
            public VoltageTier defaultVoltage() { return VoltageTier.AC_230V; }
            public int frameAccentColorRgb() { return 0; }
        };
        assertThrows(IllegalArgumentException.class, () -> PowerTiers.register(fake));
        assertNotNull(core);
    }

    @Test
    void topologyRecomputesOnlyAfterMarkDirty() {
        GridTopologyService svc = new GridTopologyService();
        AtomicInteger calls = new AtomicInteger();
        Key route = Key.core("route_a");
        String a = svc.route("overworld", MediumType.POWER, route, () -> "r" + calls.incrementAndGet());
        String b = svc.route("overworld", MediumType.POWER, route, () -> "r" + calls.incrementAndGet());
        assertEquals(a, b);
        assertEquals(1, svc.recomputationCount());
        svc.markDirty("overworld", MediumType.POWER);
        assertEquals(1, svc.version("overworld", MediumType.POWER));
        String c = svc.route("overworld", MediumType.POWER, route, () -> "r" + calls.incrementAndGet());
        assertNotEquals(a, c);
        assertEquals(2, svc.recomputationCount());
        // other dimension unaffected
        svc.route("nether", MediumType.POWER, route, () -> "n");
        svc.markDirty("overworld", MediumType.POWER);
        svc.route("nether", MediumType.POWER, route, () -> "n2");
        assertEquals(3, svc.recomputationCount());
    }
}
