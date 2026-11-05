package com.denfop.integration.jei.convertermatter;

import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.ItemStack;

import javax.annotation.Nonnull;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class ConverterWrapper implements IRecipeWrapper {

    private static final int TEXT_X = 23;
    private static final int MAX_TEXT_WIDTH = 24;
    private static final int TEXT_COLOR = 4210752;
    private static final int ZERO_TEXT_COLOR = 9079434;
    // 彩虹条底边 + 1，与背景纹理里的 8 行彩虹条一一对应
    private static final int[] TEXT_Y = {22, 37, 52, 67, 82, 97, 112, 126};
    private static final DecimalFormat QUANTITY_FORMAT =
            new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    private final ItemStack outputstack;
    private final double[] quantities;


    public ConverterWrapper(ConverterHandler container) {


        this.outputstack = container.getOutput();
        this.quantities = container.getQuantities();

    }

    public List<ItemStack> getOutputs() {
        return new ArrayList<>(Collections.singleton(this.outputstack));
    }


    public void getIngredients(IIngredients ingredients) {
        ingredients.setOutputs(VanillaTypes.ITEM, this.getOutputs());
        ingredients.setInputs(VanillaTypes.ITEM, this.getOutputs());
    }


    public ItemStack getOutput() {
        return outputstack;
    }

    public void drawInfo(@Nonnull Minecraft minecraft, int recipeWidth, int recipeHeight, int mouseX, int mouseY) {
        for (int i = 0; i < this.quantities.length && i < TEXT_Y.length; i++) {
            final double quantity = this.quantities[i];
            if (!(quantity >= 0.0D)) {
                continue;
            }
            final boolean used = quantity > 0.0D;
            final String text = used ? QUANTITY_FORMAT.format(quantity) : "0";
            final int width = minecraft.fontRenderer.getStringWidth(text);
            final float scale = width > MAX_TEXT_WIDTH ? (float) MAX_TEXT_WIDTH / width : 1.0F;
            GlStateManager.pushMatrix();
            GlStateManager.translate(TEXT_X, TEXT_Y[i], 0.0F);
            GlStateManager.scale(scale, scale, 1.0F);
            minecraft.fontRenderer.drawString(text, 0, 0, used ? TEXT_COLOR : ZERO_TEXT_COLOR);
            GlStateManager.popMatrix();
        }
    }

}
