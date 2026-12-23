package com.minecopilot.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Pathfinding seguro (A*) para o agente autonomo.
 *
 * <p>Regras de seguranca:</p>
 * <ul>
 *   <li>nunca atravessa lava;</li>
 *   <li>evita quedas maiores que 3 blocos;</li>
 *   <li>penaliza agua, areia movedica, fogo e blocos perigosos;</li>
 *   <li>respeita o orcamento de nos para nao travar a thread do servidor.</li>
 * </ul>
 * Cada no expande no maximo 8 vizinhos, em passos de 1 bloco.
 */
public final class Pathfinder {

    public record Result(List<BlockPos> path, boolean reachable, String hazards) {}

    private static final int MAX_FALL = 3;
    private static final int[][] HORIZONTAL = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    public Result findPath(BlockGetter level, BlockPos start, BlockPos target, int maxNodes) {
        Set<BlockPos> closed = new HashSet<>();
        Map<BlockPos, Double> best = new HashMap<>();
        Map<BlockPos, BlockPos> cameFrom = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(n -> n.f));

        open.add(new Node(start, 0, heuristic(start, target)));
        best.put(start, 0.0);
        int explored = 0;
        Set<String> hazards = new HashSet<>();
        BlockPos closest = start;
        double closestDistance = heuristic(start, target);

        while (!open.isEmpty() && explored++ < maxNodes) {
            Node current = open.poll();
            if (closed.contains(current.pos)) continue;
            closed.add(current.pos);

            double distance = heuristic(current.pos, target);
            if (distance < closestDistance) {
                closestDistance = distance;
                closest = current.pos;
            }
            if (current.pos.distManhattan(target) <= 1) {
                return new Result(reconstruct(cameFrom, current.pos), true, String.join(", ", hazards));
            }

            for (int[] delta : HORIZONTAL) {
                BlockPos neighbor = current.pos.offset(delta[0], 0, delta[1]);
                StepResult step = evaluateStep(level, current.pos, neighbor);
                if (step == null) continue;
                if (!step.hazard().isBlank()) hazards.add(step.hazard());

                double cost = current.g + step.cost() + (delta[0] != 0 && delta[1] != 0 ? 0.4 : 0);
                Double known = best.get(step.pos());
                if (known != null && known <= cost) continue;
                best.put(step.pos(), cost);
                cameFrom.put(step.pos(), current.pos);
                open.add(new Node(step.pos(), cost, cost + heuristic(step.pos(), target)));
            }
        }
        return new Result(reconstruct(cameFrom, closest), false, String.join(", ", hazards));
    }

    private record StepResult(BlockPos pos, double cost, String hazard) {}
    private record Node(BlockPos pos, double g, double f) {}

    /**
     * Avalia se o jogador pode andar de {@code from} para {@code to} (mesmo y ou
     * subindo/descendo no maximo um degrau) e qual o custo/perigo.
     */
    private StepResult evaluateStep(BlockGetter level, BlockPos from, BlockPos to) {
        if (level instanceof net.minecraft.world.level.Level world && !world.hasChunkAt(to)) return null;
        // Encontra o nivel de chao do destino
        for (int dy = 1; dy >= -MAX_FALL; dy--) {
            BlockPos feet = to.offset(0, dy, 0);
            BlockPos head = feet.above();
            BlockPos ground = feet.below();

            BlockState feetState = level.getBlockState(feet);
            BlockState headState = level.getBlockState(head);
            BlockState groundState = level.getBlockState(ground);

            boolean feetFree = canOccupy(level, feet, feetState) && canOccupy(level, head, headState);
            boolean groundSolid = groundState.isFaceSturdy(level, ground, net.minecraft.core.Direction.UP)
                    && groundState.getFluidState().isEmpty();
            if (!feetFree || !groundSolid) continue;

            // Nao atravessa lava nem fogo
            if (isLava(feetState) || isLava(headState) || isLava(groundState)) return null;
            if (feetState.is(Blocks.FIRE) || feetState.is(Blocks.SOUL_FIRE)
                    || headState.is(Blocks.FIRE) || feetState.is(Blocks.POWDER_SNOW)) return null;

            double cost = 1.0;
            String hazard = "";
            if (dy > 0) cost += 0.5;
            if (dy < 0) cost += 0.2 * Math.abs(dy);

            FluidState fluid = feetState.getFluidState();
            if (!fluid.isEmpty()) {
                if (fluid.is(FluidTags.WATER)) {
                    cost += 1.5;
                    hazard = "agua";
                } else {
                    return null;
                }
            }
            if (groundState.is(Blocks.MAGMA_BLOCK) || groundState.is(Blocks.CAMPFIRE)
                    || groundState.is(Blocks.SWEET_BERRY_BUSH) || groundState.is(Blocks.CACTUS)) {
                cost += 3.0;
                hazard = "bloco perigoso";
            }
            // Vazio logo a frente (borda): penaliza forte
            if (level.getBlockState(to.offset(0, dy - 4, 0)).isAir()) {
                cost += 2.0;
                hazard = "borda";
            }
            return new StepResult(feet, cost, hazard);
        }
        return null;
    }

    private static boolean canOccupy(BlockGetter level, BlockPos pos, BlockState state) {
        return state.getCollisionShape(level, pos).isEmpty() && !isLava(state);
    }

    private static boolean isLava(BlockState state) {
        return state.getFluidState().is(FluidTags.LAVA);
    }

    private static double heuristic(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX()) + Math.abs(a.getY() - b.getY()) + Math.abs(a.getZ() - b.getZ());
    }

    private static List<BlockPos> reconstruct(Map<BlockPos, BlockPos> cameFrom, BlockPos end) {
        List<BlockPos> path = new ArrayList<>();
        BlockPos current = end;
        while (current != null) {
            path.add(0, current);
            current = cameFrom.get(current);
        }
        return path;
    }
}
