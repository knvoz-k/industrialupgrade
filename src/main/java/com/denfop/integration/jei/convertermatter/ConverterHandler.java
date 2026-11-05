package com.denfop.integration.jei.convertermatter;


import com.denfop.api.Recipes;
import com.denfop.api.recipe.BaseMachineRecipe;
import com.denfop.api.recipe.RecipeOutput;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.ArrayList;
import java.util.List;

public class ConverterHandler {

    public static final int MATTER_TYPES = 8;
    private static final List<ConverterHandler> recipes = new ArrayList<>();
    private final ItemStack output;
    private final double[] quantities = new double[MATTER_TYPES];

    public ConverterHandler(ItemStack output, NBTTagCompound metadata) {
        this.output = output;
        if (metadata != null) {
            for (int i = 0; i < MATTER_TYPES; i++) {
                this.quantities[i] = metadata.getDouble("quantitysolid_" + i);
            }
        }
    }

    public static List<ConverterHandler> getRecipes() {
        if (recipes.isEmpty()) {
            initRecipes();
        }
        return recipes;
    }

    public static ConverterHandler addRecipe(ItemStack output, NBTTagCompound metadata) {
        ConverterHandler recipe = new ConverterHandler(output, metadata);
        if (recipes.contains(recipe)) {
            return null;
        }
        recipes.add(recipe);
        return recipe;
    }

    public static ConverterHandler getRecipe(ItemStack is) {
        if (is == null || is.isEmpty()) {
            return null;
        }
        for (ConverterHandler recipe : getRecipes()) {
            if (ItemStack.areItemsEqual(recipe.output, is) && ItemStack.areItemStackTagsEqual(recipe.output, is)) {
                return recipe;
            }
        }
        return null;
    }

    public static void initRecipes() {
        for (BaseMachineRecipe container : Recipes.recipes.getRecipeList("converter")) {
            final RecipeOutput recipeOutput = container.getOutput();
            if (recipeOutput == null || recipeOutput.items.isEmpty()) {
                continue;
            }
            addRecipe(recipeOutput.items.get(0), recipeOutput.metadata);
        }
    }

    public ItemStack getOutput() { // Получатель выходного предмета рецепта.
        return output.copy();
    }

    public double[] getQuantities() {
        return quantities.clone();
    }

}
