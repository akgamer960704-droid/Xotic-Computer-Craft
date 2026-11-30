package net.xoticstudios.computecraft.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import net.xoticstudios.computecraft.blockentity.XoticDesktopBlockEntity;
import net.xoticstudios.computecraft.item.XoticLinkKeyItem;
import org.jetbrains.annotations.Nullable;

public class XoticDesktopUnitBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final VoxelShape SHAPE_NORTH = Shapes.or(
            Block.box(1.5D, 0.0D, 2.0D, 14.5D, 2.5D, 14.0D),
            Block.box(1.0D, 2.5D, 5.5D, 15.0D, 15.0D, 11.5D)
    );
    private static final VoxelShape SHAPE_SOUTH = Shapes.or(
            Block.box(1.5D, 0.0D, 2.0D, 14.5D, 2.5D, 14.0D),
            Block.box(1.0D, 2.5D, 4.5D, 15.0D, 15.0D, 10.5D)
    );
    private static final VoxelShape SHAPE_EAST = Shapes.or(
            Block.box(2.0D, 0.0D, 1.5D, 14.0D, 2.5D, 14.5D),
            Block.box(4.5D, 2.5D, 1.0D, 10.5D, 15.0D, 15.0D)
    );
    private static final VoxelShape SHAPE_WEST = Shapes.or(
            Block.box(2.0D, 0.0D, 1.5D, 14.0D, 2.5D, 14.5D),
            Block.box(5.5D, 2.5D, 1.0D, 11.5D, 15.0D, 15.0D)
    );

    public XoticDesktopUnitBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_SOUTH;
            case EAST -> SHAPE_EAST;
            case WEST -> SHAPE_WEST;
            default -> SHAPE_NORTH;
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new XoticDesktopBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack heldStack = player.getItemInHand(hand);
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof XoticDesktopBlockEntity computerBe)) {
            return InteractionResult.PASS;
        }

        if (heldStack.getItem() instanceof XoticLinkKeyItem) {
            if (XoticLinkKeyItem.hasStoredNode(heldStack)) {
                if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                    XoticLinkKeyItem.transferStoredNodeToComputer(heldStack, computerBe, serverPlayer);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            } else if (player.isSecondaryUseActive()) {
                if (!level.isClientSide) {
                    player.displayClientMessage(
                            Component.translatable("message.xotic_computecraft.key_empty").withStyle(ChatFormatting.YELLOW),
                            true
                    );
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }

        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, computerBe, computerBe::writeMenuOpenData);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
