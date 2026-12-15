package de.mts.syscore.platform.item;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.platform.blockentity.BasicNetworkSwitchBlockEntity;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.blockentity.FeConverterBlockEntity;
import de.mts.syscore.platform.blockentity.Tier1MachineBlockEntity;
import de.mts.syscore.platform.registry.ModSounds;
import de.mts.syscore.platform.vfx.VfxDispatcher;
import de.mts.syscore.platform.vfx.VfxEventType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Locale;

/**
 * Handheld diagnostic tool inspecting SysCore electrical, data, switch, converter, and machine blocks.
 */
public class NetworkTesterItem extends Item {

    public NetworkTesterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (level.isClientSide() || player == null) {
            return InteractionResult.SUCCESS;
        }

        if (level instanceof ServerLevel serverLevel) {
            de.mts.syscore.platform.network.WorldNetworkBridge.recomputeAround(serverLevel, pos);
        }
        BlockEntity be = level.getBlockEntity(pos);
        Component report = buildDiagnosticReport(be);
        if (report == null) {
            return InteractionResult.PASS;
        }

        player.sendOverlayMessage(report);
        level.playSound(null, pos, ModSounds.AR_SCAN_PING.get(), SoundSource.PLAYERS, 0.7f, 1.2f);
        if (level instanceof ServerLevel serverLevel) {
            VfxDispatcher.dispatch(serverLevel, pos, VfxEventType.AR_SCAN_HIGHLIGHT, 1.0f);
        }
        return InteractionResult.SUCCESS;
    }

    private static Component buildDiagnosticReport(BlockEntity be) {
        if (be instanceof CableConduitBlockEntity cable) {
            LockoutReason reason = cable.getLockoutReason();
            if (cable.getMediumType() == MediumType.DATA) {
                if (reason == LockoutReason.CABLE_SPLIT_ERROR) {
                    return Component.translatable("diagnostic.syscore.cable_split");
                }
                if (reason == LockoutReason.BANDWIDTH_OVERLOAD || cable.getLastLoad() > cable.getCapacity()) {
                    return Component.translatable(
                            "diagnostic.syscore.bandwidth_overload",
                            fmt(cable.getLastLoad()),
                            fmt(cable.getCapacity())
                    );
                }
                return Component.translatable(
                        "diagnostic.syscore.data_ok",
                        fmt(cable.getLastLoad()),
                        fmt(cable.getCapacity()),
                        fmt(cable.getLastLatencyMs()),
                        String.valueOf(cable.getVlanId())
                );
            }
            return Component.translatable(
                    "diagnostic.syscore.power_ok",
                    "400",
                    fmt(cable.getLastLoad()),
                    "50.0"
            );
        }
        if (be instanceof BasicNetworkSwitchBlockEntity sw) {
            double load = sw.getMeasuredBackplaneLoadMbps();
            double cap = sw.getSwitchNode().getBackplaneCapacityMbps();
            if (load > cap) {
                return Component.translatable("diagnostic.syscore.bandwidth_overload", fmt(load), fmt(cap));
            }
            return Component.translatable(
                    "diagnostic.syscore.data_ok",
                    fmt(load),
                    fmt(cap),
                    fmt(sw.getSwitchNode().getHopLatencyMs()),
                    String.valueOf(sw.getSwitchNode().getVlanId())
            );
        }
        if (be instanceof FeConverterBlockEntity conv) {
            return Component.translatable(
                    "diagnostic.syscore.power_ok",
                    fmt(conv.getPowerSpec().nominalVoltageV()),
                    "0.0",
                    fmt(conv.getTargetFrequencyHz())
            );
        }
        if (be instanceof Tier1MachineBlockEntity machine) {
            LockoutReason reason = machine.getLogic().getLockoutReason();
            if (reason != LockoutReason.NONE) {
                return Component.translatable("lockout.syscore." + reason.name().toLowerCase(Locale.ROOT));
            }
            return Component.translatable(
                    "diagnostic.syscore.power_ok",
                    fmt(machine.getLastVoltageV()),
                    fmt(machine.getLastCurrentA()),
                    fmt(machine.getLogic().getLastFrequencyHz())
            );
        }
        return null;
    }

    private static String fmt(double val) {
        return String.format(Locale.ROOT, "%.1f", val);
    }
}
