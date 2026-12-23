package pop2.logic;

/**
 * The price list of the divine effects: tells what an effect costs a deity in mana, and takes the mana from it.
 *
 * <p>There are 36 effects, 6 for each element. The deity's experience in the element gives a discount; the mana really
 * paid is 4 times the price.
 */
public final class EffectTables {

  /**
   * The cost table in POP2.EXE counts in quarters of mana: one cost unit is 4 mana. Its entries are 16-bit words (at
   * most 65,535), the mana of a deity is a 32-bit number; so prices above 65,535 mana fit into the table (Armageddon:
   * 65,524 units = 262,096 mana). The original multiplies by 4 wherever it bills or checks a price, and the mana gauges
   * compare mana / 4 with the cost in units.
   */
  public static final int MANA_PER_COST_UNIT = 4;

  /**
   * The Batholith command charges slot 36, past the end of the cost table (bug list point 8).
   */
  private static final int BATHOLITH_CHARGE = 36;

  /**
   * The cost word of an effect the level does not sell: no discount on it.
   */
  private static final int UNAVAILABLE_COST = 0xFFFF;

  private final int[] cost; // 36 slots + what follows
  private final int[] discount;
  private final int[] commandSlots; // signed
  private final int[] group;

  public EffectTables(GameTables gameTables) {
    cost = gameTables.getEntries(Table.EFFECT_COST);
    discount = gameTables.getEntries(Table.EFFECT_DISCOUNT);
    commandSlots = gameTables.getEntries(Table.COMMAND_SLOT);
    for (int index = 0; index < commandSlots.length; index++) {
      commandSlots[index] = Bits.signed16(commandSlots[index]);
    }
    group = gameTables.getEntries(CodeTable.EFFECT_GROUP);
  }

  /**
   * The index counts from the end when negative: -1 is the last entry (a negative slot reads the end of the table).
   */
  private static int getEntryFromEnd(int[] table, int index) {
    return table[index < 0 ? table.length + index : index];
  }

  /**
   * The executor's x 4 (MANA_PER_COST_UNIT) on a 16-bit cost: it doubles twice and adds each carry into the high word,
   * but never doubles the high word itself (bug list point 24).
   */
  public static long calculateBilledCost(long rawCost) {
    if (Fixes.isActive(24)) {
      return MANA_PER_COST_UNIT * rawCost;
    }
    final long low = Bits.unsignedWord(rawCost * 2);
    long high = Bits.getHighWord(rawCost * 2);
    high += Bits.getHighWord(low * 2);
    return Bits.toDword(high, Bits.unsignedWord(low * 2));
  }

  /**
   * Slot that command `cmd` is billed as after a successful effect.
   */
  int getChargedSlot(int command) {
    final int effect = commandSlots[command / 2];
    final int slot = effect >= 0 ? effect / 2 : -1;
    return slot == 15 && !Fixes.isActive(8) ? BATHOLITH_CHARGE : slot;
  }

  /**
   * The command's slot by the table (cost check of the computer deity).
   */
  int getSlotOf(int command) {
    return Math.floorDiv(commandSlots[command / 2], 2);
  }

  int getBaseCost(int slot) {
    return getEntryFromEnd(cost, slot);
  }

  /**
   * Mana that effect slot `slot` costs `owner` right now: the cost in units with the discount for the deity's
   * experience in the element, times MANA_PER_COST_UNIT.
   */
  public long calculateCost(GameState gameState, int owner, int slot) {
    int slotCost = getEntryFromEnd(cost, slot);
    final Player player = gameState.getPlayerOfOwner(owner);
    final int slotGroup = getEntryFromEnd(group, slot);
    final int slotDiscount = discount[player.getExperience(slotGroup) / 32];
    if (slotCost != UNAVAILABLE_COST && slotDiscount != 0) {
      slotCost -= slotCost / slotDiscount;
    }
    return (long) MANA_PER_COST_UNIT * slotCost;
  }

  public boolean isAffordable(GameState gameState, int owner, int slot) {
    return calculateCost(gameState, owner, slot) <= gameState.getPlayerOfOwner(owner).getMana();
  }

  /**
   * Deduct the cost (count times); returns the amount paid (before clamping at 0).
   */
  public long pay(GameState gameState, int owner, int slot, int count, Command command) {
    final Player player = gameState.getPlayerOfOwner(owner);
    final long amount = calculateBilledCost(calculateCost(gameState, owner, slot) / MANA_PER_COST_UNIT) * count;
    final long mana = player.getMana();
    player.setMana(Math.max(mana - amount, 0));
    if (slot != 0 && command != Command.LIGHTNING) {
      player.setEffectsCast(player.getEffectsCast() + Math.floorMod(slot, 6) + 1);
    }
    return amount;
  }

  int[] getCommandSlots() {
    return commandSlots;
  }
}
