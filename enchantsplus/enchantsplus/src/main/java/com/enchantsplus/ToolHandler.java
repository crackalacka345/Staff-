package com.enchantsplus;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Vein Miner, Excavator, Lumberjack, Magnetism, Prospector, Auto-Smelt. */
@EventBusSubscriber(modid = EnchantsPlus.MODID)
public class ToolHandler {
    /** Guards against our extra block breaks re-triggering this handler. */
    private static boolean busy = false;

    // ---------------- Multi-block breaking (sneak to mine normally) ----------------

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (busy || !(event.getPlayer() instanceof ServerPlayer player)
                || !(event.getLevel() instanceof ServerLevel level) || player.isShiftKeyDown()) return;

        ItemStack tool = player.getMainHandItem();
        if (tool.isEmpty() || !tool.isEnchanted()) return;

        BlockPos origin = event.getPos();
        BlockState state = event.getState();
        int lumberjack = Enchants.level(level, tool, Enchants.LUMBERJACK);
        int vein = Enchants.level(level, tool, Enchants.VEIN_MINER);
        int excavator = Enchants.level(level, tool, Enchants.EXCAVATOR);

        List<BlockPos> targets = List.of();
        if (lumberjack > 0 && state.is(BlockTags.LOGS)) {
            targets = flood(level, origin, s -> s.is(BlockTags.LOGS), 256);
        } else if (vein > 0 && state.is(Tags.Blocks.ORES)) {
            targets = flood(level, origin, s -> s.is(state.getBlock()), 8 * (vein + 1));
        } else if (excavator > 0) {
            targets = area3x3(player, origin);
        }
        if (targets.size() <= 1) return;

        busy = true;
        try {
            for (BlockPos pos : targets) {
                if (tool.isEmpty()) break; // tool broke
                if (pos.equals(origin)) continue;
                BlockState s = level.getBlockState(pos);
                if (s.isAir() || s.getDestroySpeed(level, pos) < 0 || level.getBlockEntity(pos) != null) continue;
                if (!tool.isCorrectToolForDrops(s)) continue;
                player.gameMode.destroyBlock(pos);
            }
        } finally {
            busy = false;
        }
    }

    private static List<BlockPos> flood(ServerLevel level, BlockPos start, Predicate<BlockState> match, int max) {
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        List<BlockPos> result = new ArrayList<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && result.size() < max) {
            BlockPos current = queue.poll();
            result.add(current);
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos next = current.offset(dx, dy, dz);
                        if (seen.add(next) && match.test(level.getBlockState(next))) queue.add(next);
                    }
        }
        return result;
    }

    private static List<BlockPos> area3x3(ServerPlayer player, BlockPos origin) {
        HitResult hit = player.pick(player.blockInteractionRange(), 1f, false);
        if (!(hit instanceof BlockHitResult bhr) || !bhr.getBlockPos().equals(origin)) return List.of();
        Direction.Axis axis = bhr.getDirection().getAxis();
        Set<BlockPos> out = new LinkedHashSet<>();
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                out.add(switch (axis) {
                    case X -> origin.offset(0, a, b);
                    case Y -> origin.offset(a, 0, b);
                    case Z -> origin.offset(a, b, 0);
                });
            }
        }
        return new ArrayList<>(out);
    }

    // ---------------- Drop modification: Prospector + Auto-Smelt ----------------

    @SubscribeEvent
    public static void onDrops(BlockDropsEvent event) {
        ServerLevel level = event.getLevel();
        ItemStack tool = event.getTool();
        if (tool.isEmpty() || !tool.isEnchanted()) return;

        // Prospector: chance to double ore drops (skips silk-touched "the block itself" drops).
        int prospector = Enchants.level(level, tool, Enchants.PROSPECTOR);
        if (prospector > 0 && event.getState().is(Tags.Blocks.ORES)
                && level.random.nextFloat() < 0.2f * prospector) {
            List<ItemEntity> extra = new ArrayList<>();
            for (ItemEntity drop : event.getDrops()) {
                if (drop.getItem().is(event.getState().getBlock().asItem())) continue;
                extra.add(new ItemEntity(level, drop.getX(), drop.getY(), drop.getZ(), drop.getItem().copy()));
            }
            event.getDrops().addAll(extra);
        }

        // Auto-Smelt: run every drop through the smelting recipes.
        if (Enchants.level(level, tool, Enchants.AUTO_SMELT) > 0) {
            for (ItemEntity drop : event.getDrops()) {
                ItemStack in = drop.getItem();
                SingleRecipeInput input = new SingleRecipeInput(in);
                Optional<RecipeHolder<SmeltingRecipe>> recipe =
                        level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level);
                if (recipe.isPresent()) {
                    ItemStack out = recipe.get().value().assemble(input, level.registryAccess());
                    if (!out.isEmpty()) {
                        out.setCount(out.getCount() * in.getCount());
                        drop.setItem(out);
                    }
                }
            }
        }
    }

    // ---------------- Magnetism ----------------

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 2 != 0) return;
        int lvl = Enchants.level(player.level(), player.getMainHandItem(), Enchants.MAGNETISM);
        if (lvl <= 0) return;

        double radius = 3 + 2 * lvl;
        Vec3 target = player.position().add(0, 0.6, 0);
        for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(radius), i -> i.isAlive() && i.getOwner() != player)) {
            Vec3 pull = target.subtract(item.position());
            if (pull.lengthSqr() < 0.25) continue;
            item.setDeltaMovement(item.getDeltaMovement().scale(0.5).add(pull.normalize().scale(0.25)));
            item.hasImpulse = true;
        }
    }
}
