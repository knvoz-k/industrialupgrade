package com.denfop.blocks;

import com.denfop.world.vein.ChanceOre;
import com.denfop.world.vein.VeinType;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;

import java.util.ArrayList;
import java.util.List;

public interface IDeposits {

    List<String> getInformationFromMeta(int meta);

    /**
     * Client-side translatable version of {@link #getInformationFromMeta(int)} for The One Probe.
     * Translation keys are sent to the client as {@link TextComponentTranslation} so every player
     * sees the vein information in their own language.
     */
    List<ITextComponent> getInformationComponentsFromMeta(int meta);

    static ITextComponent getOreNameComponent(ItemStack stack) {
        final String key;
        if (stack.getItem() instanceof ItemBlockCore) {
            key = ((ItemBlockCore) stack.getItem()).getUnlocalizedName(stack);
        } else {
            key = stack.getItem().getUnlocalizedName(stack) + ".name";
        }
        return new TextComponentTranslation(key);
    }

    static List<ITextComponent> buildInformationComponents(VeinType vein) {
        List<ITextComponent> list = new ArrayList<>();
        final ItemStack main = vein.getHeavyOre() != null ?
                new ItemStack(vein.getHeavyOre().getBlock(), 1, vein.getMeta()) :
                new ItemStack(vein.getOres().get(0).getBlock().getBlock(), 1, vein.getOres().get(0).getMeta());
        final ITextComponent name = new TextComponentTranslation("deposists.jei1");
        name.appendSibling(getOreNameComponent(main));
        list.add(name);
        if (vein.getHeavyOre() != null) {
            list.add(getOreNameComponent(main).appendSibling(new TextComponentString(" 50%")));
        }
        for (int i = 0; i < vein.getOres().size(); i++) {
            final ChanceOre chanceOre = vein.getOres().get(i);
            final ItemStack stack = new ItemStack(chanceOre.getBlock().getBlock(), 1, chanceOre.getMeta());
            list.add(getOreNameComponent(stack).appendSibling(new TextComponentString(" " + chanceOre.getChance() + "%")));
        }
        return list;
    }

}
