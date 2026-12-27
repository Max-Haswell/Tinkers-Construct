package tconstruct.modifiers.tools;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.oredict.OreDictionary;

import tconstruct.library.crafting.PatternBuilder;
import tconstruct.library.modifier.ItemModifier;
import tconstruct.library.tools.AbilityHelper;
import tconstruct.library.tools.ToolCore;

/* Little mod for actually adding the lapis modifier */

public class ModRepair extends ItemModifier {

    /**
     * Head material ID of platinum ("Shiny") tools. Platinum ingots from Thermal Foundation and Industrial Upgrade
     * are registered under the "ingotPlatinum" ore dictionary name, so they can repair these heads.
     */
    static final int PLATINUM_HEAD_ID = 1024;
    static final int PLATINUM_REPAIR_VALUE = 2;

    public ModRepair() {
        super(new ItemStack[0], 0, "");
    }

    @Override
    public boolean matches(ItemStack[] input, ItemStack tool) {
        return canModify(tool, input);
    }

    @Override
    protected boolean canModify(ItemStack tool, ItemStack[] input) {
        NBTTagCompound tags = tool.getTagCompound().getCompoundTag("InfiTool");
        if (tags.getInteger("Damage") > 0) {
            int headID = tags.getInteger("Head");
            boolean areInputsValid = true;
            for (ItemStack curInput : input) {
                if (curInput != null && !isValidRepairInput(headID, curInput)) {
                    areInputsValid = false;
                    break;
                }
            }
            if (areInputsValid) {
                return calculateIfNecessary(tool, input);
            }
        }
        return false;
    }

    private static int readHeadID(ItemStack tool) {
        return tool.getTagCompound().getCompoundTag("InfiTool").getInteger("Head");
    }

    static boolean isPlatinumIngot(ItemStack stack) {
        for (ItemStack ore : OreDictionary.getOres("ingotPlatinum")) {
            if (OreDictionary.itemMatches(ore, stack, false)) return true;
        }
        return false;
    }

    static boolean isValidRepairInput(int headID, ItemStack input) {
        if (headID == PatternBuilder.instance.getPartID(input)) return true;
        return headID == PLATINUM_HEAD_ID && isPlatinumIngot(input);
    }

    static int getRepairValue(int headID, ItemStack input) {
        if (headID == PLATINUM_HEAD_ID && isPlatinumIngot(input)) return PLATINUM_REPAIR_VALUE;
        return PatternBuilder.instance.getPartValue(input);
    }

    private boolean calculateIfNecessary(ItemStack tool, ItemStack[] input) {
        NBTTagCompound tags = tool.getTagCompound().getCompoundTag("InfiTool");
        int damage = tags.getInteger("Damage");
        int numInputs = 0;
        int materialValue = 0;
        for (ItemStack curInput : input) {
            if (curInput != null) {
                materialValue += getRepairValue(readHeadID(tool), curInput);
                numInputs++;
            }
        }
        if (numInputs == 0) return false;

        int totalRepairValue = calculateIncrease(tool, materialValue, numInputs);
        float averageRepairValue = (float) totalRepairValue / numInputs;

        return numInputs == 1 || (damage - totalRepairValue >= -averageRepairValue);
    }

    private int calculateIncrease(ItemStack tool, int materialValue, int itemsUsed) {
        NBTTagCompound tags = tool.getTagCompound().getCompoundTag("InfiTool");
        int damage = tags.getInteger("Damage");
        int dur = tags.getInteger("BaseDurability");
        int increase = (int) (50 * itemsUsed + (dur * 0.4f * materialValue));

        int modifiers = tags.getInteger("Modifiers");
        float mods = 1.0f;
        if (modifiers == 2) mods = 0.9f;
        else if (modifiers == 1) mods = 0.8f;
        else if (modifiers == 0) mods = 0.7f;

        increase *= mods;

        int repair = tags.getInteger("RepairCount");
        float repairCount = (100 - repair) / 100f;
        if (repairCount < 0.5f) repairCount = 0.5f;
        increase *= repairCount;
        increase /= ((ToolCore) tool.getItem()).getRepairCost();
        return increase;
    }

    @Override
    public void modify(ItemStack[] input, ItemStack tool) {
        NBTTagCompound tags = tool.getTagCompound().getCompoundTag("InfiTool");
        tags.setBoolean("Broken", false);
        int damage = tags.getInteger("Damage");
        int dur = tags.getInteger("BaseDurability");
        int itemsUsed = 0;

        int materialValue = 0;
        for (ItemStack curInput : input) {
            if (curInput != null) {
                materialValue += getRepairValue(readHeadID(tool), curInput);
                itemsUsed++;
            }
        }

        int increase = calculateIncrease(tool, materialValue, itemsUsed);
        int repair = tags.getInteger("RepairCount");
        repair += itemsUsed;
        tags.setInteger("RepairCount", repair);

        damage -= increase;
        if (damage < 0) damage = 0;
        tags.setInteger("Damage", damage);

        AbilityHelper.damageTool(tool, 0, null, true);
    }

    @Override
    public void addMatchingEffect(ItemStack tool) {}
}
