package de.mts.syscore.platform.block;

import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Multi-medium conduit block supporting POWER (400V 3-phase), DATA (1Gbps copper), and FLUID (basic pipe).
 */
public class CableConduitBlock extends AbstractSysCoreBlock {

    private final MediumType mediumType;
    private final Supplier<? extends BlockEntityType<CableConduitBlockEntity>> blockEntityType;

    public CableConduitBlock(
            Properties properties,
            MediumType mediumType,
            Supplier<? extends BlockEntityType<CableConduitBlockEntity>> blockEntityType
    ) {
        super(properties);
        this.mediumType = Objects.requireNonNull(mediumType, "mediumType");
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
    }

    public MediumType getMediumType() {
        return mediumType;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CableConduitBlockEntity(blockEntityType.get(), pos, state, mediumType);
    }
}
