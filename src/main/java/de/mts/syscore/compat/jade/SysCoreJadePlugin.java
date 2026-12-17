package de.mts.syscore.compat.jade;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineControlEndpoint;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.platform.block.AbstractSysCoreBlock;
import de.mts.syscore.platform.blockentity.AbstractSysCoreBlockEntity;
import de.mts.syscore.platform.blockentity.BasicFluidTankBlockEntity;
import de.mts.syscore.platform.blockentity.BasicNetworkSwitchBlockEntity;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.blockentity.CableTrayBlockEntity;
import de.mts.syscore.platform.blockentity.WaterPumpBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IComponentProvider;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

import java.util.Locale;
import java.util.Map;

/**
 * Optional Jade integration. This class is only loaded by Jade itself (via {@link WailaPlugin}); the mod has no
 * runtime dependency on Jade. Server providers send compact NBT, client providers render {@code jade.syscore.*} lines.
 */
@WailaPlugin
public class SysCoreJadePlugin implements IWailaPlugin {

    private static final Identifier POWER = id("power_230v");
    private static final Identifier DATA = id("data_network");
    private static final Identifier TRAY = id("cable_tray");
    private static final Identifier FLUID = id("fluid_and_machine");

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, path);
    }

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(SysCoreServerProvider.INSTANCE, AbstractSysCoreBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addConfig(POWER, true);
        registration.addConfig(DATA, true);
        registration.addConfig(TRAY, true);
        registration.addConfig(FLUID, true);
        registration.registerBlockComponent(SysCoreClientProvider.INSTANCE, AbstractSysCoreBlock.class);
    }

    enum SysCoreServerProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public Identifier getUid() {
            return id("server_data");
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof AbstractSysCoreBlockEntity be)) {
                return;
            }
            data.putString("state", be.getMachineState().name());
            data.putString("lockout", be.getLockoutReason().name());

            if (be instanceof PowerNode node) {
                var spec = node.getPowerSpec();
                data.putDouble("pV", spec.nominalVoltageV());
                double volts = Math.max(1.0, spec.nominalVoltageV());
                data.putDouble("pA", Math.abs(node.getActivePowerWatts()) / volts);
                data.putDouble("pHz", node.getActualFrequencyHz());
            }

            if (be instanceof CableConduitBlockEntity cable && cable.getMediumType() == de.mts.syscore.core.api.MediumType.DATA) {
                data.putDouble("dLoad", cable.getLastLoad());
                data.putDouble("dCap", cable.getCapacity());
                DataDeviceNode dn = cable.getDataNode(null);
                if (dn != null) {
                    data.putDouble("dLat", dn.getMaxAllowedLatencyMs());
                    data.putInt("dVlan", dn.getVlanId());
                }
            } else if (be instanceof BasicNetworkSwitchBlockEntity sw) {
                DataDeviceNode dn = sw.getDataNode(null);
                if (dn != null) {
                    data.putDouble("dLoad", dn.getRequiredBandwidthMbps());
                    data.putDouble("dCap", 1000.0);
                    data.putDouble("dLat", dn.getMaxAllowedLatencyMs());
                    data.putInt("dVlan", dn.getVlanId());
                }
            }

            if (be instanceof CableTrayBlockEntity tray) {
                int power = tray.countPowerStrands();
                int dataStrands = tray.countDataStrands();
                data.putInt("tPower", power);
                data.putInt("tData", dataStrands);
                data.putInt("tLanes", power + dataStrands);
            }

            if (be instanceof BasicFluidTankBlockEntity tank) {
                FluidResource res = tank.getStoredFluid();
                int amount = tank.getStoredAmountMb();
                if (!res.isEmpty() && amount > 0) {
                    data.putString("fName", res.toStack(1).getHoverName().getString());
                }
                data.putInt("fAmt", amount);
                data.putInt("fMax", BasicFluidTankBlockEntity.CAPACITY_MB);
            } else if (be instanceof WaterPumpBlockEntity pump) {
                data.putString("fName", Component.translatable("fluid_type.minecraft.water").getString());
                data.putInt("fAmt", pump.getStoredWaterMb());
                data.putInt("fMax", WaterPumpBlockEntity.CAPACITY_MB);
            }

            if (be instanceof MachineControlEndpoint endpoint) {
                Map<String, Double> metrics = endpoint.getMetrics();
                Double ratio = metrics.get("progressRatio");
                if (ratio != null) {
                    data.putInt("progress", (int) Math.round(ratio * 100.0));
                }
            }
        }
    }

    enum SysCoreClientProvider implements IComponentProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public Identifier getUid() {
            return id("client_tooltip");
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (data == null || !data.contains("state")) {
                return;
            }
            boolean locked = MachineState.LOCKOUT.name().equals(data.getStringOr("state", ""))
                    || MachineState.TRIPPED.name().equals(data.getStringOr("state", ""));
            ChatFormatting lineColor = locked ? ChatFormatting.RED : ChatFormatting.GRAY;

            if (config.get(POWER) && data.contains("pV")) {
                tooltip.add(Component.translatable("jade.syscore.power_line",
                        fmt(data.getDoubleOr("pV", 0.0)), fmt(data.getDoubleOr("pA", 0.0)), fmt(data.getDoubleOr("pHz", 0.0)))
                        .withStyle(lineColor));
                if (locked) {
                    String reason = data.getStringOr("lockout", LockoutReason.NONE.name());
                    tooltip.add(Component.literal(reason.toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.RED));
                }
            }
            if (config.get(DATA) && data.contains("dCap")) {
                tooltip.add(Component.translatable("jade.syscore.data_line",
                        fmt(data.getDoubleOr("dLoad", 0.0)), fmt(data.getDoubleOr("dCap", 0.0)),
                        fmt(data.getDoubleOr("dLat", 0.0)), String.valueOf(data.getIntOr("dVlan", 0)))
                        .withStyle(lineColor));
            }
            if (config.get(TRAY) && data.contains("tLanes")) {
                tooltip.add(Component.translatable("jade.syscore.tray_line",
                        String.valueOf(data.getIntOr("tLanes", 0)), String.valueOf(data.getIntOr("tPower", 0)),
                        String.valueOf(data.getIntOr("tData", 0)), String.valueOf(0))
                        .withStyle(ChatFormatting.GRAY));
            }
            if (config.get(FLUID)) {
                if (data.contains("fAmt")) {
                    int amount = data.getIntOr("fAmt", 0);
                    String name = data.getStringOr("fName", "-");
                    tooltip.add(Component.literal(name + ": " + amount + " / " + data.getIntOr("fMax", 0) + " mB")
                            .withStyle(ChatFormatting.GRAY));
                }
                if (data.contains("progress")) {
                    tooltip.add(Component.translatable("jade.syscore.progress_line",
                            String.valueOf(data.getIntOr("progress", 0))).withStyle(ChatFormatting.GRAY));
                }
            }
        }

        private static String fmt(double v) {
            return String.format(Locale.ROOT, "%.1f", v);
        }
    }
}
