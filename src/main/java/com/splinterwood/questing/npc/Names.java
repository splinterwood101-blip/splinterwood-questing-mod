package com.splinterwood.questing.npc;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;

/** random names from guild_member_names.txt */
public final class Names {
    private static final List<String> MEN = new ArrayList<>(), WOMEN = new ArrayList<>(), SECOND = new ArrayList<>();

    static {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(Names.class.getResourceAsStream("/guild_member_names.txt"), StandardCharsets.UTF_8))) {
            List<List<String>> to = List.of();
            for (String line; (line = in.readLine()) != null; ) {
                line = line.strip();
                if (line.startsWith("FIRST NAMES - MEN")) to = List.of(MEN);
                else if (line.startsWith("FIRST NAMES - WOMEN")) to = List.of(WOMEN);
                else if (line.startsWith("FIRST NAMES")) to = List.of(MEN, WOMEN);
                else if (line.startsWith("SECOND NAMES")) to = List.of(SECOND);
                else if (!line.isEmpty()) for (List<String> l : to) l.add(line);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static String random(RandomSource r, boolean female) {
        List<String> first = female ? WOMEN : MEN;
        return first.get(r.nextInt(first.size())) + " " + SECOND.get(r.nextInt(SECOND.size()));
    }

    private Names() {}
}
