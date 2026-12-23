package com.denfop.api.recipe;

import com.denfop.api.Recipes;
import com.denfop.api.gui.EnumTypeSlot;
import com.denfop.api.gui.ITypeSlot;
import com.denfop.componets.Fluids;
import com.denfop.invslot.Inventory;
import com.denfop.invslot.InventoryFluidByList;
import com.denfop.items.ItemRecipeSchedule;
import com.denfop.recipe.IInputItemStack;
import com.denfop.tiles.base.TileConverterSolidMatter;
import com.denfop.tiles.base.TileEntityInventory;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

public class InventoryRecipes extends Inventory implements ITypeSlot {

    public final IUpdateTick tile;
    private final List<String> inheritedRecipeNames = new ArrayList<>();
    private RecipeArrayList<IRecipeInputStack> default_accepts;
    int index = 0;
    private HashMap<Integer, RecipeArrayList<IRecipeInputStack>> map = new HashMap<>();
    private HashMap<Integer, RecipeArrayList<IRecipeInputStack>> default_map = new HashMap<>();
    private IBaseRecipe recipe;
    private RecipeArrayList<IRecipeInputStack> accepts;
    private List<BaseMachineRecipe> recipe_list;
    private Fluids.InternalFluidTank tank;
    private InventoryFluidByList invSlotConsumableLiquidByList = null;


    public InventoryRecipes(final TileEntityInventory base, IBaseRecipe baseRecipe, IUpdateTick tile) {
        super(base, TypeItemSlot.INPUT, baseRecipe.getSize());
        this.recipe = baseRecipe;
        this.recipe_list = Recipes.recipes.getRecipeList(this.recipe.getName());
        this.default_accepts = this.accepts = Recipes.recipes.getMap_recipe_managers_itemStack(this.recipe.getName());
        if (recipe_list != null) {
            for (BaseMachineRecipe baseMachineRecipe : this.recipe_list) {
                final IInput input = baseMachineRecipe.input;
                for (int i = 0; i < input.getInputs().size(); i++) {
                    final RecipeArrayList<IRecipeInputStack> list = this.map.get(i);
                    if (list == null) {
                        RecipeArrayList<IRecipeInputStack> inputStackList = new RecipeArrayList<>();
                        inputStackList.add(new RecipeInputStack(input.getInputs().get(i)));
                        this.map.put(i, inputStackList);
                    } else {
                        list.add(new RecipeInputStack(input.getInputs().get(i)));
                    }
                }
            }
            this.default_map = this.map;
        }
        this.tile = tile;
        this.tank = null;
    }

    public InventoryRecipes(final TileEntityInventory base, String baseRecipe, IUpdateTick tile) {
        this(base, Recipes.recipes.getRecipe(baseRecipe), tile);

    }

    public InventoryRecipes(final TileEntityInventory base, String baseRecipe, IUpdateTick tile, String... inheritedRecipes) {
        this(base, Recipes.recipes.getRecipe(baseRecipe), tile);
        if (inheritedRecipes != null && inheritedRecipes.length > 0) {
            this.inheritedRecipeNames.addAll(Arrays.asList(inheritedRecipes));
            this.default_accepts = this.buildAccepts();
            this.accepts = this.default_accepts;
        }
    }

    public InventoryRecipes(final TileEntityInventory base, String baseRecipe, IUpdateTick tile, Fluids.InternalFluidTank tank) {
        this(base, Recipes.recipes.getRecipe(baseRecipe), tile);
        this.tank = tank;
    }

    private RecipeArrayList<IRecipeInputStack> buildAccepts() {
        final RecipeArrayList<IRecipeInputStack> list = new RecipeArrayList<>();
        this.addAccepts(list, this.recipe_list);
        for (String name : this.inheritedRecipeNames) {
            this.addAccepts(list, Recipes.recipes.getRecipeList(name));
        }
        return list;
    }

    private void addAccepts(final RecipeArrayList<IRecipeInputStack> list, final List<BaseMachineRecipe> recipes) {
        if (recipes == null) {
            return;
        }
        for (BaseMachineRecipe baseMachineRecipe : recipes) {
            for (IInputItemStack input : baseMachineRecipe.input.getInputs()) {
                list.add(new RecipeInputStack(input));
            }
        }
    }

    private void rebuildDefaultAccepts() {
        if (!this.inheritedRecipeNames.isEmpty()) {
            this.default_accepts = this.buildAccepts();
        }
    }

    public int getIndex() {
        return index;
    }

    public void setIndex(final int index) {
        this.index = index;
    }

    public void changeAccepts(ItemStack stack) {
        if (stack.isEmpty()) {
            this.accepts = this.default_accepts;
            this.map = default_map;
        } else {
            ItemRecipeSchedule itemRecipeSchedule = (ItemRecipeSchedule) stack.getItem();
            this.accepts = itemRecipeSchedule.getInputs(this.recipe, stack);
            this.map = itemRecipeSchedule.getInputsMap(this.recipe, stack);
        }
    }

    public IUpdateTick getTile() {
        return tile;
    }

    public void setInvSlotConsumableLiquidByList(final InventoryFluidByList invSlotConsumableLiquidByList) {
        this.invSlotConsumableLiquidByList = invSlotConsumableLiquidByList;
    }

    public Fluids.InternalFluidTank getTank() {
        return tank;
    }

    public void load() {
        this.recipe_list = Recipes.recipes.getRecipeList(this.recipe.getName());
        this.map.clear();
        if (recipe_list != null) {
            for (BaseMachineRecipe baseMachineRecipe : this.recipe_list) {
                final IInput input = baseMachineRecipe.input;
                for (int i = 0; i < input.getInputs().size(); i++) {
                    final RecipeArrayList<IRecipeInputStack> list = this.map.get(i);
                    if (list == null) {
                        RecipeArrayList<IRecipeInputStack> inputStackList = new RecipeArrayList<>();
                        inputStackList.add(new RecipeInputStack(input.getInputs().get(i)));
                        this.map.put(i, inputStackList);
                    } else {
                        list.add(new RecipeInputStack(input.getInputs().get(i)));
                    }
                }
            }
            this.default_map = this.map;
        }
        if (this.invSlotConsumableLiquidByList != null) {
            this.invSlotConsumableLiquidByList.setAcceptedFluids(new HashSet<>(Recipes.recipes.getInputFluidsFromRecipe(this.recipe.getName())));
        }
        if (tank != null) {
            tank.setAcceptedFluids(Fluids.fluidPredicate(Recipes.recipes.getInputFluidsFromRecipe(this.recipe.getName())));
        }
        this.rebuildDefaultAccepts();
    }

    @Override
    public void put(final int index, final ItemStack content) {
        super.put(index, content);
        final MachineRecipe recipe1 = this.process();
        this.tile.setRecipeOutput(this.index, recipe1);
        this.tile.onUpdate();
    }

    public boolean acceptAllOrIndex() {
        return !this.recipe.require();
    }

    @Override
    public boolean isItemValidForSlot(final int index, final ItemStack itemStack) {
        if (index > this.recipe.getSize()) {
            return false;
        }
        if (!this.recipe.require()) {
            return !itemStack.isEmpty() && (recipe
                    .getName()
                    .equals("painter") || recipe
                    .getName()
                    .equals("upgradeblock") || recipe
                    .getName()
                    .equals("recycler") || accepts.contains(
                    itemStack));
        } else {
            RecipeArrayList<IRecipeInputStack> list = map.get(index);
            if (list == null) {
                return false;
            }
            return list.contains(itemStack);
        }
    }

    public void consume(int number, int amount) {
        this.consume(number, amount, false);
    }

    public boolean continue_process(MachineRecipe recipe) {
        if (this.tank == null) {
            return Recipes.recipes.needContinue(recipe, this);
        } else {
            return Recipes.recipes.needContinue(recipe, this, tank);
        }
    }

    public void consume(int number, int amount, boolean simulate) {


        ItemStack stack = this.get(number);
        if (!stack.isEmpty() && stack.getCount() >= 1) {
            int currentAmount = Math.min(amount, stack.getCount());
            if (!simulate) {
                stack.shrink(currentAmount);
            }


        }


    }

    @Override
    public ItemStack get(final int index) {
        return super.get(index);
    }

    public MachineRecipe process() {
        if (!this.recipe.workbench()) {
            if (this.inheritedRecipeNames.isEmpty()) {
                for (int i = 0; i < Math.min(this.size(), this.recipe.getSize()); i++) {
                    if (this.get(i).isEmpty()) {
                        return null;
                    }
                }
            }
            MachineRecipe output;
            output = this.getOutputFor();
            if (this.tile instanceof TileConverterSolidMatter) {
                TileConverterSolidMatter mechanism = (TileConverterSolidMatter) this.tile;
                if (output != null) {
                    mechanism.getrequiredmatter(output.getRecipe().getOutput());
                }
            }

            return output;
        } else {
            MachineRecipe output;
            output = this.getOutputFor();
            return output;
        }
    }

    public BaseMachineRecipe consume() {
        final MachineRecipe current = this.tile.getRecipeOutput(this.index);
        int size = this.recipe.getSize();
        if (current != null) {
            size = Math.min(size, current.getList().size());
        }
        for (int i = 0; i < size; i++) {
            final int required = current == null ? 1 : current.getList().get(i);
            if (required > 0 && this.get(i).isEmpty()) {
                return null;
            }
        }
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            list.add(this.contents.get(i));
        }

        if (this.tank == null) {
            return Recipes.recipes.getRecipeConsume(
                    this.recipe,
                    current,
                    this.recipe.consume(),
                    list
            );
        } else {
            return Recipes.recipes.getRecipeOutputFluid(this.recipe,
                    current,
                    this.recipe.consume(),
                    list,
                    this.tank
            );

        }

    }

    private MachineRecipe getOutputFor() {
        List<ItemStack> list = new ArrayList<>(this.contents);
        list = list.stream().limit(this.recipe.getSize()).collect(Collectors.toList());
        if (this.tank == null) {
            MachineRecipe output = Recipes.recipes.getRecipeMachineRecipeOutput(this.recipe, this.recipe_list, false, list);
            if (output == null && !this.inheritedRecipeNames.isEmpty()) {
                output = this.getInheritedOutput(list);
            }
            return output;
        } else {
            return Recipes.recipes.getRecipeOutputMachineFluid(this.recipe, this.recipe_list, false, list, this.tank);
        }
    }

    private MachineRecipe getInheritedOutput(final List<ItemStack> stacks) {
        for (String name : this.inheritedRecipeNames) {
            final IBaseRecipe manager = Recipes.recipes.getRecipe(name);
            if (manager == null) {
                continue;
            }
            final int size = manager.getSize();
            if (size <= 0 || size > this.recipe.getSize()) {
                continue;
            }
            final List<BaseMachineRecipe> recipes = Recipes.recipes.getRecipeList(name);
            if (recipes == null) {
                continue;
            }
            final MachineRecipe output = this.matchInherited(recipes, size, stacks);
            if (output != null) {
                return output;
            }
        }
        return null;
    }

    private MachineRecipe matchInherited(final List<BaseMachineRecipe> recipes, final int size, final List<ItemStack> stacks) {
        final int[] counts = new int[this.recipe.getSize()];
        for (BaseMachineRecipe baseMachineRecipe : recipes) {
            final List<IInputItemStack> inputs = baseMachineRecipe.input.getInputs();
            if (inputs.size() != size) {
                continue;
            }
            Arrays.fill(counts, 0);
            final boolean[] usedSlots = new boolean[stacks.size()];
            if (this.matchInheritedInputs(inputs, stacks, usedSlots, counts, 0)) {
                final List<Integer> list = new ArrayList<>(counts.length);
                for (int count : counts) {
                    list.add(count);
                }
                return new MachineRecipe(baseMachineRecipe, list);
            }
        }
        return null;
    }

    private boolean matchInheritedInputs(
            final List<IInputItemStack> inputs, final List<ItemStack> stacks, final boolean[] usedSlots,
            final int[] counts, final int index
    ) {
        if (index >= inputs.size()) {
            return true;
        }
        final IInputItemStack input = inputs.get(index);
        for (int j = 0; j < stacks.size(); j++) {
            if (usedSlots[j]) {
                continue;
            }
            final ItemStack stack = stacks.get(j);
            if (stack.isEmpty()) {
                continue;
            }
            if (input.matches(stack) && stack.getCount() >= input.getAmount()) {
                usedSlots[j] = true;
                counts[j] = input.getAmount();
                if (this.matchInheritedInputs(inputs, stacks, usedSlots, counts, index + 1)) {
                    return true;
                }
                usedSlots[j] = false;
                counts[j] = 0;
            }
        }
        return false;
    }

    public IBaseRecipe getRecipe() {
        return recipe;
    }

    public void setRecipe(final IBaseRecipe recipe) {
        this.recipe = recipe;
        this.accepts = Recipes.recipes.getMap_recipe_managers_itemStack(this.recipe.getName());
        this.load();
    }

    public void setRecipe(final String recipe) {
        this.setRecipe(Recipes.recipes.getRecipe(recipe));
    }

    public List<BaseMachineRecipe> getRecipe_list() {
        return recipe_list;
    }

    @Override
    public EnumTypeSlot getTypeSlot(int slotid) {
        if (recipe.getName().equals("rotor_assembler")) {
            if (slotid == 4) {
                return EnumTypeSlot.ROD_PART1;
            }
            return EnumTypeSlot.ROD_PART;
        }
        if (recipe.getName().equals("water_rotor_assembler")) {
            if (slotid == 4) {
                return EnumTypeSlot.ROD_PART1;
            }
            return EnumTypeSlot.WATER_ROD_PART;
        }
        return null;
    }

    public void consume(int size, MachineRecipe output) {
        if (this.recipe.consume()) {
            if (this.recipe.workbench()) {
                for (int i = 0; i < output.getList().size(); i++) {
                    ItemStack stack = this.get(i);
                    if (!stack.isEmpty()) {
                        stack.shrink(size * output.getList().get(i));
                    }
                }
                if (output.getRecipe().input.getFluid() != null) {
                    this.getTank().drain(output.getRecipe().input.getFluid().amount * size, true);
                }
            } else {
                for (int i = 0; i < output.getList().size(); i++) {
                    ItemStack stack = this.get(i);
                    stack.shrink(size * output.getList().get(i));
                }
                if (output.getRecipe().input.getFluid() != null) {
                    this.getTank().drain(output.getRecipe().input.getFluid().amount * size, true);
                }
            }
        }
    }

    public boolean continue_proccess(InventoryOutput slot) {
        if (tile.getRecipeOutput(index) == null) {
            return false;
        }
        if (this.tank == null) {
            return

                    slot.canAdd(tile.getRecipeOutput(index).getRecipe().output.items) && this.get().getCount() >= tile
                            .getRecipeOutput(index).getList().get(0);
        } else {
            return slot.canAdd(tile.getRecipeOutput(index).getRecipe().output.items) && this.get().getCount() >= tile
                    .getRecipeOutput(index).getList().get(0) && this.tank.getFluidAmount() >= this.tile
                    .getRecipeOutput(index)
                    .getRecipe().input.getFluid().amount;
        }

    }

}
