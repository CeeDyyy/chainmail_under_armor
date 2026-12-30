package com.example.chainmailunderarmor;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ChainmailUnderArmorClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ItemTooltipCallback.EVENT.register((stack, context, lines) -> addCombinedArmorDetails(stack, lines));
        ClientPlayNetworking.registerGlobalReceiver(UnderlayNetworking.SYNC_UNDERLAY, (client, handler, buffer, responseSender) -> {
            EquipmentSlot slot = buffer.readEnumConstant(EquipmentSlot.class);
            ItemStack underlay = buffer.readItemStack();
            client.execute(() -> {
                if (client.player != null) UnderlayAccess.set(client.player, slot, underlay);
            });
        });
    }

    private static void addCombinedArmorDetails(ItemStack stack, List<Text> lines) {
        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;
        if (player == null) return;

        EquipmentSlot slot = null;
        for (EquipmentSlot candidate : ArmorSlots.ORDER) {
            if (player.getEquippedStack(candidate) == stack
                    && !UnderlayAccess.get(player, candidate).isEmpty()) {
                slot = candidate;
                break;
            }
        }
        if (slot == null || lines.isEmpty()) return;

        ItemStack outer = player.getEquippedStack(slot);
        ItemStack underlay = UnderlayAccess.get(player, slot);
        if (underlay.isEmpty()) return;

        Map<EntityAttribute, Double> outerValues = ArmorSlots.attributeAmounts(outer, slot);
        Map<EntityAttribute, Double> underValues = ArmorSlots.attributeAmounts(underlay, slot);
        lines.set(0, Text.translatable("tooltip.chainmailunderarmor.combined_name",
                outer.getName(), underlay.getName()).formatted(Formatting.GOLD));

        replaceVanillaAttributeLines(lines, outer, underlay, outerValues, underValues);
        mergeVanillaEnchantmentLines(lines, outer, underlay);
        insertUnderlayDurabilityLine(lines, outer, underlay);
    }

    private static void insertUnderlayDurabilityLine(List<Text> lines, ItemStack outer, ItemStack underlay) {
        int underlayRemaining = Math.max(0, underlay.getMaxDamage() - underlay.getDamage());

        if (outer.isDamaged()) {
            int outerRemaining = Math.max(0, outer.getMaxDamage() - outer.getDamage());
            String outerLine = Text.translatable("item.durability", outerRemaining, outer.getMaxDamage()).getString();
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).getString().equals(outerLine)) {
                    Text vanillaLine = lines.get(i);
                    lines.set(i, appendSourceWithStyle(vanillaLine, outer.getName().getString(), vanillaLine.getStyle()));
                    Text underlayLine = Text.translatable("item.durability", underlayRemaining, underlay.getMaxDamage())
                            .setStyle(vanillaLine.getStyle());
                    lines.add(i + 1, appendSourceWithStyle(underlayLine, underlay.getName().getString(), vanillaLine.getStyle()));
                    return;
                }
            }
        }

        Text underlayLine = Text.translatable("item.durability", underlayRemaining, underlay.getMaxDamage())
                .formatted(Formatting.GRAY);
        lines.add(appendSourceWithStyle(underlayLine, underlay.getName().getString(), underlayLine.getStyle()));
    }

    private static void replaceVanillaAttributeLines(List<Text> lines, ItemStack outerStack, ItemStack underlayStack,
                                                     Map<EntityAttribute, Double> outer, Map<EntityAttribute, Double> under) {
        for (EntityAttribute attribute : List.of(EntityAttributes.GENERIC_ARMOR,
                EntityAttributes.GENERIC_ARMOR_TOUGHNESS, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE)) {
            double outerValue = outer.getOrDefault(attribute, 0.0);
            double underValue = under.getOrDefault(attribute, 0.0);
            double effectiveValue = Math.max(outerValue, underValue);
            String source = sourceName(outerValue, underValue, outerStack, underlayStack);

            String attributeName = Text.translatable(attribute.getTranslationKey()).getString();
            for (int i = 0; i < lines.size(); i++) {
                Text line = lines.get(i);
                if (line.getString().contains(attributeName)) {
                    Text effectiveLine = Math.abs(effectiveValue - outerValue) < 0.0001
                            ? line
                            : Text.translatable("attribute.modifier.plus.0", format(effectiveValue),
                                    Text.translatable(attribute.getTranslationKey())).setStyle(line.getStyle());
                    lines.set(i, appendSource(effectiveLine, source));
                    break;
                }
            }
        }
    }

    private static void mergeVanillaEnchantmentLines(List<Text> lines, ItemStack outer, ItemStack underlay) {
        Map<Enchantment, Integer> outerEnchantments = EnchantmentHelper.get(outer);
        Map<Enchantment, Integer> combined = new LinkedHashMap<>(outerEnchantments);
        EnchantmentHelper.get(underlay).forEach((enchantment, level) ->
                combined.merge(enchantment, level, Math::max));
        if (combined.isEmpty()) return;

        List<Text> mergedLines = new ArrayList<>();
        for (Map.Entry<Enchantment, Integer> entry : combined.entrySet()) {
            Text enchantmentLine = entry.getKey().getName(entry.getValue());
            int outerLevel = outerEnchantments.getOrDefault(entry.getKey(), 0);
            int underlayLevel = EnchantmentHelper.getLevel(entry.getKey(), underlay);
            String source = sourceName(outerLevel, underlayLevel, outer, underlay);
            Text vanillaLine = enchantmentLine.copy().formatted(
                    entry.getKey().isCursed() ? Formatting.RED : Formatting.GRAY);
            mergedLines.add(appendSource(vanillaLine, source));
        }

        int insertionIndex = -1;
        for (int i = 0; i < lines.size(); i++) {
            String current = lines.get(i).getString();
            boolean outerEnchantmentLine = outerEnchantments.entrySet().stream().anyMatch(entry ->
                    current.equals(entry.getKey().getName(entry.getValue()).getString()));
            if (outerEnchantmentLine) {
                if (insertionIndex < 0) insertionIndex = i;
                lines.remove(i--);
            }
        }

        if (insertionIndex < 0) insertionIndex = Math.min(1, lines.size());
        lines.addAll(insertionIndex, mergedLines);
    }

    private static String sourceName(double outerValue, double underlayValue,
                                     ItemStack outerStack, ItemStack underlayStack) {
        if (Math.abs(outerValue - underlayValue) < 0.0001) {
            return Text.translatable("tooltip.chainmailunderarmor.both").getString();
        }
        return (outerValue > underlayValue ? outerStack : underlayStack).getName().getString();
    }

    private static Text appendSource(Text line, String source) {
        return Text.empty().append(line)
                .append(Text.literal(" (" + source + ")").formatted(Formatting.GRAY));
    }

    private static Text appendSourceWithStyle(Text line, String source, net.minecraft.text.Style style) {
        return Text.empty().setStyle(style).append(line)
                .append(Text.literal(" (" + source + ")").setStyle(style));
    }

    private static String format(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.0001) return Long.toString(Math.round(value));
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
