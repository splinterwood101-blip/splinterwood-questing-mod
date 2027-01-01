package com.splinterwood.questing.jobs;

import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.character.StatEffects;
import com.splinterwood.questing.npc.Names;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** what can be on the board. Add a job by adding "name count" to a list; the pay goes by rank. */
final class Offers {
    private static final Map<Rank, List<String>> KILL = Map.of(
            Rank.COPPER, List.of("zombie 8", "skeleton 6", "spider 6", "zombie 5", "skeleton 4", "creeper 3"),
            Rank.SILVER, List.of("creeper 6", "drowned 6", "enderman 3", "witch 2", "skeleton 14", "zombie 16"),
            Rank.GOLD, List.of("blaze 8", "wither_skeleton 5", "magma_cube 10", "ghast 2", "enderman 8"),
            Rank.AMBER, List.of("evoker 2", "shulker 6", "elder_guardian 1", "ravager 2", "wither_skeleton 15"));
    private static final Map<Rank, List<String>> GATHER = Map.of(
            Rank.COPPER, List.of("coal 32", "iron_ingot 12", "wheat 32", "leather 10", "oak_log 48", "bread 16", "cod 10"),
            Rank.SILVER, List.of("gold_ingot 12", "redstone 48", "slime_ball 12", "honey_bottle 6", "lapis_lazuli 24", "amethyst_shard 16"),
            Rank.GOLD, List.of("diamond 6", "blaze_rod 8", "ender_pearl 12", "ghast_tear 2", "quartz 64"),
            Rank.AMBER, List.of("netherite_scrap 2", "shulker_shell 4", "echo_shard 4", "dragon_breath 6", "emerald 64"));
    /** a village closer than this isn't worth a delivery (blocks) */
    private static final int TOO_CLOSE = 150;
    /** how far to look for a village, in the areas that can each hold one (about 540 blocks) */
    private static final int SEARCH = 10;
    /** copper for every block of a delivery */
    private static final double PER_BLOCK = 0.3;

    /** six new jobs: mostly your own rank, never above it */
    static void renew(ServerPlayer p, GuildRecord g, BlockPos board) {
        RandomSource r = p.getRandom();
        g.offers.clear();
        List<String> used = new ArrayList<>();
        for (Job.Kind kind : new Job.Kind[] {Job.Kind.KILL, Job.Kind.GATHER, Job.Kind.DELIVER, Job.Kind.KILL, Job.Kind.GATHER, r.nextBoolean() ? Job.Kind.KILL : Job.Kind.GATHER}) {
            Rank rank = g.rank();
            if (rank.ordinal() > 0 && r.nextInt(3) == 0) rank = Rank.values()[r.nextInt(rank.ordinal())];
            Job job = kind == Job.Kind.DELIVER ? delivery(p, g, rank, board) : null;
            if (job == null) job = task(p, g, rank, kind == Job.Kind.DELIVER ? Job.Kind.GATHER : kind, used);
            g.offers.add(job);
        }
    }

    private static long pay(ServerPlayer p, double copper) {
        long n = Math.round(copper * (0.85 + p.getRandom().nextDouble() * 0.3) * (1 + StatEffects.discount(CharacterData.of(p))));
        return n < 1000 ? n / 5 * 5 : n / 50 * 50; // friendly numbers
    }

    private static Job task(ServerPlayer p, GuildRecord g, Rank rank, Job.Kind kind, List<String> used) {
        List<String> all = (kind == Job.Kind.KILL ? KILL : GATHER).get(rank);
        String pick = all.get(p.getRandom().nextInt(all.size()));
        for (int i = 0; i < 10 && used.contains(pick.split(" ")[0]); i++) pick = all.get(p.getRandom().nextInt(all.size()));
        String[] s = pick.split(" ");
        used.add(s[0]);
        return new Job(g.nextId++, kind, rank, "minecraft:" + s[0], Integer.parseInt(s[1]), 0, pay(p, rank.pay), Names.random(p.getRandom(), p.getRandom().nextBoolean()), Optional.empty(), Optional.empty());
    }

    /** to a real village; null if there's none around */
    private static Job delivery(ServerPlayer p, GuildRecord g, Rank rank, BlockPos board) {
        ServerLevel level = p.serverLevel();
        double turn = p.getRandom().nextDouble() * Math.PI * 2;
        for (int i = 0; i < 3; i++, turn += Math.PI * 2 / 3) {
            BlockPos from = board.offset((int) (Math.cos(turn) * rank.far), 0, (int) (Math.sin(turn) * rank.far));
            BlockPos village = level.findNearestMapStructure(StructureTags.VILLAGE, from, SEARCH, false);
            if (village == null) return null;
            double far = Math.hypot(village.getX() - board.getX(), village.getZ() - board.getZ());
            if (far < TOO_CLOSE || far > rank.far * 3 + 500) continue;
            return new Job(g.nextId++, Job.Kind.DELIVER, rank, "", 1, 0, pay(p, rank.pay * 0.6 + far * PER_BLOCK), Names.random(p.getRandom(), p.getRandom().nextBoolean()),
                    Optional.of(GlobalPos.of(level.dimension(), village)), Optional.empty());
        }
        return null;
    }

    private Offers() {}
}
