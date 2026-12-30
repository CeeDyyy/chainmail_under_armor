package com.example.chainmailunderarmor;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ChainmailUnderArmorClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ItemTooltipCallback.EVENT.register((stack, tooltipContext, context, lines) -> addCombinedArmorDetails(stack, lines));
        ClientPlayNetworking.registerGlobalReceiver(UnderlayNetworking.SyncPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    if (context.client().player != null) {
                        UnderlayAccess.set(context.client().player, payload.slot(), payload.stack());
                    }
                }));
    }

    private static void addCombinedArmorDetails(ItemStack stack, List<Component> lines) {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        EquipmentSlot slot = null;
        for (EquipmentSlot candidate : ArmorSlots.ORDER) {
            if (player.getItemBySlot(candidate) == stack && !UnderlayAccess.get(player, candidate).isEmpty()) {
                slot = candidate;
                break;
            }
        }
        if (slot == null || lines.isEmpty()) return;

        ItemStack outer = player.getItemBySlot(slot);
        ItemStack underlay = UnderlayAccess.get(player, slot);
        Map<Holder<Attribute>, Double> outerValues = ArmorSlots.attributeAmounts(outer, slot);
        Map<Holder<Attribute>, Double> underValues = ArmorSlots.attributeAmounts(underlay, slot);
        lines.set(0, Component.translatable("tooltip.chainmailunderarmor.combined_name",
                outer.getHoverName(), underlay.getHoverName()).withStyle(ChatFormatting.GOLD));
        replaceVanillaAttributeLines(lines, outer, underlay, outerValues, underValues);
        mergeVanillaEnchantmentLines(lines, outer, underlay);
        insertUnderlayDurabilityLine(lines, outer, underlay);
    }

    private static void insertUnderlayDurabilityLine(List<Component> lines, ItemStack outer, ItemStack underlay) {
        int underlayRemaining = Math.max(0, underlay.getMaxDamage() - underlay.getDamageValue());
        if (outer.isDamaged()) {
            int outerRemaining = Math.max(0, outer.getMaxDamage() - outer.getDamageValue());
            String outerLine = Component.translatable("item.durability", outerRemaining, outer.getMaxDamage()).getString();
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).getString().equals(outerLine)) {
                    Component vanillaLine = lines.get(i);
                    lines.set(i, appendSourceWithStyle(vanillaLine, outer.getHoverName().getString(), vanillaLine.getStyle()));
                    Component underlayLine = Component.translatable("item.durability", underlayRemaining, underlay.getMaxDamage())
                            .setStyle(vanillaLine.getStyle());
                    lines.add(i + 1, appendSourceWithStyle(underlayLine, underlay.getHoverName().getString(), vanillaLine.getStyle()));
                    return;
                }
            }
        }
        Component underlayLine = Component.translatable("item.durability", underlayRemaining, underlay.getMaxDamage())
                .withStyle(ChatFormatting.GRAY);
        lines.add(appendSourceWithStyle(underlayLine, underlay.getHoverName().getString(), underlayLine.getStyle()));
    }

    private static void replaceVanillaAttributeLines(List<Component> lines, ItemStack outerStack, ItemStack underlayStack,
                                                     Map<Holder<Attribute>, Double> outer,
                                                     Map<Holder<Attribute>, Double> under) {
        for (Holder<Attribute> attribute : ArmorSlots.COMBINED_ATTRIBUTES) {
            double outerValue = outer.getOrDefault(attribute, 0.0);
            double underValue = under.getOrDefault(attribute, 0.0);
            double effectiveValue = Math.max(outerValue, underValue);
            String source = sourceName(outerValue, underValue, outerStack, underlayStack);
            String attributeName = Component.translatable(attribute.value().getDescriptionId()).getString();
            for (int i = 0; i < lines.size(); i++) {
                Component line = lines.get(i);
                if (line.getString().contains(attributeName)) {
                    Component effectiveLine = Math.abs(effectiveValue - outerValue) < 0.0001
                            ? line
                            : Component.translatable("attribute.modifier.plus.0", format(effectiveValue),
                                    Component.translatable(attribute.value().getDescriptionId())).setStyle(line.getStyle());
                    lines.set(i, appendSource(effectiveLine, source));
                    break;
                }
            }
        }
    }

    private static void mergeVanillaEnchantmentLines(List<Component> lines, ItemStack outer, ItemStack underlay) {
        ItemEnchantments outerEnchantments = outer.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        ItemEnchantments underEnchantments = underlay.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        Map<Holder<Enchantment>, Integer> combined = new LinkedHashMap<>();
        for (var entry : outerEnchantments.entrySet()) combined.put(entry.getKey(), entry.getIntValue());
        for (var entry : underEnchantments.entrySet()) {
            combined.merge(entry.getKey(), entry.getIntValue(), Math::max);
        }
        if (combined.isEmpty()) return;

        List<Component> mergedLines = new ArrayList<>();
        for (Map.Entry<Holder<Enchantment>, Integer> entry : combined.entrySet()) {
            Holder<Enchantment> enchantment = entry.getKey();
            int level = entry.getValue();
            Component enchantmentLine = Enchantment.getFullname(enchantment, level);
            int outerLevel = outerEnchantments.getLevel(enchantment);
            int underLevel = underEnchantments.getLevel(enchantment);
            String source = sourceName(outerLevel, underLevel, outer, underlay);
            boolean curse = enchantment.is(Enchantments.BINDING_CURSE) || enchantment.is(Enchantments.VANISHING_CURSE);
            Style style = curse ? Style.EMPTY.withColor(ChatFormatting.RED) : Style.EMPTY.withColor(ChatFormatting.GRAY);
            mergedLines.add(appendSource(enchantmentLine.copy().withStyle(style), source));
        }

        int insertionIndex = -1;
        for (int i = 0; i < lines.size(); i++) {
            String current = lines.get(i).getString();
            boolean outerEnchantmentLine = false;
            for (var entry : outerEnchantments.entrySet()) {
                if (current.equals(Enchantment.getFullname(entry.getKey(), entry.getIntValue()).getString())) {
                    outerEnchantmentLine = true;
                    break;
                }
            }
            if (outerEnchantmentLine) {
                if (insertionIndex < 0) insertionIndex = i;
                lines.remove(i--);
            }
        }
        if (insertionIndex < 0) insertionIndex = Math.min(1, lines.size());
        lines.addAll(insertionIndex, mergedLines);
    }

    private static String sourceName(double outerValue, double underlayValue, ItemStack outer, ItemStack underlay) {
        if (Math.abs(outerValue - underlayValue) < 0.0001) {
            return Component.translatable("tooltip.chainmailunderarmor.both").getString();
        }
        return (outerValue > underlayValue ? outer : underlay).getHoverName().getString();
    }

    private static Component appendSource(Component line, String source) {
        return Component.empty().append(line)
                .append(Component.literal(" (" + source + ")").withStyle(ChatFormatting.GRAY));
    }

    private static Component appendSourceWithStyle(Component line, String source, Style style) {
        return Component.empty().setStyle(style).append(line)
                .append(Component.literal(" (" + source + ")").setStyle(style));
    }

    private static String format(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.0001) return Long.toString(Math.round(value));
        return String.format(Locale.ROOT, "%.2f", value);
    }
}


