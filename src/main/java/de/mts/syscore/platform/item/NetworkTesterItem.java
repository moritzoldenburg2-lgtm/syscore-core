package de.mts.syscore.platform.item;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.platform.blockentity.AutocrafterBlockEntity;
import de.mts.syscore.platform.blockentity.BasicFluidTankBlockEntity;
import de.mts.syscore.platform.blockentity.BasicNetworkSwitchBlockEntity;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.blockentity.CreativePowerSourceBlockEntity;
import de.mts.syscore.platform.blockentity.FeConverterBlockEntity;
import de.mts.syscore.platform.blockentity.SolidFuelGeneratorBlockEntity;
import de.mts.syscore.platform.blockentity.Tier1MachineBlockEntity;
import de.mts.syscore.platform.capability.SysCoreCapabilities;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import de.mts.syscore.platform.registry.ModSounds;
import de.mts.syscore.platform.vfx.VfxDispatcher;
import de.mts.syscore.platform.vfx.VfxEventType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Handheld diagnostic multimeter & network tester inspecting SysCore 400V electrical lines,
 * 1 Gbps data cables, network switches, fluid/gas pipes, tanks, generators, and Add-on capability blocks.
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
            WorldNetworkBridge.recomputeAround(serverLevel, pos);
        }
        BlockEntity be = level.getBlockEntity(pos);
        Component report = buildDiagnosticReport(level, pos, context.getClickedFace(), be);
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

    private static @Nullable Component buildDiagnosticReport(Level level, BlockPos pos, Direction face, @Nullable BlockEntity be) {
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
            if (cable.getMediumType() == MediumType.FLUID) {
                return Component.translatable(
                        "diagnostic.syscore.fluid_pipe_ok",
                        fmt(cable.getLastLoad()),
                        fmt(cable.getCapacity())
                );
            }
            if (reason != LockoutReason.NONE) {
                return Component.translatable("lockout.syscore." + reason.name().toLowerCase(Locale.ROOT));
            }
            return Component.translatable(
                    "diagnostic.syscore.power_ok",
                    fmt(cable.getLastVoltageV()),
                    fmt(cable.getLastLoad()),
                    fmt(cable.getLastFrequencyHz())
            );
        }
        if (be instanceof BasicNetworkSwitchBlockEntity sw) {
            if (sw.getLockoutReason() == LockoutReason.CABLE_SPLIT_ERROR) {
                return Component.translatable("diagnostic.syscore.cable_split");
            }
            double load = sw.getMeasuredBackplaneLoadMbps();
            double cap = sw.getSwitchNode().getBackplaneCapacityMbps();
            if (load > cap || sw.getLockoutReason() == LockoutReason.SWITCH_OVERLOAD) {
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
        if (be instanceof SolidFuelGeneratorBlockEntity gen) {
            return gen.buildStatusMessage();
        }
        if (be instanceof CreativePowerSourceBlockEntity creative) {
            return creative.buildStatusMessage();
        }
        if (be instanceof BasicFluidTankBlockEntity tank) {
            return tank.buildStatusMessage();
        }
        if (be instanceof FeConverterBlockEntity conv) {
            return Component.translatable(
                    "diagnostic.syscore.power_ok",
                    conv.hasAvailableSourceEnergy() ? fmt(conv.getPowerSpec().nominalVoltageV()) : "0.0",
                    fmt(conv.getLastBusAmps()),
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
        if (be instanceof AutocrafterBlockEntity crafter) {
            if (crafter.getLockoutReason() != LockoutReason.NONE) {
                return Component.translatable("lockout.syscore." + crafter.getLockoutReason().name().toLowerCase(Locale.ROOT));
            }
            return Component.translatable(
                    "diagnostic.syscore.power_ok",
                    fmt(crafter.getLastVoltageV()),
                    fmt(crafter.getLastCurrentA()),
                    fmt(crafter.getLastFrequencyHz())
            );
        }

        // Generic Capability fallback (covers ProcessMachineBlockEntity AND all future Star-Topology Add-on blocks!)
        PowerNode powerCap = level.getCapability(SysCoreCapabilities.POWER_NODE, pos, face);
        if (powerCap == null) {
            powerCap = level.getCapability(SysCoreCapabilities.POWER_NODE, pos, null);
        }
        if (powerCap != null) {
            if (be instanceof de.mts.syscore.platform.blockentity.AbstractSysCoreBlockEntity sysBe
                    && sysBe.getLockoutReason() != LockoutReason.NONE) {
                return Component.translatable("lockout.syscore." + sysBe.getLockoutReason().name().toLowerCase(Locale.ROOT));
            }
            return Component.translatable(
                    "diagnostic.syscore.power_ok",
                    fmt(powerCap.getPowerSpec().nominalVoltageV()),
                    fmt(powerCap.getActivePowerWatts() / (Math.sqrt(3.0) * 400.0)),
                    fmt(powerCap.getActualFrequencyHz())
            );
        }

        DataDeviceNode dataCap = level.getCapability(SysCoreCapabilities.DATA_NODE, pos, face);
        if (dataCap == null) {
            dataCap = level.getCapability(SysCoreCapabilities.DATA_NODE, pos, null);
        }
        if (dataCap != null) {
            return Component.translatable(
                    "diagnostic.syscore.data_ok",
                    fmt(dataCap.getRequiredBandwidthMbps()),
                    "1000.0",
                    "0.2",
                    String.valueOf(dataCap.getVlanId())
            );
        }
        return null;
    }

    private static String fmt(double val) {
        return String.format(Locale.ROOT, "%.1f", val);
    }
}
