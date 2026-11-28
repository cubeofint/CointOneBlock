package com.crazer.cointoneblock.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** A client projection of the server's already validated and filtered generation pools. */
final class UiCatalog {
    enum Kind { BLOCK, FLUID, GAS }
    record Entry(Kind kind, String id, Component name, int amount, int weight, int total, String texture, int color, ItemStack icon) {
        boolean matches(String query) {
            return name.getString().toLowerCase(Locale.ROOT).contains(query) || id.toLowerCase(Locale.ROOT).contains(query);
        }
    }
    record Stage(String id, Component name, long start, List<Entry> entries, int noneWeight, int resourceTotal) {
        List<Entry> filter(Kind kind, String search) {
            String query = search.strip().toLowerCase(Locale.ROOT);
            return entries.stream().filter(e -> e.kind == kind && e.matches(query)).toList();
        }
        int count(Kind kind) { return (int) entries.stream().filter(e -> e.kind == kind).count(); }
    }

    static List<Stage> read(CompoundTag catalog) {
        List<Stage> stages = new ArrayList<>();
        var list = catalog.getList("stages", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            var tag = list.getCompound(i);
            List<Entry> entries = new ArrayList<>();
            var blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
            for (int j = 0; j < blocks.size(); j++) {
                var block = blocks.getCompound(j);
                var id = ResourceLocation.tryParse(block.getString("id"));
                var registered = id == null ? null : ForgeRegistries.BLOCKS.getValue(id);
                entries.add(entry(Kind.BLOCK, block, tag.getInt("block_total"), registered == null ? ItemStack.EMPTY : new ItemStack(registered)));
            }
            int none = 0;
            var resources = tag.getList("resources", Tag.TAG_COMPOUND);
            for (int j = 0; j < resources.size(); j++) {
                var resource = resources.getCompound(j);
                String kind = resource.getString("kind");
                if (kind.equals("NONE")) none += resource.getInt("weight");
                else if (kind.equals("FLUID") || kind.equals("GAS")) entries.add(entry(Kind.valueOf(kind), resource, tag.getInt("resource_total"), ItemStack.EMPTY));
            }
            entries.sort(Comparator.comparingInt(Entry::weight).reversed());
            stages.add(new Stage(tag.getString("id"), component(tag.getString("name"), tag.getString("id")),
                    tag.getLong("start"), List.copyOf(entries), none, tag.getInt("resource_total")));
        }
        return List.copyOf(stages);
    }

    private static Entry entry(Kind kind, CompoundTag tag, int total, ItemStack icon) {
        return new Entry(kind, tag.getString("id"), component(tag.getString("name"), tag.getString("id")),
                tag.getInt("amount"), tag.getInt("weight"), total, tag.getString("texture"), tag.getInt("color"), icon);
    }

    static Component component(String json, String fallback) {
        if (!json.isBlank()) try {
            Component value = Component.Serializer.fromJson(json);
            if (value != null) return value;
        } catch (RuntimeException ignored) { }
        return Component.literal(fallback);
    }

    private UiCatalog() {}
}
