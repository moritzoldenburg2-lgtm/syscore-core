package de.mts.syscore.platform.audio;

import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.platform.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/**
 * Event-driven audio hook for SysCore machine state transitions and frequency-scaled pitch.
 */
public final class MachineAudioHook {

    private MachineAudioHook() {
    }

    public static float computeFrequencyPitch(double frequencyHz) {
        return Math.clamp((float) (frequencyHz / 50.0), 0.5f, 1.8f);
    }

    public static void onStateTransition(
            Level level,
            BlockPos pos,
            MachineState previous,
            MachineState current,
            double frequencyHz
    ) {
        if (level == null || pos == null || previous == current || current == null) {
            return;
        }
        float pitch = computeFrequencyPitch(frequencyHz);
        if (current == MachineState.LOCKOUT || current == MachineState.TRIPPED) {
            level.playSound(null, pos, ModSounds.BREAKER_TRIP.get(), SoundSource.BLOCKS, 0.9f, 0.8f);
        } else if (current == MachineState.RUNNING || previous == MachineState.RUNNING) {
            level.playSound(null, pos, ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.65f, pitch);
        }
    }
}
