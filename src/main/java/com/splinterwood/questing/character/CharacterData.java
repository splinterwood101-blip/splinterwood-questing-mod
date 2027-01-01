package com.splinterwood.questing.character;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.jobs.GuildRecord;
import com.splinterwood.questing.money.Currency;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** everything saved about a player's character. Kept through death. */
public final class CharacterData {
    public static final int MAX_LEVEL = 50, POINTS_PER_LEVEL = 4, PERKS_PER_LEVEL = 1;

    /** one class's own level and the points spent in it */
    public static final class Progress {
        public int level = 1, xp, points, perks = PERKS_PER_LEVEL;
        public final Map<Stat, Integer> spent = new EnumMap<>(Stat.class);
        /** perks and their ranks; `perks` is the points not used yet */
        public final Map<Perk, Integer> taken = new EnumMap<>(Perk.class);

        static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("level").forGetter(p -> p.level),
                Codec.INT.fieldOf("xp").forGetter(p -> p.xp),
                Codec.INT.fieldOf("points").forGetter(p -> p.points),
                Codec.INT.fieldOf("perks").forGetter(p -> p.perks),
                Codec.unboundedMap(Stat.CODEC, Codec.INT).fieldOf("spent").forGetter(p -> p.spent),
                Codec.unboundedMap(Perk.CODEC, Codec.INT).optionalFieldOf("taken", Map.of()).forGetter(p -> p.taken)
        ).apply(i, (level, xp, points, perks, spent, taken) -> {
            Progress p = new Progress();
            p.level = level; p.xp = xp; p.points = points; p.perks = perks;
            p.spent.putAll(spent);
            p.taken.putAll(taken);
            return p;
        }));

        /** one perk point for every level, the first included: 50 in all, enough for two whole trees */
        void topUp() { perks += Math.max(0, level * PERKS_PER_LEVEL - perks - taken.entrySet().stream().mapToInt(e -> e.getValue() * e.getKey().cost()).sum()); }

        /** XP needed to finish the current level */
        public int needed() { int n = level - 1; return 60 + 30 * n + 2 * n * n; }
    }

    /** the class picked at the start; its starting stats stay for good */
    public PlayerClass origin;
    /** the class being played now */
    public PlayerClass current;
    public final Map<PlayerClass, Progress> classes = new EnumMap<>(PlayerClass.class);
    /** starter gear already handed out */
    public final List<String> gear = new ArrayList<>();
    /** the coin purse, in the lowest coin of each currency; change it through Purse */
    public final Map<Currency, Long> money = new EnumMap<>(Currency.class);

    public GuildRecord guild = new GuildRecord();
    /** the guild member you've hired, or null */
    public Companion companion;
    public record Companion(UUID id, String name) {
        static final Codec<Companion> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Companion::id), Codec.STRING.fieldOf("name").forGetter(Companion::name)).apply(i, Companion::new));
    }

    public static final Codec<CharacterData> CODEC = RecordCodecBuilder.create(i -> i.group(
            PlayerClass.CODEC.optionalFieldOf("origin").forGetter(c -> Optional.ofNullable(c.origin)),
            PlayerClass.CODEC.optionalFieldOf("current").forGetter(c -> Optional.ofNullable(c.current)),
            Codec.unboundedMap(PlayerClass.CODEC, Progress.CODEC).fieldOf("classes").forGetter(c -> c.classes),
            Codec.STRING.listOf().fieldOf("gear").forGetter(c -> c.gear),
            Codec.unboundedMap(Currency.CODEC, Codec.LONG).optionalFieldOf("money", Map.of()).forGetter(c -> c.money),
            Companion.CODEC.optionalFieldOf("companion").forGetter(c -> Optional.ofNullable(c.companion)),
            GuildRecord.CODEC.optionalFieldOf("guild").forGetter(c -> Optional.of(c.guild))
    ).apply(i, (origin, current, classes, gear, money, companion, guild) -> {
        CharacterData c = new CharacterData();
        c.origin = origin.orElse(null);
        c.current = current.orElse(null);
        c.classes.putAll(classes);
        c.gear.addAll(gear);
        c.money.putAll(money);
        c.companion = companion.orElse(null);
        c.guild = guild.orElseGet(GuildRecord::new);
        return c;
    }));

    public static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, SplinterwoodQuesting.ID);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<CharacterData>> TYPE =
            TYPES.register("character", () -> AttachmentType.builder(CharacterData::new).serialize(CODEC).copyOnDeath().build());

    /** the real one, on the server (your own copy on screen is ClientCharacter) */
    public static CharacterData of(Player p) { return p.getData(TYPE); }
    static void reset(Player p) { p.setData(TYPE, new CharacterData()); }

    public boolean chosen() { return origin != null && current != null; }
    public Progress progress() { return classes.computeIfAbsent(current, c -> new Progress()); }

    /** a class's perks only work while you're playing it */
    public boolean has(Perk k) { return rank(k) > 0; }
    public int rank(Perk k) { return chosen() && current == k.tree.playerClass ? progress().taken.getOrDefault(k, 0) : 0; }
    /** the perk's number at your rank (see Perk); 0 if you don't have it */
    public int perk(Perk k) { return k.value(rank(k)); }

    /** starting stats plus the points spent in the class being played */
    public int stat(Stat s) {
        return chosen() ? Math.min(Stat.MAX, origin.start(s) + progress().spent.getOrDefault(s, 0)) : Stat.AVERAGE;
    }
}
